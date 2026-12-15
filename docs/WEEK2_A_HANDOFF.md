# Bàn giao A tuần 2

- Nhánh: `feature/member-week2` tạo từ `develop`.
- Admin: bottom nav **Hội viên** → danh sách → chi tiết. Có khóa/mở khóa, gia hạn gói và xem lịch sử mua/check-in. Home Admin có lối vào check-in hôm nay và lịch PT.
- Member: ô **Lịch sử** trên Home mở lịch sử check-in theo tháng.
- B nối màn kết quả quét qua destination `R.id.checkin_result_screen`. Bundle nhận `valid` (boolean); khi hợp lệ: `memberName`, `packageName` (string), `remainingDays` (long), `todayCount` (int); khi từ chối: `reason` hoặc `reasonCode` (`QR_EXPIRED`, `ACCOUNT_LOCKED`, `PACKAGE_EXPIRED`, `DAILY_LIMIT`). Nút **Quét tiếp** quay lại màn trước.
- C ghi `ptBookings` với `memberId`, `trainerId`, `trainerName`, `startsAt`, `endsAt`, `status` (`BOOKED`/`COMPLETED`/`CANCELLED`). Booking mới có `sessionCharged=true`: trừ lượt ngay lúc đặt; hủy trước 24 giờ thì hoàn lại. Booking cũ thiếu trường này vẫn được hủy theo bộ đếm reserved cũ.
- Gia hạn thủ công cập nhật `memberships/{uid}.expiresAt` và tạo `membershipExtensions/{id}` có lý do; không tạo `purchases`, nên không tính doanh thu.
- Rules tuần 2 A đã triển khai lên Firestore `(default)` của `gymmanagerment-57a90`. Rules hiện chỉ cho **đọc** `checkIns` và `ptBookings`; B/C bổ sung quyền ghi có kiểm tra khi triển khai phần của họ.
