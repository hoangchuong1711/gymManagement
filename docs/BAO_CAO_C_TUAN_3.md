# C tuần 3 — Lịch tập

## Chức năng

- Member mở tab Lịch tập, xem tuần từ thứ Hai đến Chủ nhật, chuyển tuần và quay về hôm nay.
- Ngày hiện tại có tiêu đề màu cam. Kế hoạch cá nhân màu xanh, buổi PT màu cam.
- Thêm, sửa, xóa kế hoạch theo ngày; lưu trong workoutPlans với memberId, dateKey, title.
- Lịch PT đọc từ ptBookings, không hiển thị lịch đã hủy. Bấm buổi để xem thông tin và hủy nếu còn hơn 24 giờ.
- Hủy dùng transaction hiện có: hoàn usedSessions cho booking mới hoặc reservedSessions cho booking cũ; xóa slot để người khác đặt.
- Xóa kế hoạch cá nhân không thay đổi lịch PT.
- Listener dừng khi màn hình dừng; có trạng thái tải, rỗng, lỗi và thử lại.

## Kịch bản demo

1. Đăng nhập Member, mở Lịch tập, xác nhận ngày hiện tại và tuần hiện tại.
2. Chuyển sang tuần sau, thêm “Ngực + Tay sau” vào một ngày.
3. Sửa thành “Chân”, mở lại màn để kiểm tra dữ liệu lưu.
4. Đặt một ca PT, quay lại Lịch tập: buổi PT xuất hiện đúng ngày và giờ.
5. Hủy buổi còn hơn 24 giờ: lịch biến mất và lượt được hoàn.
6. Với ca còn dưới 24 giờ, chi tiết không có thao tác hủy.
7. Xóa kế hoạch cá nhân, kiểm tra lịch PT còn nguyên.
8. Mất mạng/thất bại quyền truy cập: hiển thị lỗi thay vì báo đã lưu.

## Giải thích khi báo cáo

- Firebase Auth xác định người dùng; Rules chỉ cho Member đọc/ghi kế hoạch của mình.
- QR check-in độc lập với số buổi PT.
- Đặt PT giữ slot và trừ lượt trong transaction; tranh cùng slot chỉ một giao dịch thành công.
- Kế hoạch cá nhân là ghi chú tập luyện, không giữ chỗ PT.
- Múi giờ lịch là Asia/Ho_Chi_Minh.

## Phạm vi

Đã mở rộng kế hoạch theo frame 04: thêm/sửa/xóa bài tập, nhập số hiệp (1–100) và số lần mỗi hiệp (1–1000). Form và thẻ bài tập nằm trong XML; Java xử lý dữ liệu. Bài tập lưu trong workoutPlans/{planId}/exercises với name, sets, reps, createdAt; chỉ chủ kế hoạch được truy cập. Sửa tiêu đề giữ nguyên bài tập; xóa kế hoạch xóa các bài tập con trước. Danh sách hiện theo thứ tự thêm, chưa có thư viện bài tập hoặc kéo thả sắp xếp.

Kiểm tra bổ sung: thêm “Đẩy ngực tạ đòn”, 4 hiệp × 10 lần; mở lại lịch để kiểm tra lưu; sửa thành 3 × 12; thử số 0/để trống; xóa một bài và xóa kế hoạch có bài tập. Tài khoản khác không được đọc hoặc sửa bài tập của chủ kế hoạch.
Kiểm tra camera, thao tác hai thiết bị, chụp màn hình và tập demo cần thực hiện trên thiết bị thực tế; không coi build thành công là đã hoàn tất các bước này.
