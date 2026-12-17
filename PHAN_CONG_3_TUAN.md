# PHÂN CÔNG CÔNG VIỆC 3 TUẦN: gymManagement

Ứng dụng di động quản lý phòng gym (Android, Java + XML, Firebase Auth + Firestore).
Nhóm 3 người: **A**, **B**, **C**. Mỗi người sở hữu trọn một mảng để ít đụng file của nhau.

## 1. Tổng quan

| Người | Phụ trách chính |
|---|---|
| **A** | Tài khoản, phân quyền, điều hướng, Home, hồ sơ, quản lý Member (Admin), lịch sử check-in, thông báo, Security Rules, báo cáo |
| **B** | Gói tập (Admin quản lý, Member mua), QR sinh/quét, kiểm tra check-in, combo, doanh thu, chuẩn hóa UI |
| **C** | Dữ liệu Firestore (DTO, repository), PT (Admin + Member), đặt lịch, hủy lịch, lịch tuần, kế hoạch tập |

## 2. Quyết định kỹ thuật đã chốt

- Không dùng Cloud Functions; đặt/hủy lịch dùng Firestore Transaction và Security Rules để chạy trên gói Firebase miễn phí.
- **Mật khẩu chỉ nằm ở Firebase Authentication** (đã băm). Firestore chỉ lưu hồ sơ `users/{uid}`, **không có mật khẩu**.
- **Đăng ký luôn tạo role MEMBER.** Tài khoản **Admin tạo thủ công trên Firebase Console** (không tạo từ trong app).
- **PT là nhân viên, không có tài khoản đăng nhập.**
- Tiền là số nguyên VND (`long`), timestamp là epoch milliseconds, múi giờ `Asia/Ho_Chi_Minh`, tuần bắt đầu thứ Hai.
- Buổi PT dài 90 phút, bắt đầu từ 06:00 đến 21:30, khoảng `[start, end)` cho phép hai buổi nối tiếp.
- **Quy ước nghiệp vụ chốt ở ngày 1:**
  - Giới hạn check-in: **2 lượt/ngày**.
  - QR sống **60 giây** (làm mới mỗi 30-60 giây).
  - Hủy lịch PT: được hủy **trước 24 giờ**, hoàn buổi.
  - Đặt lịch PT trừ lượt ngay. Member hủy trước 24 giờ được hoàn lượt; quá hạn không hủy được và mất lượt dù có đến hay không. QR check-in **không** trừ buổi PT.
  - Gia hạn bởi Admin **không tạo doanh thu**.
  - Ẩn gói/PT thay vì xóa cứng; Member đã mua gói bị ẩn vẫn giữ nguyên quyền lợi.

## 3. Quy tắc làm việc nhóm

- Mỗi người một nhánh Git (`feature/auth`, `feature/qr`, `feature/pt`), merge vào `main` qua Pull Request, người khác duyệt.
- Họp 15 phút mỗi 2 ngày: đang làm gì, vướng gì, cần ai bàn giao.
- Không sửa file của người khác khi chưa báo.
- Tiền tố tên layout để tránh xung đột Git: **A** dùng `auth_`, `home_`, `profile_`, `member_`, `noti_`; **B** dùng `pkg_`, `qr_`, `stats_`; **C** dùng `pt_`, `cal_`.
- Cấu trúc UI tách theo vai trò: `ui/auth`, `ui/member/...`, `ui/admin/...`.
- **Test camera/QR trên máy thật**, không dùng emulator.

---

# TUẦN 1: Nền tảng và luồng mua gói (ngày 1-7)

