# Firestore tuần 2 A: rà soát quyền

Database `(default)` là Firestore Standard. Các truy vấn mới: `users` lọc `role == MEMBER`, Admin đọc `memberships`, `purchases`/`checkIns` lọc `memberId`, `checkIns` theo `checkedInAt` trong ngày, Admin đọc `ptBookings` và `trainers`.

```json
{
  "score": 4,
  "summary": "Quyền đọc PII giới hạn cho chủ tài khoản hoặc Admin; cập nhật khóa và gia hạn chỉ dành cho Admin. Cần kiểm thử hành vi trên Firestore Emulator trước khi phát hành rộng.",
  "findings": [
    {
      "check": "Business logic vs. rules",
      "severity": "minor",
      "issue": "Admin có thể cập nhật hạn membership mà không tạo bản ghi membershipExtensions nếu bỏ qua app.",
      "recommendation": "Nếu cần nhật ký bất biến bắt buộc, ràng buộc membership update với extensionId và getAfter trong cùng transaction."
    }
  ]
}
```

Đã rà các nhánh create/update: Member không thể tự đổi role/locked hoặc gia hạn. Admin chỉ đổi `locked` của tài khoản MEMBER. Giá gói và lịch sử mua không sửa được từ màn quản lý hội viên. Chưa có quyền tạo check-in và đặt PT; B/C sẽ bổ sung ở phần việc của họ.
