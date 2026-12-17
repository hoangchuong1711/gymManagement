# Báo cáo A — Tuần 3

## 1. Giới thiệu

GYMCLT là ứng dụng Android quản lý phòng gym, hội viên, gói tập, check-in QR và lịch huấn luyện viên cá nhân. Ứng dụng viết bằng Java, giao diện XML, dùng Firebase Authentication và Cloud Firestore.

## 2. Yêu cầu chức năng chính

- Admin quản lý tài khoản hội viên, gói tập, PT, thông báo và check-in.
- Member xem/mua gói, tạo QR, xem lịch sử check-in, bảng tin và đặt buổi PT.
- Thông báo có tiêu đề, nội dung, loại (`CLOSED`, `MAINTENANCE`, `HOURS`, `OFFER`, `OTHER`), người đăng, thời gian và trạng thái ẩn/hiện; loại phục vụ bộ lọc.
- Member chỉ xem thông báo đang hoạt động; trạng thái đã đọc được lưu riêng theo hội viên.
- Không gửi push notification trong phạm vi hiện tại.

## 3. Use case

```mermaid
flowchart LR
  Admin((Admin)) --> A1[Đăng thông báo]
  Admin --> A2[Ẩn thông báo]
  Member((Member)) --> M1[Xem bảng tin]
  Member --> M2[Đọc thông báo]
  M2 --> M3[Lưu trạng thái đã đọc]
  M4[Trang chủ Member] --> M1
```

## 4. Mô hình dữ liệu Firestore

```text
users/{uid}
  name, email, phone, role, locked, createdAt

announcements/{announcementId}
  title, body, type, active, createdBy, createdAt

announcementReads/{uid_announcementId}
  memberId, announcementId, readAt
```

`type`: `CLOSED`, `MAINTENANCE`, `HOURS`, `OTHER`. Admin tạo thông báo đang hoạt động và chỉ được đổi `active` từ `true` sang `false`; không xóa cứng. Mỗi Member chỉ tạo được biên nhận đọc cho chính mình và một thông báo đang hoạt động.

## 5. Luồng thực hiện

Admin mở **Quản lý thông báo**, nhập tiêu đề/nội dung, chọn loại và đăng. Danh sách Admin có thể xem cả thông báo đang hoạt động lẫn đã ẩn; thao tác ẩn cần xác nhận. Member Home hiển thị tối đa ba thông báo đang hoạt động mới nhất. Mở **Bảng tin** để xem toàn bộ, thời gian/loại, mở thẻ để đọc và lưu trạng thái đã đọc. Không cần Firestore composite index vì truy vấn lọc đơn và sắp xếp tại ứng dụng.

## 6. Trạng thái và kiểm tra demo

- Các màn bảng tin, Home Member, danh sách hội viên và dữ liệu hồ sơ thể hiện trạng thái tải, rỗng hoặc lỗi; có thao tác thử lại khi truy vấn lỗi.
- Bộ dữ liệu demo: tài khoản Admin; Member đang hoạt động; thông báo thuộc đủ bốn loại; một thông báo đã ẩn; ít nhất một thông báo chưa đọc và một đã đọc.
- Kịch bản: Admin đăng thông báo → Member thấy thông báo trên Home → mở bảng tin và đọc → nhãn `MỚI` biến mất → Admin ẩn thông báo → thông báo không còn xuất hiện ở phía Member.

## 7. Cấu trúc mã liên quan

- `ui/announcements/`: màn quản lý thông báo, bảng tin Member và adapter danh sách.
- `data/repository/AnnouncementRepository.java`: truy vấn, đăng/ẩn và ghi nhận đã đọc.
- `res/layout/announcement_*.xml`: giao diện các màn và dòng thông báo.
- `res/layout/home_member.xml`, `home_admin.xml`: điểm vào bảng tin và quản lý thông báo.
- `res/navigation/main_graph.xml`, `MainActivity.java`: khai báo và điều hướng màn.
- `firestore.rules`: kiểm soát vai trò và dữ liệu thông báo.