| Người làm | Tính năng | Nhiệm vụ cần làm |
|---|---|---|
| **A**<br>Tài khoản, điều hướng, Home, hồ sơ | 1. Đăng ký / đăng nhập / đăng xuất<br>2. Phân quyền Admin / Member<br>3. Khung điều hướng + Home (Member, Admin)<br>4. Xem / sửa thông tin cá nhân | **Ngày 1:** tạo Firebase project, bật Auth (Email/Password) + Firestore, thêm `google-services.json`, mời B và C; cả nhóm build chạy được.<br><br>**Ngày 2:** viết `FirebaseAuthRepository` (đăng ký, đăng nhập, đăng xuất, LiveData user hiện tại). Đăng ký gồm 2 bước: tạo tài khoản ở Firebase Auth, rồi ghi `users/{uid}` (`fullName`, `email`, `phone`, `role: "MEMBER"`, `locked: false`, `createdAt`), **không có mật khẩu**. Nếu ghi hồ sơ lỗi thì xóa tài khoản Auth vừa tạo để không bị "mồ côi". Khi đăng nhập mà chưa có hồ sơ thì báo lỗi rõ ràng rồi đăng xuất.<br><br>**Ngày 3 - Màn Đăng nhập:** ô email, ô mật khẩu (nút hiện/ẩn), nút `Đăng nhập`, link `Chưa có tài khoản? Đăng ký`. Kiểm tra rỗng, sai định dạng email; loading khi gọi; báo lỗi bằng Snackbar (đổi lỗi Firebase sang tiếng Việt: email đã đăng ký, mật khẩu yếu, mất mạng...).<br>**Màn Đăng ký:** họ tên, email, số điện thoại, mật khẩu, nhập lại mật khẩu, nút `Đăng ký`; kiểm tra mật khẩu khớp, tối thiểu 6 ký tự; khóa nút khi đang gọi.<br>**Tạo tài khoản Admin (ngày 2-3):** tạo thủ công trên Firebase Console (Authentication → Add user, rồi tạo `users/{uid}` với `role: "ADMIN"`, hoặc đăng ký thường rồi sửa `role`). Ghi tài khoản vào chỗ chung để cả nhóm dùng, **B cần để thêm gói từ ngày 4**.<br><br>**Ngày 4 - Điều hướng:** đăng nhập xong đọc `Role`, MEMBER vào nav graph Member, ADMIN vào nav graph Admin; mở lại app vẫn giữ phiên.<br>**Home Member:** lời chào theo tên, thẻ trạng thái gói (khung trống, B gắn dữ liệu sau), 4 ô lối tắt `Gói tập`, `QR`, `PT`, `Lịch tập`, khu thông báo mới (khung trống, ghi `Sắp ra mắt`). Bottom nav: Home, Gói, QR, Lịch, Cá nhân.<br>**Home Admin:** 4 ô lối tắt `Gói tập`, `Member`, `PT`, `Quét QR`, khung thống kê (để trống). Bottom nav riêng cho Admin.<br><br>**Ngày 5 - Hồ sơ:** hiển thị họ tên, email (không sửa), số điện thoại, role; nút `Sửa` mở form, lưu lên Firestore; nút `Đăng xuất` có hộp thoại xác nhận.<br><br>**Ngày 6:** viết Security Rules bản đầu (Member chỉ tạo hồ sơ của mình với `role == MEMBER`, chỉ đọc/sửa hồ sơ của mình, **không tự đổi `role` và `locked`**; Admin đọc được mọi hồ sơ); tạo dữ liệu mẫu.<br><br>**Ngày 7:** tích hợp, test chéo, sửa lỗi. |
| **B**<br>Gói tập (Admin quản lý, Member mua) | 1. Admin: CRUD gói tập, ẩn gói thay vì xóa<br>2. Member: xem danh sách gói, chi tiết gói<br>3. Member: đăng ký gói (nút `Xác nhận`)<br>4. Member: xem trạng thái gói, số ngày còn lại | **Ngày 1:** thêm RecyclerView, Navigation, Material; dựng `MainActivity` + nav graph khung (auth / member / admin).<br><br>**Ngày 2:** theme, màu chính, style nút/thẻ/ô nhập dùng chung; layout item gói tập (tên, giá, thời hạn).<br><br>**Ngày 3 - Admin, danh sách gói (dùng dữ liệu giả):** RecyclerView hiển thị tên gói, loại (GYM/PT/COMBO), giá, thời hạn, trạng thái (đang bán / đã ẩn); nút `+` thêm gói; bộ lọc tất cả hoặc chỉ gói đang bán.<br>**Form thêm/sửa gói:** tên, loại, giá VND, số ngày (gói tập) hoặc số buổi (gói PT), mô tả, công tắc `Đang bán`. Kiểm tra: tên không rỗng, giá > 0, ngày/buổi > 0.<br>Chưa nối Firestore thì dùng **repository giả lưu trong bộ nhớ** (hoặc thêm vài gói thẳng trên Console) để giao diện chạy và test được.<br><br>**Ngày 4 - Nối Firestore:** thay repository giả bằng repository thật của C (chỉ đổi một chỗ vì dùng interface); đăng nhập bằng tài khoản Admin của A. Gạt công tắc để ẩn gói, **không có nút xóa cứng**; gói ẩn không hiện bên Member.<br><br>**Ngày 5 - Member, danh sách gói:** thẻ gói gồm tên, giá, thời hạn, nhãn loại; bấm vào mở chi tiết (mô tả, quyền lợi).<br>**Màn xác nhận mua:** tóm tắt gói, giá, ngày hiệu lực dự kiến (còn hạn thì ghi `cộng dồn`), nút `Xác nhận`. Gọi `PurchaseService` của C; thành công thì thông báo và quay về, thất bại thì báo lỗi.<br><br>**Ngày 6 - Trạng thái gói:** thẻ hiển thị tên gói, ngày hết hạn, **số ngày còn lại** (dùng `GymRules`), nhãn `Còn hạn / Sắp hết (≤7 ngày) / Hết hạn`. Gắn vào Home Member của A. Chưa có gói thì hiện `Chưa có gói, đăng ký ngay` kèm nút dẫn tới danh sách gói.<br><br>**Ngày 7:** tích hợp, test chéo, sửa lỗi. |
| **C**<br>Dữ liệu Firestore, PT (Admin), logic mua gói | 1. Cấu trúc dữ liệu Firestore + DTO/mapper<br>2. Repository đọc dữ liệu (gói, PT, membership)<br>3. Dịch vụ mua gói (transaction, cộng dồn, lưu giá lúc mua)<br>4. Admin: quản lý PT (thêm, sửa, ẩn) | **Ngày 1:** chốt sơ đồ collection Firestore (`users`, `packages`, `memberships`, `purchases`, `trainers`, ...), ghi vào `docs/`. **Thống nhất với B tên collection và tên trường của gói** (`packages`: `name`, `type`, `priceVnd`, `durationDays` hoặc `sessions`, `description`, `active`) **trước ngày 3**. Chốt các quy ước nghiệp vụ ở mục 2. Thống nhất giao diện hàm `PurchaseService` với B **trước ngày 4**.<br><br>**Ngày 2:** DTO + mapper cho toàn bộ model (timestamp, enum, trường thiếu), vì model domain không dùng trực tiếp với Firestore được.<br><br>**Ngày 3:** `FirestoreGymRepository`: quan sát danh sách gói (có cờ đang bán), trainer, membership của user hiện tại, trả LiveData. Báo B ngay khi xong.<br><br>**Ngày 4 - Admin, quản lý PT:** màn danh sách PT (ảnh đại diện, tên, chuyên môn, trạng thái); nút `+` thêm.<br>**Form PT:** họ tên, số điện thoại, chuyên môn, mô tả ngắn, công tắc `Đang làm việc`. PT **không có tài khoản đăng nhập**; ẩn chứ không xóa cứng.<br><br>**Ngày 5 - `PurchaseService`:** một transaction gồm (1) đọc gói, lấy giá từ server, (2) tạo `Purchase` lưu giá tại thời điểm mua, (3) tạo/cập nhật `Membership` với hạn mới = `GymRules.extendedExpiry` (còn hạn thì cộng dồn), (4) dùng `requestId` chống bấm trùng.<br><br>**Ngày 6:** unit test: mua lần đầu, cộng dồn khi còn hạn, mua lại khi đã hết hạn, trùng `requestId`. Hỗ trợ B nối vào UI.<br><br>**Ngày 7:** tích hợp, test chéo, sửa lỗi. |

