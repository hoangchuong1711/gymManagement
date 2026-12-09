# Firestore Standard — hợp đồng dữ liệu tuần 1

Database: `(default)` của project `gymmanagerment-57a90`. Mọi thời điểm lưu dạng Firestore Timestamp; giá là số nguyên VND. PT là nhân viên, không có tài khoản Auth. Gói và PT được ẩn bằng `active: false`, không xóa.

| Collection / ID | Trường chính | Quyền ghi |
|---|---|---|
| `users/{uid}` | `name`, `email`, `phone`, `role`, `locked`, `createdAt` | Chủ tài khoản sửa liên hệ; Admin tạo thủ công trên Console |
| `packages/{id}` | `name`, `type` (`GYM/PT/COMBO`), `priceVnd`, `durationDays`, `ptSessions`, `description`, `active` | Admin |
| `trainers/{id}` | `name`, `phone`, `specialty`, `description`, `active`, `photoUrl` (tùy chọn) | Admin |
| `memberships/{uid}` | `memberId`, `packageId`, `packageName`, `expiresAt`, `updatedAt`, `lastPurchaseId` | Transaction mua gói |
| `purchases/{uid_requestId}` | `memberId`, `requestId`, `packageId`, `packageName`, `type`, `priceVnd`, `durationDays`, `ptSessions`, `trainerId` (PT/COMBO), `purchasedAt` | Chỉ tạo một lần trong transaction |
| `ptEntitlements/{purchaseId}` | `memberId`, `trainerId`, `purchaseId`, `totalSessions`, `usedSessions`, `reservedSessions` | Transaction mua gói |
| `ptBookings/{id}` | `memberId`, `trainerId`, `startsAt`, `endsAt`, `status` | Tuần 2 |
| `workoutPlans/{id}` | `memberId`, `dateKey`, `title` | Tuần 3 |
| `checkIns/{id}` | `memberId`, `checkedInAt` | Tuần 2 |
| `announcements/{id}` | `title`, `body` | Tuần 3 |

`ptSessions` là tên trường đã có trong form gói của B; không đổi sang `sessions`. `PurchaseService.purchasePackage(packageId, trainerId, requestId)` dùng UID đăng nhập, đọc giá từ `packages`, tạo purchase id xác định từ UID và requestId rồi cộng dồn hạn bằng `GymRules.extendedExpiry`. PT/COMBO tạo entitlement riêng theo purchase, không gộp quyền lợi cũ. `requestId` phải giữ nguyên khi thử lại cùng thao tác.

Transaction phía app phải được Security Rules kiểm tra chéo với gói và các tài liệu ghi cùng batch. Chưa có thanh toán thật: nút xác nhận là mua mô phỏng.
