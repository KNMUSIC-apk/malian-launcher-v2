# Malian Launcher v2 — Minecraft Launcher cho Android

Launcher Minecraft Java Edition chạy **trực tiếp trên Android**, viết từ đầu bằng
**Kotlin + JNI (C++)**. Không dựa trên cấu trúc/code của bất kỳ launcher nào khác
(AmberLauncher, Cubiq, HyperLauncher, Zalith... chỉ là tham khảo ý tưởng).

## Tính năng (hoạt động thật, không phải demo)

- **Đăng nhập Microsoft / Xbox** — Device Code Flow: `login.microsoftonline.com`
  → Xbox Live → XSTS → `api.minecraftservices.com`, có kiểm tra quyền sở hữu game
  và tự làm mới token khi hết hạn.
- **Đăng nhập Offline** — UUID v3 từ `MD5("OfflinePlayer:<tên>")` đúng chuẩn server
  Minecraft, chơi server offline / LAN.
- **Tải mọi phiên bản vanilla** từ máy chủ Mojang (`piston-meta`): version json,
  client jar, libraries, natives, assets — kiểm tra SHA-1 từng file, tải song song,
  file đã đúng hash được bỏ qua.
- **Quản lý Instances** — mỗi instance có version, RAM, JVM args, game args riêng;
  thư mục save riêng cho từng instance.
- **Java runtime trên Android** — Android không có Java desktop, launcher tải
  OpenJDK build cho Android (từ GitHub releases, repo đổi được) hoặc nhập file
  `.tar.xz / .tar.gz / .zip` có sẵn, rồi giải nén và nạp `libjvm.so`.
- **Khởi động game thật** — C++ JNI dlopen `libjvm.so`, tạo JVM bằng Invocation
  API, build classpath + game args chuẩn Mojang (cả format `arguments` mới lẫn
  legacy `minecraftArguments`). JVM chạy trong process riêng `:game` nên dừng game
  không làm chết launcher.
- **Console trực tiếp** — stdout/stderr của JVM được redirect qua pipe (native)
  → file log → UI hiển thị realtime, có nút dừng game.
- **Renderer linh hoạt** — runtime pack có thể kèm thư mục `renderer/` (GL4ES,
  virgl, zink...); launcher tự set `LD_LIBRARY_PATH` và `org.lwjgl.opengl.libname`.
  Thư mục `lwjgl/` trong runtime pack được ưu tiên nạp trước LWJGL vanilla.

## Yêu cầu build

- Android Studio Hedgehog trở lên (AGP 8.5, Kotlin 2.0)
- Android SDK 34 + NDK + CMake 3.22.1
- Thiết bị/máy ảo Android 8.0+ (API 26), ưu tiên arm64-v8a

## Build APK

```bash
# Mở bằng Android Studio → Sync → Run, hoặc dùng CLI:
gradle wrapper --gradle-version 8.7   # chỉ cần lần đầu nếu chưa có wrapper
./gradlew assembleDebug               # APK: app/build/outputs/apk/debug/
./gradlew assembleRelease             # bản release
```

## Cách dùng trên máy

1. Cài APK → mở app → tab **Tài khoản** → đăng nhập Microsoft (nhập mã hiện trên
   màn hình vào microsoft.com/link) hoặc Offline.
2. Tab **Cài đặt** → **Tải runtime** → chọn Java 21 (MC 1.20.5+) / Java 17
   (MC 1.18–1.20.4) / Java 8 (bản cũ). Hoặc **Nhập từ file** nếu bạn đã có sẵn
   runtime `.tar.xz`.
3. Tab **Instances** → **Tạo instance mới** → chọn phiên bản.
4. Tab **Trang chủ** → chọn instance → **PLAY**. Lần đầu sẽ tải game (~vài trăm MB).
5. Tab **Console** để xem log game realtime / dừng game.

## Kiến trúc

```
app/src/main/
├── cpp/jvm_launcher.cpp        # JNI: pipe log, dlopen libjvm, JNI_CreateJavaVM
├── java/vn/malian/launcher/
│   ├── MainActivity.kt          # shell + bottom nav
│   ├── MalianApp.kt             # notification channel, default dirs
│   ├── auth/                    # Microsoft (device code → XBL → XSTS → MC) + Offline
│   ├── data/                    # Account / Instance / Settings + JSON stores
│   ├── mc/
│   │   ├── VersionManifest.kt   # piston-meta manifest
│   │   ├── VersionDownloader.kt # client/libs/natives/assets + SHA-1 + song song
│   │   ├── Rules.kt             # rules của Mojang (Android = Linux + ABI)
│   │   ├── RuntimeInstaller.kt  # tải/nhập/giải nén Java runtime
│   │   ├── GameLauncher.kt      # build JVM args + game args, khởi động service
│   │   ├── GameService.kt       # process :game, foreground, bơm log ra file
│   │   └── JreRuntime.kt        # khai báo native methods
│   ├── net/Http.kt              # HTTP tối giản (HttpURLConnection)
│   └── ui/                      # Home / Accounts / Instances / Console / Settings
└── res/                         # Material3 dark UI, vector icons
```

## Ghi chú kỹ thuật quan trọng (đọc kỹ)

- **Renderer native**: phần lõi của launcher (auth, tải game, JVM, console) hoạt
  động đầy đủ. Để game **hiển thị hình ảnh** trên Android cần thư viện đồ họa
  chuyển đổi OpenGL → GLES (GL4ES / virgl / zink) — đây là thành phần native
  nặng mà mọi launcher Java-trên-Android đều phải tích hợp. Launcher đã hỗ trợ
  sẵn: đặt các `.so` vào `runtimes/<id>/renderer/` và bản LWJGL vá cho Android vào
  `runtimes/<id>/lwjgl/`, launcher sẽ tự nạp.
- **Runtime mặc định** lấy từ GitHub releases của repo cấu hình trong Cài đặt
  (mặc định `PojavLauncherTeam/android-openjdk-build-multiarch` — build OpenJDK
  công khai cho Android; đây là *runtime Java*, không phải code launcher).
  Bạn có thể đổi sang bất kỳ repo nào hoặc nhập file thủ công.
- **Microsoft Client ID** trong `MicrosoftAuth.kt` là ID công khai của cộng đồng.
  Khi phát hành chính thức, hãy đăng ký Azure AD app riêng với scope
  `XboxLive.signin offline_access`.

## License

MIT — xem [LICENSE](LICENSE).