### Mốc 1 (hết ngày 7)

1. Đăng ký tài khoản mới, đăng nhập, thoát app mở lại vẫn còn phiên.
2. Đăng nhập Admin thấy Home Admin, tạo và ẩn được gói tập, thêm được PT.
3. Đăng nhập Member thấy Home Member, thấy gói đang bán, mua được, Home hiện đúng số ngày còn lại.
4. Mua thêm gói khi còn hạn thì ngày hết hạn được cộng dồn.

### Phụ thuộc tuần 1

- **B cần A:** tài khoản Admin (ngày 2-3) để thêm gói; nav graph và Home (ngày 4) để gắn thẻ trạng thái gói ngày 6.
- **B cần C:** repository (ngày 3) và `PurchaseService` (ngày 5); thống nhất tên trường gói trước ngày 3.

---

# TUẦN 2: QR check-in, quản lý Member, PT (ngày 8-14)

| Người làm | Tính năng | Nhiệm vụ cần làm |
|---|---|---|
| **A**<br>Quản lý Member, lịch sử check-in, màn kết quả quét | 1. Admin: xem, khóa/mở tài khoản, gia hạn Member<br>2. Member: xem lịch sử check-in<br>3. Admin: màn kết quả quét + danh sách check-in hôm nay<br>4. Admin: xem lịch PT | **Ngày 8 - Admin, danh sách Member:** RecyclerView gồm họ tên, email, tên gói hiện tại, ngày hết hạn, nhãn trạng thái (`Còn hạn / Hết hạn / Bị khóa`). Bấm vào mở chi tiết: thông tin cá nhân, gói đang dùng, lịch sử mua, lịch sử check-in.<br><br>**Ngày 9 - Khóa / mở tài khoản:** nút `Khóa` / `Mở khóa` trong chi tiết, có hộp thoại xác nhận, ghi cờ `locked` vào `users/{uid}`. Member bị khóa đăng nhập vẫn thấy thông báo `Tài khoản đã bị khóa`. **Xong trước ngày 11 vì B cần để kiểm tra check-in.**<br><br>**Ngày 10 - Gia hạn Member:** form nhập số ngày cộng thêm, dùng `GymRules.extendedExpiry`, **không tạo doanh thu**, có ghi chú lý do.<br><br>**Ngày 11 - Member, lịch sử check-in:** danh sách mới nhất trước, mỗi dòng gồm ngày, giờ vào, trạng thái; nhóm theo tháng; trạng thái rỗng `Chưa có lượt check-in`.<br><br>**Ngày 12 - Admin, màn kết quả quét (B gọi vào):** thẻ xanh `Hợp lệ` kèm tên Member, tên gói, hạn còn lại, số lượt hôm nay; thẻ đỏ `Từ chối` kèm **lý do** (QR hết hạn, tài khoản bị khóa, gói hết hạn, quá giới hạn trong ngày); nút `Quét tiếp`.<br>**Danh sách check-in hôm nay** cho Admin xem.<br><br>**Ngày 13 - Admin xem lịch PT:** lọc theo ngày hoặc theo PT; mỗi dòng gồm giờ, tên PT, tên Member, trạng thái (`Đã đặt / Hoàn thành / Đã hủy`).<br><br>**Ngày 14:** tích hợp, test chéo, sửa lỗi. |
| **B**<br>QR sinh/quét, kiểm tra check-in, combo | 1. Member: hiển thị QR cá nhân, tự đổi theo thời gian<br>2. Admin: quét QR bằng camera<br>3. Kiểm tra điều kiện và ghi check-in<br>4. Combo gói tập + gói PT | **Ngày 8 - Member, màn QR:** QR lớn ở giữa (ZXing), tên Member, tên gói, **đếm ngược giây** còn hiệu lực, nút `Làm mới`, tăng độ sáng màn hình khi mở màn này.<br><br>**Ngày 9 - Token QR:** mỗi 30-60 giây sinh token ngẫu nhiên, ghi `qrTokens/{uid}` kèm `expiresAt`; timer tự làm mới, thoát màn thì dừng timer.<br><br>**Ngày 10 - Admin, quét QR:** CameraX + ML Kit, khung ngắm, xin quyền camera (từ chối thì hiện hướng dẫn mở Cài đặt), nút bật đèn flash, chống quét trùng liên tiếp cùng một mã. **Test trên máy thật.**<br><br>**Ngày 11 - Transaction check-in:** kiểm tra theo thứ tự (1) token tồn tại và chưa hết hạn, (2) tài khoản không khóa, (3) gói còn hạn, (4) chưa quá 2 lượt/ngày. Hợp lệ thì tạo `CheckIn`, vô hiệu token; không hợp lệ thì trả mã lý do. **Không trừ buổi PT.**<br><br>**Ngày 12:** xử lý các tình huống lỗi: QR cũ, QR giả/sai định dạng, mất mạng, camera bị chiếm; nối kết quả với màn của A; test lại trên máy thật.<br><br>**Ngày 13 - Combo:** Admin tạo gói loại COMBO (1 gói tập + 1 gói PT); Member mua combo trong **một transaction** (tạo `Membership` + `PtEntitlement`, lưu giá lúc mua).<br><br>**Ngày 14:** tích hợp, test chéo, sửa lỗi. |
| **C**<br>PT cho Member, đặt lịch, hủy lịch | 1. Member: xem danh sách và thông tin PT<br>2. Mua gói PT theo số buổi, chọn PT<br>3. Đặt lịch, kiểm tra trùng và trừ lượt ngay<br>4. Hủy trước 24 giờ thì hoàn lượt; quá hạn không hủy được | **Ngày 8 - Member, danh sách PT:** thẻ PT (ảnh, tên, chuyên môn); bấm vào xem chi tiết; không hiện PT đã ẩn.<br><br>**Ngày 9 - Mua gói PT:** chọn gói PT theo số buổi, chọn PT, màn xác nhận, tạo `PtEntitlement` gắn `ptId` với số buổi còn lại.<br><br>**Ngày 10 - UI đặt lịch PT:** chọn PT, chọn ngày (lịch tháng), chọn giờ bắt đầu trong khung 06:00-21:30, bước 30 phút; hiển thị giờ kết thúc tự tính (+90 phút); giờ đã bị trùng thì làm mờ.<br><br>**Ngày 11 - Kiểm tra trùng:** dùng `GymRules` ở client, đồng thời **transaction `bookPt`** kiểm tra lại trên Firestore. Khoảng `[start, end)` cho phép hai buổi nối tiếp. Trùng thì báo `Khung giờ đã có người đặt, vui lòng chọn lại`; transaction trừ một buổi ngay khi giữ lịch thành công.<br><br>**Ngày 12 - Hủy lịch:** cho hủy trước 24 giờ, hoàn lại buổi đã trừ; quá hạn thì nút hủy bị khóa, buổi đã trừ không được hoàn.
<br><br>**Ngày 13 - Lịch Admin:** xem lịch theo ngày/PT và trạng thái; không có thao tác xác nhận thủ công vì lượt đã trừ từ lúc Member đặt.<br><br>**Ngày 14:** tích hợp, test chéo, sửa lỗi. |

