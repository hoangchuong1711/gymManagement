# Gym Management — nền tảng logic

Project Android Java + XML, định hướng MVVM + Repository. Hiện chỉ có lớp dữ liệu và logic dùng chung; chưa có ViewModel hay giao diện chức năng. MainActivity với layout trống được giữ để app vẫn khởi chạy được.

## Cấu trúc hiện tại

- `data/model/`: UserProfile, Role, GymPackage, Membership, Purchase, Trainer, PtEntitlement, PtBooking, WorkoutPlan, CheckIn, Announcement.
- `data/logic/GymRules.java`: kiểm tra giờ PT 90 phút, lịch trùng, ngày còn lại và cộng dồn hạn gói.
- `data/repository/`: AuthRepository và GymRepository interface.
- `data/remote/GymFunctions.java`: hợp đồng mua gói, đặt PT, cấp QR, check-in và xác nhận buổi PT qua Cloud Functions.
- `core/`: Result callback và GymDates (múi giờ Asia/Ho_Chi_Minh, tuần bắt đầu thứ Hai).
- `app/src/test/`: unit test cho quy tắc PT, hạn gói và ngày đầu tuần.

Các model ở `data/model` là POJO của ứng dụng, chưa phải DTO để đọc trực tiếp bằng Firestore `toObject()`. Khi nối Firebase, tạo DTO/mapper riêng cho timestamp, enum và dữ liệu thiếu. Repository và GymFunctions hiện chỉ là interface, chưa có xử lý lưu dữ liệu hoặc gọi mạng.

## Quy ước

Tiền dùng số nguyên VND. Thời gian dùng epoch milliseconds theo múi giờ nghiệp vụ Asia/Ho_Chi_Minh. Kế hoạch tập cá nhân và lịch PT có model riêng. PT bắt đầu từ 06:00 đến 21:30; mỗi buổi 90 phút. Hai khoảng thời gian dạng [start, end) có thể nối tiếp. Phần tính toán trên máy chỉ hỗ trợ ứng dụng; máy chủ phải tự kiểm tra quyền lợi và ghi nhận giao dịch.

Khi làm một chức năng thực tế, thêm Activity/Fragment và ViewModel cho chức năng đó, rồi implement Repository tương ứng. Chưa có Firebase SDK hoặc database. Xem [hợp đồng backend](docs/BACKEND_CONTRACT.md).

## Kiểm tra

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

[Xem phân công công việc 3 tuần](PHAN_CONG_3_TUAN.md)
