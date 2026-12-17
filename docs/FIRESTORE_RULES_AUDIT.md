# Rà soát quyền Firestore

## Bổ sung kiểm tra PT — 17/12/2026

```json
{
  "score": 5,
  "summary": "Phạm vi thay đổi đặt/hủy PT: các kiểm tra Rules giả lập đã chạy đều đạt. Không phải chứng nhận bảo mật toàn dự án.",
  "findings": []
}
```

- Booking mới có ID riêng và `slotId`; lịch CANCELLED không bị ghi đè khi đặt lại.
- Khóa theo PT/ca và Member/ca phải được tạo trong cùng transaction với booking và trừ đúng 1 lượt; không cho đổi khóa bằng update.
- Hủy cần đúng chủ lịch, trước hơn 24 giờ; hoàn 1 lượt và giải phóng cả hai khóa trong cùng transaction. Vẫn hỗ trợ lịch cũ không có `slotId` và cơ chế `reservedSessions` cũ.
- Kiểm tra tấn công đã chạy: đặt hộ, tranh ca, trùng giờ hai PT (kể cả hai gói khác nhau), bỏ khóa, bỏ trừ lượt, tự tăng bộ đếm, sửa trainer, thêm trường lạ, sai kiểu timestamp, hủy hộ, hoàn hai lần, hủy muộn, đọc khóa Member khác. Tất cả bị từ chối; các luồng hợp lệ đặt/hủy/đặt lại được chấp nhận.
- Tổng 32 kiểm tra, có bao gồm bước tạo fixture; chạy tại `tools/firestore/pt-booking.test.mjs` trên emulator localhost, không tạo lịch thử trên Firebase thật.
- Rules đã qua CLI dry-run và triển khai thành công. Backfill bổ sung 3 khóa cho lịch thật, không sửa lịch hay số lượt. Đọc lại xác nhận không còn khóa thiếu.
- Cần dùng bản Android mới; client cũ bị chặn đặt/hủy nếu không đáp ứng mô hình khóa mới.

## Phạm vi trước đó

- `packages`: Member query `active == true`; Admin đọc mọi gói, tạo/sửa. Không xóa.
- `trainers`: Member query `active == true`; Admin đọc mọi PT, tạo/sửa. Không xóa.
- `memberships/{uid}`: chủ tài khoản đọc; transaction mua GYM/COMBO tạo/sửa.
- `purchases/{uid_requestId}`: chủ tài khoản đọc và tạo đúng một lần; giá và thông tin gói phải bằng catalog, thời gian gần thời gian server.
- `ptEntitlements/{purchaseId}`: chủ tài khoản đọc; transaction mua PT/COMBO tạo.
- `users/{uid}`: đăng ký MEMBER; chủ tài khoản chỉ sửa tên/số điện thoại; Admin tạo tay trên Console.
- `qrTokens/{uid}`: Member phát hành mã ngắn hạn của chính mình; Admin chỉ có thể tiêu thụ mã trong cùng giao dịch tạo check-in.
- `checkIns/{id}`: Admin tạo theo hai slot/ngày; Member chỉ đọc lịch sử của mình.
- Các collection khác không có luồng ghi được khai báo thì mặc định từ chối.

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
| Member tự tạo check-in, dùng lại QR đã tiêu thụ hoặc QR hết hạn | Chỉ Admin được ghi; token và check-in phải liên kết bằng `getAfter`, thời hạn token tối đa 2 phút |
| Check-in thứ ba trong ngày | ID chỉ có slot `_1` và `_2`; transaction đọc cả hai trước khi ghi |
| Combo thiếu membership hoặc entitlement | Purchase phải được đối chiếu với cả hai tài liệu trong cùng transaction |

Firebase CLI đã biên dịch và triển khai rules lên `(default)` của `gymmanagerment-57a90` ngày 14/12/2026. Rules dùng thời điểm client trong khoảng ±5 phút cho giao dịch mua; token QR được giới hạn tối đa 2 phút và cần còn hạn tại thời điểm tiêu thụ. Cần kiểm tra thao tác thực tế bằng tài khoản Member/Admin trên thiết bị trước khi dùng vận hành.