### Mốc 2 (hết ngày 14)

Member hiện QR đổi theo thời gian; Admin quét, hệ thống chấp nhận hoặc từ chối kèm đúng lý do; Member đặt PT được, đặt trùng bị chặn; đặt lịch trừ lượt ngay, hủy trước 24 giờ được hoàn.

### Phụ thuộc tuần 2

- **B cần A:** khóa tài khoản (ngày 9) và màn kết quả (ngày 12) để nối check-in.
- **C cần:** `PtEntitlement` xong ngày 9 mới đặt lịch được; nút xác nhận buổi tập hiện trên màn lịch PT của A.

---

# TUẦN 3: Lịch tuần, thông báo, thống kê, hoàn thiện (ngày 15-21)

| Người làm | Tính năng | Nhiệm vụ cần làm |
|---|---|---|
| **A**<br>Thông báo, hoàn thiện Auth/Member, báo cáo | 1. Thông báo: Admin đăng, Member xem bảng tin<br>2. Trạng thái loading/rỗng/lỗi cho phần của A<br>3. Security Rules bản cuối<br>4. Báo cáo: giới thiệu, yêu cầu, use case, ERD | **Ngày 15 - Admin đăng thông báo:** form gồm tiêu đề, nội dung, loại (`Tạm nghỉ / Bảo trì / Đổi giờ hoạt động / Khác`), nút `Đăng`; danh sách đã đăng, cho ẩn thông báo.<br><br>**Ngày 16 - Member, bảng tin:** danh sách mới nhất trước, thẻ có nhãn loại và thời gian đăng; chấm `Mới` cho thông báo chưa đọc; hiện 2-3 thông báo mới nhất trên Home. **Không làm push notification.**<br><br>**Ngày 17 - Trạng thái màn hình:** thêm loading (spinner), rỗng (câu hướng dẫn), lỗi (nút `Thử lại`) cho Đăng nhập/Đăng ký, Hồ sơ, Home, danh sách Member, thông báo.<br><br>**Ngày 18 - Đóng băng tính năng.** Test chéo luồng của B và C, ghi lỗi vào bảng chung (mô tả, các bước tái hiện, mức độ).<br><br>**Ngày 19:** sửa lỗi; hoàn thiện Security Rules (Member không ghi được vào gói/giá/check-in của người khác, chỉ Admin ghi gói, PT, thông báo); unit test auth/role.<br><br>**Ngày 20 - Báo cáo:** giới thiệu đề tài, yêu cầu chức năng, sơ đồ use case, ERD / sơ đồ collection.<br><br>**Ngày 21:** tập demo 2-3 lần, chuẩn bị dữ liệu mẫu (Member còn hạn, Member hết hạn, Member bị khóa). |
| **B**<br>Thống kê Admin, hoàn thiện gói/QR, báo cáo | 1. Admin: doanh thu theo tháng<br>2. Admin: số Member mới theo tháng<br>3. Trạng thái loading/rỗng/lỗi + chuẩn hóa UI toàn app<br>4. Báo cáo phần QR, APK | **Ngày 15 - Doanh thu theo tháng:** bộ chọn tháng/năm; tổng doanh thu = tổng giá trong `Purchase` (giá **lưu lúc mua**) trong tháng; hiện số giao dịch; gia hạn của Admin **không tính**.<br><br>**Ngày 16 - Số Member mới:** đếm `users` theo `createdAt` trong tháng, hiện cạnh doanh thu; đưa 2 chỉ số lên Home Admin.<br><br>**Ngày 17 - Trạng thái màn hình:** loading/rỗng/lỗi cho danh sách gói, mua gói, QR, quét, lịch sử check-in, thống kê.<br><br>**Ngày 18 - Đóng băng tính năng.** Test chéo luồng của A và C, ghi lỗi vào bảng chung.<br><br>**Ngày 19:** sửa lỗi; **chuẩn hóa UI toàn app** (bảng màu, icon, cỡ chữ, khoảng cách, tên nút thống nhất); unit test check-in (QR hết hạn, tài khoản khóa, gói hết hạn, vượt 2 lượt/ngày).<br><br>**Ngày 20 - Báo cáo:** sơ đồ tuần tự luồng QR check-in, ảnh chụp màn hình Member và Admin, mô tả các điều kiện từ chối.<br><br>**Ngày 21:** build APK dự phòng, kiểm tra thiết bị demo (pin, camera, mạng), tập demo. |
| **C**<br>Lịch tuần, kế hoạch tập, hoàn thiện PT, báo cáo | 1. Màn Lịch tập chung theo tuần<br>2. Kế hoạch tập (Member tự tạo)<br>3. Lịch PT tự xuất hiện trên lịch<br>4. Báo cáo phần PT/lịch, kịch bản demo | **Ngày 15 - Màn Lịch tập:** hiển thị 7 ngày (T2 đến CN), nút chuyển tuần trước/sau, nút `Hôm nay`, ngày hiện tại được tô nổi bật; mỗi ngày là một khối liệt kê mục lịch.<br><br>**Ngày 16 - Kế hoạch tập:** Member bấm vào ngày để thêm, ví dụ `T2: Ngực + Tay sau`, `T3: Chân`, `T4: Nghỉ`; sửa/xóa; lưu theo `dateKey` (`yyyy-MM-dd`).<br><br>**Ngày 17 - Lịch PT trên lịch chung:** buổi PT đã đặt tự xuất hiện (ví dụ `T2: 18:00-19:30, PT Minh`), màu khác với kế hoạch tập; bấm vào xem chi tiết/hủy. **Hai loại lịch dùng chung Calendar nhưng quản lý độc lập** (xóa kế hoạch không ảnh hưởng lịch PT và ngược lại). Thêm loading/rỗng/lỗi cho PT và lịch.<br><br>**Ngày 18 - Đóng băng tính năng.** Test chéo luồng của A và B, ghi lỗi vào bảng chung.<br><br>**Ngày 19:** sửa lỗi; dọn code, xóa code thừa và `Example*` test; unit test đặt lịch (trùng, nối tiếp, ngoài giờ), hủy lịch (trước/sau 24 giờ), trừ buổi.<br><br>**Ngày 20 - Báo cáo:** sơ đồ luồng đặt PT và kiểm tra trùng, mô tả lịch tuần, **viết kịch bản demo** (thứ tự thao tác, tài khoản dùng, dữ liệu mẫu).<br><br>**Ngày 21:** tập demo, chuẩn bị bộ câu hỏi giảng viên có thể hỏi (vì sao chọn Firebase, QR chống giả thế nào, cộng dồn hạn ra sao, mật khẩu lưu ở đâu). |

