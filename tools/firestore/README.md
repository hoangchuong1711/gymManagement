# Kiểm tra sửa lỗi đặt PT

Hai công cụ ở đây không thuộc mã chạy trên Android, không dùng Cloud Functions.

## Kiểm thử Rules trên máy

Khởi động Firestore Emulator với project thử `demo-gym-pt-fixes`, cổng 8085 và file `firestore.rules`. Ví dụ PowerShell, sau khi Firebase CLI đã tải emulator:

```powershell
java -jar "$env:USERPROFILE/.cache/firebase/emulators/cloud-firestore-emulator-v1.22.0.jar" --host 127.0.0.1 --port 8085 --project_id demo-gym-pt-fixes --rules firestore.rules
```

Ở terminal khác, từ thư mục gốc dự án:

```powershell
node tools/firestore/pt-booking.test.mjs
```

Script chỉ truy cập localhost và project demo cố định. Nó kiểm tra đặt/hủy/đặt lại, hoàn lượt một lần, lịch cũ, tranh ca, một Member dùng hai gói khác nhau đặt hai PT cùng giờ, quyền đọc/ghi và cấu trúc dữ liệu. Các fixture được đặt ID riêng cho mỗi lần chạy; không truy cập Firebase thật.

## Bổ sung khóa cho lịch cũ

`backfill-member-slots.mjs` dùng phiên Firebase CLI đã đăng nhập, không in hoặc lưu token. Đặt biến `FIREBASE_CLI_DIR` tới thư mục package `firebase-tools` đã cài.

- `node tools/firestore/backfill-member-slots.mjs`: chỉ đọc, báo số lịch và khóa còn thiếu.
- Thêm `--apply`: tạo khóa còn thiếu cùng marker trong một commit, kiểm tra phiên bản lịch trước ghi. Không sửa/xóa lịch hay số lượt. Dừng nếu có lịch trùng hoặc khóa không khớp.
- Thứ tự khi chuyển database khác sang mô hình mới: kiểm tra dry-run → triển khai Rules mới → chạy backfill → phát bản Android mới. Rules chặn đặt mới nếu chưa có marker hoàn tất.
- Database `(default)` của `gymmanagerment-57a90` đã hoàn tất ngày 17/12/2026: **3 lịch, 3 khóa, 0 khóa thiếu**.
- Bản Android cũ không hỗ trợ mã lịch và khóa mới; mọi thiết bị cần cập nhật để đặt/hủy PT.
