package vn.malian.launcher.mc

/** Bridge JNI nạp JVM. Implementation native trong app/src/main/cpp/jvm_launcher.cpp. */
object JreRuntime {

    init {
        System.loadLibrary("malian_jni")
    }

    /**
     * Tạo JVM trong process hiện tại và gọi main(String[]).
     * CHẶN tới khi game thoát. Gọi từ thread riêng (GameService).
     * @param mainClass tên class đã đổi dấu chấm thành gạch chéo (net/minecraft/...)
     */
    external fun nativeStart(
        jreDir: String,
        vmArgs: Array<String>,
        mainClass: String,
        progArgs: Array<String>,
        workDir: String
    ): Int

    /** fd đầu-đọc của pipe chứa stdout/stderr của JVM (-1 nếu chưa tạo). */
    external fun nativeGetLogFd(): Int
}
