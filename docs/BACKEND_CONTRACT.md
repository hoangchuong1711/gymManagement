# Hợp đồng backend và transaction

Tuần 1 đã chốt **không dùng Cloud Functions**. `PurchaseService` dùng Firestore transaction phía Android và `firestore.rules` kiểm tra giá, quyền, hạn, số buổi cùng các tài liệu ghi. Sơ đồ trường thực tế ở [FIRESTORE_SCHEMA.md](FIRESTORE_SCHEMA.md). Các thao tác QR và lịch PT bên dưới là hợp đồng dự kiến cho tuần 2; `GymFunctions` hiện vẫn chỉ là interface cũ, chưa được gọi.

## Quy tắc chung

- Mỗi transaction phải xác thực Firebase Auth, tài khoản bị khóa và quyền qua Security Rules.
- UID lấy từ auth; Rules đối chiếu `users`, giá gói và các tài liệu ghi cùng transaction. Thời gian máy được đối chiếu với `request.time` trong khoảng 5 phút.
- Timestamp do server quyết định. Múi giờ nghiệp vụ: Asia/Ho_Chi_Minh.
- requestId là khóa idempotency theo UID + thao tác; retry phải giữ nguyên.
  Lưu fingerprint payload để cùng key nhưng payload khác bị từ chối.
- Kiểm tra và ghi dữ liệu liên quan trong transaction để chống hai thiết bị thao tác đồng thời.
- Trả mã lỗi ổn định; Android ánh xạ thành tiếng Việt, không hiển thị exception thô.
- DTO trả về phải được mapper chuyển thành domain model. String kết quả trong interface là ID bản ghi.

## purchasePackage(packageId, trainerId?, requestId)

Member nhấn Xác nhận là thanh toán mô phỏng; chưa có payment gateway.
Transaction kiểm tra gói active, PT active nếu có phần PT, tài khoản không khóa; Rules kiểm tra lại dữ liệu ghi.
Lưu snapshot tên, loại, giá, số ngày, số buổi tại lúc mua.
Phần gym: expiresAt = max(purchasedAt, currentExpiry) + durationDays. `purchasedAt` được Rules giới hạn gần thời gian server.
Phần PT: tạo quyền lợi gắn đúng ptId, không ghi đè quyền lợi của PT khác.
Combo ghi purchase + membership + PT entitlement nguyên tử.
Không cho client truyền giá hoặc hạn gói mới.
Retry không được cộng hạn, tạo doanh thu hay số buổi lần thứ hai.

## bookPt(entitlementId, startsAtMillis, requestId)

UID sở hữu entitlement; PT lấy từ entitlement, không tự đổi PT phía client.
Kiểm tra ngày tương lai, PT còn hoạt động, số buổi khả dụng và giờ theo múi giờ phòng gym.
Server tính endsAt = startsAt + 90 phút. Bắt đầu sớm nhất 06:00, muộn nhất 21:30.
Chặn trùng PT và trùng lịch của Member; hai lịch nối tiếp hợp lệ.
Dùng transaction trên tài liệu khóa lịch PT/ngày và Member/ngày (hoặc slot lock tương đương);
không chỉ query rồi ghi vì hai request có thể cùng thấy lịch trống.
Giữ chỗ một buổi (reservedSessions) để không đặt quá số buổi đã mua.
Đặt lịch chưa tăng usedSessions. Hủy hợp lệ phải nhả giữ chỗ đúng một lần.
Thời hạn hủy và xử lý no-show cần thống nhất trước khi triển khai.

## issueQr()

Member đã xác thực yêu cầu token ngắn hạn. Server trả token opaque có timestamp/expiry;
có thể là nonce lưu server hoặc payload ký có UID, issuedAt, expiresAt và nonce.
Không đưa khóa ký vào APK. Không dùng chuỗi UID + timestamp tự tạo làm QR tin cậy.
UI chỉ encode token thành QR; làm mới trước khi hết hạn lúc màn hình active,
dừng refresh khi rời màn hình. Thời gian thiết bị chỉ phục vụ đếm ngược.
Thời lượng token (ví dụ 60 giây) là cấu hình server, cần chốt khi triển khai.

## checkIn(opaqueToken, requestId)

Chỉ Admin được gọi.
Trong một thao tác nguyên tử:
1. Xác thực chữ ký/nonce, expiry bằng server time.
2. Member tồn tại, không khóa.
3. Membership còn hạn tại serverNow.
4. Chưa vượt cấu hình maxCheckInsPerDay theo ngày của phòng gym.
5. Chống replay token, cập nhật bộ đếm ngày và tạo check-in.

Trả lý do: QR_INVALID, QR_EXPIRED, QR_ALREADY_USED, ACCOUNT_LOCKED,
MEMBERSHIP_EXPIRED, DAILY_LIMIT_REACHED, FORBIDDEN.
Request retry hợp lệ trả lại kết quả cũ.
**Không cập nhật bất kỳ số buổi PT nào ở checkIn.**

## Trừ và hoàn lượt PT

Khi transaction đặt lịch thành công, cập nhật booking `status=BOOKED` và
`sessionCharged=true`, tăng `usedSessions` một lượt, giữ nguyên
`reservedSessions`. Vì vậy buổi bị trừ ngay, kể cả Member không đến.

Member được hủy khi `startsAt` còn hơn 24 giờ. Nếu booking mới có
`sessionCharged=true`, transaction hủy đổi trạng thái sang `CANCELLED`, giảm
`usedSessions` một lượt và xóa slot. Booking cũ không có trường này được hoàn
theo kiểu cũ bằng cách giảm `reservedSessions`. Firestore Rules kiểm tra cả hai
nhánh để các lịch cũ vẫn dùng được. Sau hạn 24 giờ, cả app lẫn Rules từ chối
hủy và lượt không được hoàn. Không cần Cloud Functions; check-in QR độc lập.

## Các endpoint cần bổ sung khi triển khai Admin

Quản lý/ẩn gói, quản lý/ẩn PT, khóa/mở Member, gia hạn có audit,
đăng thông báo, hủy lịch và báo cáo. Các endpoint này chưa được code.
Ẩn không xóa lịch sử; quyền lợi đã mua không mất chỉ vì catalog bị ẩn.
Nếu ẩn PT có lịch tương lai, cần quy trình xử lý lịch, không âm thầm xóa.

Doanh thu tháng đọc purchase đã xác nhận, dùng giá snapshot và mốc thời gian server.
Member mới đếm theo thời điểm tạo hồ sơ trên server.

## Phân quyền dữ liệu khi nối Firestore

Member chỉ đọc hồ sơ/quyền lợi/lịch/check-in của mình; được xem catalog active và bảng tin.
Kế hoạch cá nhân tách khỏi lịch PT; chỉnh kế hoạch không được thay đổi booking.
Không cho client tự ghi role, locked, expiresAt, purchase, PT balances,
check-in hoặc tự đặt trạng thái tùy ý cho booking. Rules chỉ cho Member đặt
booking cùng slot hợp lệ và hủy booking của mình trước 24 giờ.

Kiểm thử bắt buộc khi có backend: hai lượt mua retry, hai Member tranh giờ PT,
hai Admin quét cùng QR, token hết hạn, Member khóa, hết gói, chạm giới hạn ngày,
combo thất bại giữa chừng, hai Member tranh cùng slot, hủy trước hạn/hủy quá
hạn, hoàn lượt của booking cũ và booking mới.
