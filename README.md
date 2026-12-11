# Malian Launcher v2

Launcher Minecraft **hoàn toàn mới, tự xây dựng từ đầu** — không dựa trên cấu trúc của bất kỳ launcher nào khác (không copy AmberLauncher, Cubiq, HyperLauncher, Zalith...). Mọi module đều được viết lại theo kiến trúc riêng của Malian.

## Tính năng

- **Đăng nhập Microsoft / Xbox** — flow device-code OAuth chính thức qua Xbox Live → XSTS → Minecraft Services API
- **Đăng nhập Offline** — chơi server tự host / LAN
- **Tải version vanilla** trực tiếp từ Mojang (piston-meta, libraries, assets) kèm kiểm tra SHA-1
- **Quản lý Instances** — mỗi instance có version, RAM, JVM args, game args, độ phân giải riêng
- **Tự phát hiện Java** trên máy (Windows/macOS/Linux) và chọn đúng major version cho từng Minecraft version
- **Launch game thật** — build classpath, giải nén natives, truyền đủ game args theo chuẩn Mojang
- **Console trực tiếp** — xem log game và gửi lệnh vào game
- Giao diện dark hiện đại, titlebar tùy chỉnh

## Yêu cầu

- Node.js 18+ (để build)
- Java 17+ (Minecraft 1.18+) / Java 21 (Minecraft 1.20.5+) — launcher tự phát hiện
- Tài khoản Microsoft sở hữu Minecraft Java Edition (để chơi online)

## Chạy dev

```bash
npm install
npm run dev
```

## Build bản phát hành

```bash
npm run build:win    # Windows (.exe NSIS)
npm run build:mac    # macOS (.dmg)
npm run build:linux  # Linux (AppImage)
```

## Lưu ý về Microsoft Client ID

Đăng nhập Microsoft dùng `MICROSOFT_CLIENT_ID` trong `src/main/auth/microsoft.ts`.
Client ID mặc định là public id dùng chung của cộng đồng open-source. Để phát hành
chính thức, hãy đăng ký app riêng trên Azure AD với scope `XboxLive.signin offline_access`
rồi thay giá trị này.

## Kiến trúc

```
src/
  main/          # Electron main process (Node)
    auth/        # Microsoft OAuth + Xbox Live + Minecraft API, Offline
    minecraft/   # version manager (download), java detector, launcher
    store.ts     # lưu accounts / instances / settings (electron-store)
    ipc.ts       # bridge IPC main <-> renderer
    index.ts     # cửa sổ chính
  preload/       # contextBridge API an toàn
  renderer/      # React UI (Home / Login / Instances / Settings / Console)
  shared/        # types dùng chung
```

## License

MIT
