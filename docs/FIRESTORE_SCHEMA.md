# Firestore Standard — hợp đồng dữ liệu

Database: `(default)` của project `gymmanagerment-57a90`. Mọi thời điểm lưu dạng Firestore Timestamp; giá là số nguyên VND. PT là nhân viên, không có tài khoản Auth. Gói và PT được ẩn bằng `active: false`, không xóa.

| Collection / ID | Trường chính | Quyền ghi |
|---|---|---|
| `users/{uid}` | `name`, `email`, `phone`, `role`, `locked`, `createdAt` | Chủ tài khoản sửa liên hệ; Admin tạo thủ công trên Console |
| `packages/{id}` | `name`, `type` (`GYM/PT`), `priceVnd`, `durationDays`, `ptSessions`, `description`, `active` | Admin |
| `trainers/{id}` | `name`, `phone`, `specialty`, `description`, `active`, `photoUrl` (tùy chọn) | Admin |
| `memberships/{uid}` | `memberId`, `packageId`, `packageName`, `expiresAt`, `updatedAt`, `lastPurchaseId` | Transaction mua gói |
| `purchases/{uid_requestId}` | `memberId`, `requestId`, `packageId`, `packageName`, `type`, `priceVnd`, `durationDays`, `ptSessions`, `purchasedAt` | Chỉ tạo một lần trong transaction |
| `ptEntitlements/{purchaseId}` | `memberId`, `purchaseId`, `totalSessions`, `usedSessions`, `reservedSessions`, `lastBookingId` sau khi đặt | Mua gói tạo; đặt lịch cộng lượt giữ chỗ |
| `ptBookings/{slotId}` | `memberId`, `trainerId`, `trainerName`, `entitlementId`, `slotGroup`, `startsAt`, `endsAt`, `status` | Transaction đặt lịch |
| `ptSlots/{slotId}` | `trainerId`, `slotGroup`, `bookingId`, `startsAt`; không có dữ liệu hội viên | Transaction đặt lịch; chỉ tạo một lần |
| `workoutPlans/{id}` | `memberId`, `dateKey`, `title` | Tuần 3 |
| `checkIns/{id}` | `memberId`, `checkedInAt` | Tuần 2 |
| `announcements/{id}` | `title`, `body` | Tuần 3 |
| `membershipExtensions/{id}` | `memberId`, `adminId`, `days`, `reason`, `previousExpiry`, `newExpiry`, `createdAt` | Admin gia hạn thủ công; không tính doanh thu |

`ptSessions` là tên trường đã có trong form gói của B; không đổi sang `sessions`. `PurchaseService.purchasePackage(packageId, requestId)` dùng UID đăng nhập, đọc giá từ `packages`, tạo purchase id xác định từ UID và requestId rồi cộng dồn hạn bằng `GymRules.extendedExpiry`. Gói PT tạo entitlement riêng theo purchase; người tập chọn PT khi đặt từng buổi. `requestId` phải giữ nguyên khi thử lại cùng thao tác.

Ca PT là 07:00, 10:00, 13:00, 17:00, 20:00 theo giờ Việt Nam, dài 90 phút. `slotId = trainerId_utcMidnightMillis_slotGroup` nên hai giao dịch đồng thời không thể tạo cùng `ptSlots/{slotId}`. App hiển thị 7 ngày tới; khi bấm xác nhận, transaction kiểm tra lại chỗ trống, PT còn hoạt động và lượt còn lại rồi tạo booking, slot và tăng `reservedSessions` cùng lúc. Booking hiện không có thao tác hủy; không tự giảm lượt giữ chỗ.

Transaction phía app phải được Security Rules kiểm tra chéo với gói và các tài liệu ghi cùng batch. Chưa có thanh toán thật: nút xác nhận là mua mô phỏng.
