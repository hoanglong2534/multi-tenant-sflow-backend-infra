# Làm mới phiên đăng nhập

Gửi thêm `"includeRefreshToken": true` trong JSON đăng nhập để nhận
`data.refreshToken`. Bỏ qua trường này để giữ nguyên phản hồi hiện tại.

| Phạm vi | POST đăng nhập | POST làm mới |
| --- | --- | --- |
| Tenant | `/api/t/{tenantCode}/auth/login` | `/api/t/{tenantCode}/auth/refresh` |
| Nền tảng | `/api/admin/auth/login` | `/api/admin/auth/refresh` |

Gửi JSON sau đến đúng phạm vi, bỏ header Authorization kể cả khi access token đã hết hạn.

```json
{"refreshToken":"<giá trị nhận khi đăng nhập hoặc làm mới gần nhất>"}
```

Khi thành công, cập nhật đồng thời `data.token`, `data.expiresAt` (hạn access token 8 giờ)
và `data.refreshToken`. Chỉ gửi một yêu cầu làm mới tại một thời điểm cho mỗi phiên.
Mỗi refresh token chỉ dùng được một lần. Khi API làm mới trả 401, yêu cầu đăng nhập lại.

Redis lưu dấu vân tay của token trong tối đa 7 ngày kể từ lần đăng nhập.
Đổi mật khẩu hoặc đăng xuất bằng access token của phiên sẽ vô hiệu hóa
khả năng làm mới. Access token đã phát hành vẫn có hiệu lực đến hạn như trước.
