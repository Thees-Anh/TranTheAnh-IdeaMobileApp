# Đăng nhập bằng Google — thiết lập (4 bước)

App đăng nhập Google qua **Supabase** (dữ liệu và RLS đều dựa trên Supabase Auth). Firebase Console chỉ được dùng để **tự tạo OAuth client** cho nhanh; app **không** dùng Firebase Authentication. Nút "Tiếp tục với Google" bị ẩn cho đến khi build có Web client ID.

## Bước 1 — Firebase: bật Google (tự tạo Web client)
Firebase Console → project **pawquest-dbb7f** → **Authentication** → *Get started* → tab **Sign-in method** → **Google** → *Enable* → chọn email hỗ trợ → **Save**.

Mở lại mục Google → phần **Web SDK configuration** → chép **Web client ID** và **Web client secret**.

## Bước 2 — Firebase: thêm SHA‑1
⚙️ **Project settings** → *Your apps* → app Android `com.pawquest` → **Add fingerprint**, thêm lần lượt:

| Khoá | SHA‑1 |
|---|---|
| Debug (máy này) | `C3:EF:90:E7:E9:DC:F0:B8:62:32:B6:27:CF:D5:BA:4A:C0:75:BC:53` |
| Upload key | `85:E7:71:8C:92:65:00:72:5F:6C:4C:5F:C1:DC:33:36:08:DA:1B:7B` |
| **Play App Signing — khoá đang ký bản trên Play** (bắt buộc) | `26:48:C7:E1:46:2D:08:2C:06:A0:A1:5E:1E:00:BD:97:42:9A:5B:ED` |
| Play App Signing — khoá còn lại trên trang *Ký ứng dụng* | `B3:63:BF:3D:5A:BF:F9:85:8D:4D:93:88:17:6B:02:E8:68:08:0A:7C` |

Không cần tải lại `google-services.json`. SHA‑1 thuộc về **khoá ký**, không phải thiết bị: thêm đúng khoá của Play là mọi bản cài từ Play đều đăng nhập được.

**Chắc chắn nhất là đọc SHA‑1 từ app đã cài từ Play** (trang *Được bảo vệ bằng Play → Ký ứng dụng* có thể liệt kê nhiều khoá: đang dùng, trước đó, hậu lượng tử). Cắm điện thoại, rồi:
```powershell
adb shell pm path com.pawquest
```
```powershell
adb pull <đường dẫn base.apk ở trên> base.apk
```
```powershell
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.0.0\apksigner.bat" verify --print-certs base.apk
```
Dòng `Signer #1 certificate SHA-1 digest` là mã cần có trong Firebase.

## Bước 3 — Supabase: bật Google
Authentication → **Sign In / Providers** → **Google** → *Enable* → dán **Client IDs** = Web client ID và **Client Secret** = Web client secret → để *Skip nonce checks* **tắt** → **Save**.

## Bước 4 — Build
Gửi Web client ID (hoặc tự thêm vào `local.properties`):
```
PAWQUEST_GOOGLE_WEB_CLIENT_ID=xxxxxxxx.apps.googleusercontent.com
PAWQUEST_VERSION_CODE=10001
```
Build `:androidApp:bundleRelease`, upload AAB 10001 lên track Thử nghiệm khép kín.

## Kiểm tra nhanh
- Cài từ Play → "Tiếp tục với Google" → chọn tài khoản → vào app có pet và Coins.
- Huỷ bảng chọn → không có lỗi.
- Cài đặt → Xoá tài khoản → "Xác nhận bằng Google" bằng **tài khoản khác** → bị từ chối, không xoá gì.

## Khi phát hành bản có Google
- Đăng lại `docs/legal/privacy-policy.html` và `account-deletion.html` (đã cập nhật nội dung Google).
- Data safety: thêm **Personal info → Name** (Account management).

## Lỗi thường gặp
| Hiện tượng | Cách sửa |
|---|---|
| Không thấy nút Google | Thiếu/sai `PAWQUEST_GOOGLE_WEB_CLIENT_ID` |
| "Add a Google account to this device" | Máy chưa có tài khoản Google |
| Chọn tài khoản xong không có gì xảy ra (bản 1.0.1); log `UNREGISTERED_ON_API_CONSOLE` | Thiếu SHA‑1 của khoá đang ký bản đang chạy — đọc bằng `apksigner` như trên rồi thêm vào Firebase, chờ 5–10 phút |
| "Không thể kết nối…" (từ bản 1.0.2) | Máy không có Internet; Play services báo mất mạng như một lần huỷ, app giờ hiện đúng lỗi |
| "Google sign-in didn't work" sau khi chọn tài khoản | Chưa bật Google trên Supabase hoặc dán sai Client ID/secret |

## Kỹ thuật (để tham khảo)
Credential Manager lấy ID token kèm nonce (SHA‑256 của nonce ngẫu nhiên); Supabase kiểm tra chữ ký, audience và nonce rồi tạo phiên; email Google trùng tài khoản email đã xác nhận được liên kết tự động. Xoá tài khoản Google: app từ chối token có email khác tài khoản đang đăng nhập (`GoogleSignInRepositoryTest`).