### Mốc 3 (hết ngày 21)

App chạy trọn vẹn các luồng chính trên máy thật, báo cáo xong, APK dự phòng sẵn sàng, đã tập demo.

---

## 4. Nếu còn thời gian (chỉ làm sau ngày 17, ưu tiên từ trên xuống)

| Việc | Người |
|---|---|
| Biểu đồ doanh thu | B |
| Tìm kiếm / lọc Member | A |
| Thống kê check-in theo ngày, giờ cao điểm | B |
| Thống kê lịch PT | C |
| Quên mật khẩu (`sendPasswordResetEmail`) | A |

## 5. Việc cắt nếu trễ tiến độ (cắt theo thứ tự)

1. Các mục "Nếu còn thời gian" ở trên.
2. Combo (ngày 13 của B; nếu B quá tải thì chuyển sang A).
3. Doanh thu chỉ hiện tổng số, không biểu đồ.
4. Hủy lịch PT (chỉ cho đặt, không cho hủy).

**Không được cắt:** Auth và phân quyền, mua gói, QR check-in, đặt PT có kiểm tra trùng.

Nếu hết ngày 7 chưa có Mốc 1 thì cắt bớt tuần 2 thay vì dồn tiếp.

## 6. Rủi ro cần canh

| Rủi ro | Cách phòng |
|---|---|
| Build lệch phiên bản giữa các máy (AGP 9.5.1, SDK 37, JDK 25) | Kiểm tra ngày 1, chạy `assembleDebug` trên cả 3 máy |
| Camera/quét QR lỗi trên emulator | Test sớm trên máy thật vào ngày 10 |
| Lệch tên trường Firestore giữa B và C | Chốt tên trường trước ngày 3 |
| B kẹt vì chưa có tài khoản Admin | A tạo Admin ở ngày 2-3 |
| Trễ tuần 1 kéo theo cả dự án | Họp mỗi 2 ngày, cắt scope tuần 2 nếu cần |
| Ghi mật khẩu vào Firestore | Tuyệt đối không; mật khẩu chỉ ở Firebase Auth |

## 7. Chuẩn bị demo

- Có sẵn: 1 tài khoản Admin, 1 Member trống (chưa có gói), 1 Member còn hạn, 1 Member hết hạn, 1 Member bị khóa, 3-4 gói mẫu, 2-3 PT mẫu.
- Mở sẵn Firebase Console (Authentication và Firestore) để giải thích kiến trúc.
- Dùng máy thật, có mạng, pin đầy; chuẩn bị APK dự phòng.
- Tập chạy kịch bản hoàn chỉnh ít nhất 2 lần trước ngày nộp.
