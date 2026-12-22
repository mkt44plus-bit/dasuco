# ♟️ Đại Sư Cờ — Cờ Vua & Cờ Tướng đấu với AI

App Android chơi cờ với máy, AI tự thích nghi để **người chơi chỉ thắng ~20%**,
có **sách khai triển 10–20 nước** (kèm thế tùy chỉnh), **tự cập nhật trực tiếp trong app**
qua GitHub Releases.

## Tính năng

- ♞ **Cờ Vua**: đầy đủ luật (nhập thành, bắt qua đường, phong cấp, 50 nước, lặp 3 lần).
  AI alpha-beta + quiescence + transposition table, chạy depth 8–10 ở mức cao nhất.
- 🀄 **Cờ Tướng**: đủ luật (cung tướng, qua sông, pháo cần ngòi, cấm đối mặt tướng).
  6 thế mở kinh điển có sẵn (Pháo đầu, Bình phong mã, Tiên chỉ cục, Phi tướng cục…).
- 📈 **AI thích nghi**: máy ghi nhận tỉ số thắng/thua và tự cân chỉnh sức mạnh
  (Robbins–Monro) để xác suất thắng của bạn hội tụ về 20% ở mỗi mức độ.
- 📚 **Sách khai triển**: 21 thế cờ vua có sẵn + thêm thế tùy chỉnh trong Cài đặt
  (cờ vua: `e2e4 e7e5…` — cờ tướng: `h3e3 b10c8…`).
- 🎨 Giao diện tối gold, quân cờ vẽ vector, animation nước đi, âm thanh tổng hợp.
- ⬆️ **Tự cập nhật**: mỗi lần push code lên GitHub là CI tự build APK, đăng lên Release
  `latest`; app mở lên sẽ tự gợi ý tải & cài bản mới (giữ nguyên dữ liệu).

## Mức độ khó

Tập sự → Trung cấp → Khó → Chuyên gia → Đại sư → **Thần cờ** (khó nhất).

## Build / phát triển

```bash
./gradlew assembleRelease -PversionCode=1 -PversionName=1.0.1
# APK: app/build/outputs/apk/release/DaSuCo-latest.apk
```

Yêu cầu: JDK 17, Android SDK 35. `local.properties` trỏ `sdk.dir`.

### Cấu hình repo cập nhật

App đọc `UPDATE_REPO` (gradle property `updateRepo`, CI tự truyền `$GITHUB_REPOSITORY`).
Đổi repo: sửa `gradle.properties` → `updateRepo=USER/REPO`.

## CI/CD

- Mỗi push lên `main` → GitHub Actions build APK ký bằng secret `CO_KEYSTORE_B64`
  và upload đè lên Release `latest` (body chứa `VERSION_CODE: <số>`.
  App so versionCode để biết bản mới.
- **Keystore phải giữ nguyên qua các bản** — nếu đổi key, người dùng phải gỡ cài lại.

## Giấy phép

Mã nguồn tự viết, tham khảo kỹ thuật từ các dự án mã nguồn mở
(chessprogramming wiki, Stockfish — ý tưởng alpha-beta/PST; ElephantEye — bảng vị trí cờ tướng).
