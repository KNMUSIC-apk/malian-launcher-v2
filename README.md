<div align="center">
  <img src=".github/imgs/malian-icon.png" width="128" alt="Malian Launcher"/>

  # Malian Launcher

  **Trình khởi chạy Minecraft: Java Edition trên Android — giao diện Aurora hiện đại, nhanh, giàu tiện ích.**

  [![CI](https://github.com/KNMUSIC-apk/malian-launcher-v2/actions/workflows/build.yml/badge.svg)](https://github.com/KNMUSIC-apk/malian-launcher-v2/actions/workflows/build.yml)
  [![Release](https://img.shields.io/github/v/release/KNMUSIC-apk/malian-launcher-v2)](https://github.com/KNMUSIC-apk/malian-launcher-v2/releases)
</div>

---

## Giới thiệu

**Malian Launcher** (`vn.malian.launcher`) là một Minecraft: Java Edition launcher cho Android, được xây dựng lại trên nền tảng mã nguồn mở [ZalithLauncher2](https://github.com/ZalithLauncher/ZalithLauncher2) (GPL-3.0) với bản sắc hoàn toàn mới:

### Giao diện Aurora mới
- Bảng màu **Malian Aurora** (xanh ngọc lục → lục lam → tím) áp dụng toàn cục, thay thế bảng màu mặc định của bản gốc.
- Mặc định **Dark Mode** bật sẵn.
- Biểu tượng ứng dụng, splash screen và logo in-app hoàn toàn mới.

### Malian Hub — trung tâm điều khiển mới
Màn hình hub riêng (mở từ nút **Hub** trên thanh công cụ):
- **Hero card aurora**: phiên bản đang chọn, tài khoản đăng nhập, nút **CHƠI NGAY** một chạm.
- **Lưới tiện ích nhanh**: Mods, Ảnh chụp, Thế giới, Phiên bản, Tải xuống, Cài đặt.
- **Trạng thái hệ thống** thời gian thực: số phiên bản đã cài, số Java runtime, dung lượng trống, RAM thiết bị.

### Tiện ích mới
| Tiện ích | Mô tả |
|---|---|
| **Kho Mods** | Xem/bật/tắt/xóa mod của phiên bản đang chọn, đếm số mod đang bật |
| **Thư viện ảnh** | Lưới ảnh chụp F2 trong game, xem toàn màn hình, xóa nhanh |
| **Quản lý Thế giới** | Đọc tên thế giới từ `level.dat`, hiển thị icon + dung lượng; **sao lưu zip** & **khôi phục** một chạm |

## Tải xuống

APK được build tự động bởi GitHub Actions và đăng tại
[**Releases**](https://github.com/KNMUSIC-apk/malian-launcher-v2/releases) (bao gồm các bản tách theo ABI: arm64-v8a, armeabi-v7a, x86, x86_64).

## Công nghệ

- Kotlin + Jetpack Compose (Material 3, Navigation 3)
- AGP 9.x, Kotlin 2.x, minSdk 26 / targetSdk 34
- Game engine bridge: LWJGL, pojav backend (kế thừa từ ZL2)

## Giấy phép

Dự án phát hành theo **GPL-3.0**, giữ nguyên giấy phép của dự án gốc ZalithLauncher2. Xem [LICENSE](LICENSE).

> Malian Launcher không liên kết với Mojang Studios hay Microsoft.
