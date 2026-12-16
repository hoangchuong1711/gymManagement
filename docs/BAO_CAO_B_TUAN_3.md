# Báo cáo B — Tuần 3

## Thống kê Admin

- Tổng quan Admin cho chọn tháng và năm.
- Doanh thu tính từ tổng `purchases.priceVnd` theo `purchasedAt` trong tháng; giá snapshot lúc mua nên thay đổi catalog không làm đổi báo cáo.
- Số giao dịch là số bản ghi mua gói trong tháng. Gia hạn thủ công không tạo bản ghi mua nên không được tính doanh thu.
- Hội viên mới là số hồ sơ `users` có `role=MEMBER` và `createdAt` nằm trong tháng.
- Thời điểm bắt đầu/kết thúc tháng được tính theo múi giờ `Asia/Ho_Chi_Minh`.

## Luồng QR check-in

1. Member mở màn QR. App yêu cầu Firestore cấp token ngẫu nhiên gắn với tài khoản, thời điểm tạo và hạn dùng 2 phút; màn hình hiển thị QR cùng đồng hồ đếm ngược.
2. Admin mở camera quét. App kiểm tra định dạng QR trước, sau đó giao dịch Firestore đối chiếu quyền Admin, token hiện tại, hạn token, trạng thái hội viên, gói GYM và số lượt check-in trong ngày.
3. Nếu hợp lệ, cùng transaction đánh dấu token đã dùng và ghi check-in. Token đã dùng không thể được dùng lại.
4. Màn kết quả hiển thị thông tin hội viên/gói khi thành công, hoặc lý do từ chối khi thất bại.

Các lý do được kiểm tra: `QR_INVALID`, `QR_USED`, `QR_EXPIRED`, `ACCOUNT_LOCKED`, `PACKAGE_EXPIRED`, `DAILY_LIMIT`. Test đơn vị cho các nhánh này ở `CheckInRulesTest`; transaction và Security Rules vẫn là lớp kiểm soát dữ liệu thật.

## Trạng thái giao diện

- Danh sách gói và lịch sử check-in có trạng thái đang tải, rỗng, lỗi và nút thử lại.
- Màn mua gói giữ hộp xác nhận trong khi xử lý, khóa nút để tránh gửi lặp và cho thử lại khi thất bại.
- Màn QR và quét QR hiển thị trạng thái cấp mã, kiểm tra, lỗi quyền camera và lỗi giao dịch.
- Giao diện dùng màu và kiểu thẻ/nút chung đã khai báo trong `account_styles.xml`.

## Kiểm tra trước demo

- Chạy unit test điều kiện check-in và build APK debug.
- Cài APK debug từ `app/build/outputs/apk/debug/app-debug.apk` lên máy demo.
- Dùng 2 thiết bị: đăng nhập Member để hiện QR; đăng nhập Admin ở thiết bị còn lại để quét.
- Thử QR hợp lệ, QR hết hạn, quét lại QR đã dùng, tài khoản bị khóa, gói hết hạn và hội viên đã đủ 2 lượt trong ngày.
- Cần chụp ảnh màn hình thật khi kiểm tra trên thiết bị; tài liệu này không giả lập ảnh kết quả.
