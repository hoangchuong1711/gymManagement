# Rà soát quyền Firestore cho tuần 1

- `packages`: Member query `active == true`; Admin đọc mọi gói, tạo/sửa. Không xóa.
- `trainers`: Member query `active == true`; Admin đọc mọi PT, tạo/sửa. Không xóa.
- `memberships/{uid}`: chủ tài khoản đọc; transaction mua GYM/COMBO tạo/sửa.
- `purchases/{uid_requestId}`: chủ tài khoản đọc và tạo đúng một lần; giá và thông tin gói phải bằng catalog, thời gian gần thời gian server.
- `ptEntitlements/{purchaseId}`: chủ tài khoản đọc; transaction mua PT/COMBO tạo.
- `users/{uid}`: đăng ký MEMBER; chủ tài khoản chỉ sửa tên/số điện thoại; Admin tạo tay trên Console.
- Các collection khác chưa có luồng ghi tuần 1: mặc định từ chối.

Kiểm tra lạm dụng cần chặn: đọc gói/PT ẩn qua query, mua hộ UID khác, tự đặt giá thấp, tự tăng hạn, mua trùng requestId, ghi entitlement không có purchase, sửa role/locked, thêm trường lạ, chuỗi quá dài, xóa dữ liệu lịch sử. Quy tắc xác thực giao dịch bằng `getAfter` và so sánh giá/gói trong `packages`.

## Kết quả rà soát

| Thử tấn công | Kết quả theo rules |
|---|---|
| Đọc khi chưa đăng nhập; query gói/PT ẩn | Bị từ chối (đã kiểm tra request ẩn danh bằng emulator) |
| Member tạo/sửa gói hoặc PT, sửa role/locked, xóa cứng | Không có quyền |
| Mua hộ UID khác, sửa giá/loại/số buổi | So sánh UID Auth và gói hiện hành |
| Tự tăng hạn hoặc tạo entitlement riêng | Bắt buộc purchase mới trong cùng transaction, đối chiếu `getAfter` |
| Mua lặp cùng requestId | ID purchase xác định; transaction trả lại giao dịch cũ |
| Thêm trường lạ, mô tả quá dài, số âm | Validator giới hạn trường, độ dài và phạm vi |

Firestore emulator đã biên dịch rules thành công. Chưa chạy kiểm thử giao dịch có tài khoản giả lập; cần thử luồng mua thật trên Firebase sau khi đăng nhập CLI và triển khai rules. Client time hiện được chấp nhận trong khoảng ±5 phút quanh `request.time`, nên hạn mua có thể lệch tối đa 5 phút; nếu cần thời gian tuyệt đối từ server, phải chuyển giao dịch sang backend tin cậy.
