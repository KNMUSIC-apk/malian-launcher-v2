// Malian Launcher — JVM bootstrap cho Android.
// Android chặn exec() binary từ thư mục app (targetSdk 29+), nên thay vì chạy
// `java` trực tiếp, ta dlopen() libjvm.so của một OpenJDK build cho Android
// rồi tạo VM qua JNI Invocation API — cùng cách mọi launcher Java-trên-Android
// hoạt động. stdout/stderr của JVM được chuyển vào pipe để UI đọc log.

#include <jni.h>
#include <dlfcn.h>
#include <unistd.h>
#include <fcntl.h>
#include <string>
#include <vector>
#include <cstdio>
#include <android/log.h>

#define LOG_TAG "MalianJNI"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

typedef jint (*JNI_CreateJavaVM_t)(JavaVM **vm, void **env, void *args);

static int g_logReadFd = -1;

static void setupLogPipe() {
    if (g_logReadFd >= 0) return;
    int fds[2];
    if (pipe(fds) != 0) {
        LOGE("pipe() failed");
        return;
    }
    // Ghi stdout/stderr của toàn process (gồm JVM) vào pipe
    dup2(fds[1], STDOUT_FILENO);
    dup2(fds[1], STDERR_FILENO);
    close(fds[1]);
    g_logReadFd = fds[0];
}

extern "C" JNIEXPORT jint JNICALL
Java_vn_malian_launcher_mc_JreRuntime_nativeGetLogFd(JNIEnv *, jclass) {
    return g_logReadFd;
}

extern "C" JNIEXPORT jint JNICALL
Java_vn_malian_launcher_mc_JreRuntime_nativeStart(
        JNIEnv *env, jclass,
        jstring jreDir,
        jobjectArray vmArgs,
        jstring mainClassName,   // đã convert dấu . thành /
        jobjectArray progArgs,
        jstring workDir) {
    setupLogPipe();

    if (workDir != nullptr) {
        const char *wd = env->GetStringUTFChars(workDir, nullptr);
        if (chdir(wd) != 0) LOGE("chdir(%s) failed", wd);
        env->ReleaseStringUTFChars(workDir, wd);
    }

    const char *dir = env->GetStringUTFChars(jreDir, nullptr);
    std::vector<std::string> candidates = {
            std::string(dir) + "/lib/server/libjvm.so",
            std::string(dir) + "/lib/aarch64/server/libjvm.so",
            std::string(dir) + "/lib/arm/server/libjvm.so",
            std::string(dir) + "/lib/x86_64/server/libjvm.so",
            std::string(dir) + "/lib/x64/server/libjvm.so",
            std::string(dir) + "/lib/i386/server/libjvm.so",
            std::string(dir) + "/jre/lib/server/libjvm.so"
    };
    void *jvm = nullptr;
    std::string loadedPath;
    for (auto &c : candidates) {
        jvm = dlopen(c.c_str(), RTLD_NOW | RTLD_GLOBAL);
        if (jvm != nullptr) { loadedPath = c; break; }
    }
    env->ReleaseStringUTFChars(jreDir, dir);

    if (jvm == nullptr) {
        fprintf(stderr, "[Malian] Không mở được libjvm.so: %s\n", dlerror());
        fflush(stderr);
        return 100;
    }
    LOGI("libjvm loaded: %s", loadedPath.c_str());
    fprintf(stdout, "[Malian] Đã nạp %s\n", loadedPath.c_str());
    fflush(stdout);

    auto createVm = reinterpret_cast<JNI_CreateJavaVM_t>(dlsym(jvm, "JNI_CreateJavaVM"));
    if (createVm == nullptr) {
        fprintf(stderr, "[Malian] Không tìm thấy JNI_CreateJavaVM\n");
        fflush(stderr);
        return 101;
    }

    int nOpts = env->GetArrayLength(vmArgs);
    std::vector<JavaVMOption> options(nOpts);
    std::vector<std::string> optStorage(nOpts);
    for (int i = 0; i < nOpts; i++) {
        auto s = reinterpret_cast<jstring>(env->GetObjectArrayElement(vmArgs, i));
        const char *c = env->GetStringUTFChars(s, nullptr);
        optStorage[i] = c;
        env->ReleaseStringUTFChars(s, c);
        env->DeleteLocalRef(s);
        options[i].optionString = const_cast<char *>(optStorage[i].c_str());
        options[i].extraInfo = nullptr;
    }

    JavaVMInitArgs initArgs{};
    initArgs.version = JNI_VERSION_1_6; // NDK Android chỉ định nghĩa tới JNI 1.6
    initArgs.nOptions = nOpts;
    initArgs.options = options.data();
    initArgs.ignoreUnrecognized = JNI_TRUE;

    JavaVM *vm = nullptr;
    JNIEnv *vmEnv = nullptr;
    jint rc = createVm(&vm, reinterpret_cast<void **>(&vmEnv), &initArgs);
    if (rc != JNI_OK || vm == nullptr || vmEnv == nullptr) {
        fprintf(stderr, "[Malian] JNI_CreateJavaVM thất bại, mã %d\n", rc);
        fflush(stderr);
        return 102;
    }
    fprintf(stdout, "[Malian] JVM đã khởi tạo, đang vào game...\n");
    fflush(stdout);

    const char *mc = env->GetStringUTFChars(mainClassName, nullptr);
    jclass mainClass = vmEnv->FindClass(mc);
    env->ReleaseStringUTFChars(mainClassName, mc);
    if (mainClass == nullptr) {
        vmEnv->ExceptionDescribe();
        vmEnv->ExceptionClear();
        fprintf(stderr, "[Malian] Không tìm thấy main class\n");
        fflush(stderr);
        vm->DestroyJavaVM();
        return 103;
    }

    jmethodID mainMethod = vmEnv->GetStaticMethodID(mainClass, "main", "([Ljava/lang/String;)V");
    if (mainMethod == nullptr) {
        vmEnv->ExceptionDescribe();
        vmEnv->ExceptionClear();
        vm->DestroyJavaVM();
        return 104;
    }

    jclass stringClass = vmEnv->FindClass("java/lang/String");
    int nArgs = progArgs != nullptr ? env->GetArrayLength(progArgs) : 0;
    jobjectArray jargs = vmEnv->NewObjectArray(nArgs, stringClass, nullptr);
    for (int i = 0; i < nArgs; i++) {
        auto s = reinterpret_cast<jstring>(env->GetObjectArrayElement(progArgs, i));
        const char *c = env->GetStringUTFChars(s, nullptr);
        vmEnv->SetObjectArrayElement(jargs, i, vmEnv->NewStringUTF(c));
        env->ReleaseStringUTFChars(s, c);
        env->DeleteLocalRef(s);
    }

    vmEnv->CallStaticVoidMethod(mainClass, mainMethod, jargs);
    if (vmEnv->ExceptionCheck()) {
        vmEnv->ExceptionDescribe(); // in ra stderr → vào pipe → Console
        vmEnv->ExceptionClear();
    }

    vm->DestroyJavaVM();
    fprintf(stdout, "[Malian] JVM đã thoát.\n");
    fflush(stdout);
    return 0;
}
