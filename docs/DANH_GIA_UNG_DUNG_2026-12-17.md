# Đánh giá ứng dụng gymManagement

Ngày kiểm tra: 17/12/2026. Nhánh: `feature/workout-calendar`.

> Cập nhật sau báo cáo: theo yêu cầu sửa logic, P1-01, P1-02 và P2-01 đến P2-04 đã được xử lý ngày 17/12/2026. Build thành công, 17 unit test đạt, lint còn 0 errors (558 warnings). Bộ kiểm tra Firestore giả lập có 32 kiểm tra đạt, bao gồm bước tạo dữ liệu thử. Rules đã triển khai và 3 lịch PT hiện có đã được bổ sung khóa. Phần đánh giá bên dưới giữ nguyên để lưu bằng chứng trước sửa; các mục thẩm mỹ P3/P4 chưa thay đổi. Các máy khác cần cài bản app mới để đặt/hủy PT với Rules mới.

Đây là báo cáo đánh giá, **không phải danh sách thay đổi đã thực hiện**. Không sửa mã nguồn, giao diện, navigation hoặc Firestore Rules trong đợt kiểm tra này.

## 1. Kết luận

Giao diện chính đã tương đối đồng bộ, phần lớn màn đã duyệt có thể giữ nguyên. Các luồng mở màn, xem dữ liệu và back được kiểm tra chưa xuất hiện crash mới. Tuy nhiên, chưa nên coi toàn bộ nghiệp vụ đã đạt: có lỗi đặt lại ca PT sau khi hủy, thiếu chặn một hội viên đặt trùng giờ với hai PT, và nút mua gói PT dẫn sai màn khi đã hết lượt.

## 2. Phạm vi và kết quả kiểm tra

| Hạng mục | Kết quả |
|---|---|
| Emulator | Medium Phone API 37, `emulator-5554`; kiểm tra trực tiếp cả Member và Admin |
| Build debug | `:app:assembleDebug` thành công |
| Unit test | **16/16 đạt**, không lỗi, không bỏ qua; 4 lớp test GymDates, GymRules, PtBookingSlot, PurchaseRules |
| Android Lint | **Không đạt: 7 errors, 557 warnings** |
| Crash trong thao tác đã thử | Không quan sát thấy crash mới; crash buffer còn StackOverflowError lúc 15:13 trước đợt thao tác này, không tính là lỗi tái hiện mới |
| Dữ liệu thật | Không xác nhận mua gói, đặt/hủy ca, gia hạn, khóa tài khoản, ẩn/hiện hay đăng thông báo; form PT trống được thử validation và không tạo dữ liệu |
| Tác động tự động | Mở màn QR Member có tạo token theo luồng của ứng dụng; không quét tiêu thụ token/check-in mới |
| Hạn chế | Chưa thử Android 24/25, tablet, xoay màn hình, chữ hệ thống lớn, mất mạng, khởi động lại tiến trình, hai máy ghi đồng thời, quét QR thật qua camera |

16 unit test chỉ kiểm tra một phần logic; không thay thế kiểm thử Firebase, camera hoặc toàn bộ giao diện. Không có bộ `app/src/androidTest` trong cây nguồn đã rà. Các kết luận về Rules dưới đây dựa trên **file local**, không xác nhận lại phiên bản đang triển khai trên Firebase.

### Đã thử trực tiếp

| Khu vực | Thao tác / kết quả |
|---|---|
| Home Member | Tải thẻ hội viên, lịch sắp tới, thông báo; màu chọn Trang chủ có hoạt động khi điều hướng |
| Lịch tập | Hiện PT và kế hoạch cá nhân, badge nhóm cơ, tên bài, thông tin phụ, hiệp/lần |
| Hộp thoại sửa bài | Mở/đóng; bật bàn phím vẫn thấy nút Đóng/Lưu; không lưu thay đổi |
| Thư viện bài tập | Mở từ lịch tập, chuyển Ngực sang Lưng, danh sách mẫu cập nhật |
| Lịch PT của tôi | Còn hạn ở trước, Hết hạn ở sau; gần tới trước và mới qua trước; chỉ ca đủ điều kiện hiện Hủy lịch |
| Xác nhận hủy PT | Nội dung đúng PT/ngày; bấm Giữ lịch, không hủy |
| Đặt PT | Dropdown, chọn PT, icon hồ sơ, ngày/giờ; hôm nay đã hết giờ thì khóa ca; chọn được đồng thời 07:00 và 10:00 |
| Gói Member | Danh sách GYM, mở chi tiết, sang xác nhận; hạn dự kiến cộng tiếp hạn hiện có; không bấm Xác nhận mua |
| Cá nhân Member | Thẻ trạng thái, ngày còn lại, thanh tiến độ; ô cam ngày đã tập và gạch xanh hôm nay |
| QR Member | Tạo mã được, thời hạn khoảng 02:00, hiện các điều kiện và lượt còn lại |
| Tổng quan Admin | Sau người dùng chuyển tài khoản, màn tải được và Tổng quan tô cam; thống kê/doanh thu/lượt gần đây hiện dữ liệu |
| Check-in hôm nay | Tổng lượt và danh sách hiện, nút back về Tổng quan được |
| Quản lý PT | Danh sách, lọc Đã ẩn, trạng thái rỗng; mở hồ sơ và form thêm; form trống bị báo lỗi họ tên |
| Quản lý gói | Danh sách, mở form; COMBO hiện cả thời hạn và số buổi; back về danh sách rồi Tổng quan được |
| Hội viên | Danh sách, mở chi tiết, lịch sử mua; mở màn Gia hạn, không xác nhận |
| Lịch PT Admin | Chọn ngày khác: hôm nay xanh; chuyển tháng: chọn ngày 1; back hoạt động |
| Thông báo Admin | Danh sách, lọc Đã ẩn, trạng thái rỗng; mở form đăng thông báo |
| QR Admin | Mở khung quét rồi back; tiếp tục dùng app không văng. Preview đen trên emulator nên chưa kết luận khả năng đọc QR thực tế |
| Cá nhân Admin | Mở và bật Sửa hồ sơ; rời form không lưu |

## 3. Lỗi và mức ưu tiên

### P1 — Cần sửa trước khi sử dụng nghiệp vụ PT thực tế

| Mã | Vấn đề | Bằng chứng / cách tái hiện | Tác động |
|---|---|---|---|
| P1-01 | **Ca đã hủy không đặt lại được theo Rules local** | `PtBookingManagementRepository.cancel()` giữ booking CANCELLED nhưng xóa slot. `PtBookingRepository.book()` dùng lại ID theo PT/ngày/giờ. `firestore.rules` hàm `validSlot()` đòi `!exists(bookingPath(id))`, còn update booking chỉ cho BOOKED → CANCELLED. Thử ở môi trường test: đặt ca >24h → hủy → đặt lại cùng PT/ca | UI có thể báo trống nhưng lần đặt sau bị từ chối, cả hội viên khác cũng bị ảnh hưởng. Kết luận từ code/Rules; chưa làm chuỗi ghi thật trong đợt audit |
| P1-02 | **Chưa chặn một Member đặt hai PT cùng giờ** | UI cho chọn ca 18/12 10:00 của PT khác dù Member đã có lịch 10:00 với một PT. Repository chỉ khóa theo `trainerId + ngày + giờ`; Rules local không có khóa tương ứng cho Member | Có thể phát sinh lịch không thể tham gia và mất thêm lượt. Đã xác nhận UI và rà code; không bấm xác nhận đặt trùng |

### P2 — Nên sửa sớm

| Mã | Vấn đề | Bằng chứng | Tác động |
|---|---|---|---|
| P2-01 | Nút **Mua gói PT** khi hết lượt dẫn vào Đặt PT | `MemberPtBookingsFragment.java:155` chọn nhãn theo `hasAvailableSessions`, nhưng dòng 67 điều hướng theo `hasPtPackage` | Người từng có gói nhưng hết lượt phải đi vòng để mua thêm. Lỗi xác định qua code, chưa tái hiện với tài khoản hết lượt |
| P2-02 | Hồ sơ PT Admin thiếu ghi chú dù Member thấy đầy đủ | Đã tái hiện cùng HLV: Member có nội dung, Admin hiện Chưa cập nhật. `TrainerListFragment.java:123` đọc `notes`, form và Member dùng `description` | Hiển thị sai/mất thông tin, không phải mất dữ liệu trong database |
| P2-03 | Lint còn 7 lỗi làm tác vụ kiểm tra không đạt | 5 lỗi thuộc API 26 trong styles dù minSdk 24; 1 lỗi thụt lề HomeFragment; 1 lỗi android:tint cần app:tint | Cần xử lý trước khi tuyên bố hỗ trợ Android 24/25 và trước pipeline bắt buộc lint. **Không đồng nghĩa 7 lỗi crash**, build debug vẫn thành công |
| P2-04 | Đặt nhiều ca chưa chốt toàn bộ lựa chọn tại lúc bấm xác nhận | `PtBookingFragment.bookNext()` đặt từng ca, mỗi lượt đọc lại `selectedTrainerId`, `selectedEntitlementId`, `selectedDay`. Các bộ chọn chưa bị vô hiệu hóa đồng bộ khi submitting | Nếu người dùng đổi lựa chọn trong lúc mạng chậm, các ca tiếp theo có nguy cơ dùng lựa chọn khác. Cần test tái hiện với độ trễ; đây là rủi ro qua code, chưa khẳng định đã xảy ra |

Chi tiết Lint:

| File | Lỗi |
|---|---|
| `res/values/admin_overview_styles.xml:12–16` | autoSizeTextType, autoSizeMinTextSize, autoSizeMaxTextSize, layout_marginVertical yêu cầu API 26 |
| `res/values/pt_admin_styles.xml:17` | paddingHorizontal yêu cầu API 26 |
| `ui/home/HomeFragment.java:245` | SuspiciousIndentation; phần render thông báo thụt lề gây hiểu nhầm phạm vi if |
| `res/layout/home_member.xml:286` | UseAppTint |

### P3 — Sửa nếu muốn đẹp và rõ ràng hơn

| Khu vực | Nhận xét |
|---|---|
| Sửa hồ sơ | Ô tên/điện thoại vuông, viền mặc định, chưa đồng bộ với các form bo góc. Không có nút Hủy rõ ràng trong chế độ sửa; hiện phải rời trang nếu không muốn lưu |
| Cá nhân Admin | Còn chữ “Thông tin hội viên và tiến độ tập luyện”, “Mã hội viên”; nên dùng nhãn phù hợp Admin |
| Ngày giờ Admin | Thông báo và một số dữ liệu chi tiết dùng dạng tháng/ngày/năm, AM/PM; các trang khác dùng ngày/tháng/năm. Nên thống nhất `dd/MM/yyyy`, `HH:mm` để tránh nhầm |
| Tóm tắt đặt PT | Sau khi chọn giờ, tiêu đề “TÓM TẮT ĐẶT LỊCH” xuất hiện hai lần: tiêu đề XML và chuỗi Java |
| Lịch PT của tôi | Có thêm dòng “Lịch PT của tôi” ngay dưới tiêu đề cùng tên, hơi thừa |
| Form đăng thông báo | 5 loại thông báo đang thành 4 ô hàng đầu và riêng “Khác” ở hàng sau; sử dụng được nhưng bố cục chưa cân |
| Lịch tập Member | Buổi đã kết thúc vẫn ghi “Đã đến giờ tập”; nên phân biệt đang diễn ra và đã qua. Nhãn hiện tại chưa chặn chức năng |
| Chữ phụ | Một số nhãn và thông tin phụ khá nhỏ/nhạt ở màn đặt PT, thư viện, thẻ quản lý. Emulator đang thu nhỏ nên cần đánh giá thêm trên điện thoại thật trước khi đổi cỡ chữ |

Các đề xuất thẩm mỹ **không tự mở khóa màn đã duyệt**.

### P4 — Có thể giữ nguyên / dọn khi thuận tiện

- Home Member, QR Member, thẻ gói, bảng lọc quản lý, thẻ hội viên và lịch PT Admin đã tương đối đồng bộ với bảng màu hiện tại; chưa thấy lý do phải thiết kế lại.
- 14 cảnh báo UnusedResources gồm hai layout dialog gói cũ, một số style/drawable/string. Ví dụ `dialog_package_details.xml`, `dialog_package_confirm.xml`, `CalendarPlanDialog`, `catalog_action.xml`. Đây là ứng viên rà dọn, **không xóa chỉ dựa vào cảnh báo**.
- 557 cảnh báo không phải 557 lỗi chức năng. Có nhiều chuỗi hardcode, cách ghép text, tương thích drawable, tài nguyên dư và khuyến nghị cập nhật dependency.
- Đánh giá PT cố định 5.0 là yêu cầu đã thống nhất, không tính là lỗi. Chỉ nên bổ sung đánh giá thật nếu sau này đổi yêu cầu.
- Việc có gói GYM còn hạn mới tạo QR, tối đa lượt/ngày, trừ buổi lúc đặt và hoàn nếu hủy đúng hạn đều là nghiệp vụ đang theo yêu cầu; không coi việc bỏ xác nhận đã tập của Admin là thiếu chức năng.

## 4. Những phần cần kiểm thử bổ sung, chưa được đánh dấu đạt

1. Đặt → hủy → đặt lại ca; hai máy tranh cùng ca; một Member đặt hai PT cùng giờ.
2. Mua GYM/PT/COMBO, thay đổi giá trong lúc xác nhận, mất mạng giữa giao dịch, retry không mua/trừ lượt hai lần.
3. Quét QR thật: mã hợp lệ, hết hạn, đã dùng, đủ 2 lượt, tài khoản bị khóa sau khi tạo mã, back khi camera đang xử lý.
4. Tài khoản mới/chưa có gói/hết hạn/hết lượt PT; lỗi phân quyền, dữ liệu cũ thiếu trường.
5. Kéo sắp xếp bài tập rồi mở lại; mất mạng khi lưu thứ tự; hai thiết bị sửa cùng kế hoạch. Đợt này không thay đổi thứ tự dữ liệu thật.
6. Gõ Telex bằng bàn phím máy tính ở chế độ E, kiểm tra composing text. Mở bàn phím thành công không chứng minh mọi bộ gõ đều đúng.
7. Android 24/25, màn nhỏ, font lớn, xoay màn hình, app bị hệ thống hủy rồi khôi phục.
8. Back phần Thông báo Member, lịch sử check-in Member và thư viện khi chọn ngày khác: chưa có đầy đủ lượt thử trực tiếp trong đợt này.

## 5. Trạng thái khóa giao diện

Tổng hợp theo lời duyệt/mở khóa gần nhất trong cuộc trò chuyện, **không phải cơ chế khóa kỹ thuật trong ứng dụng**. “Chưa chốt khóa” không có nghĩa tự do sửa trong đợt audit này. Khóa trang áp dụng cả phần con, trừ phần đã được mở riêng.

### Member và màn dùng chung

| Trang / phần | Trạng thái hiện tại |
|---|---|
| Frame 1 — Trang chủ Member | **Đã khóa** |
| Frame 2 — Gói tập Member | **Đã khóa**; lần gần nhất đã yêu cầu khóa lại |
| Frame 3 — Đặt buổi tập PT | **Đã khóa** sau chỉnh còn một khung ngoài |
| Frame 4 — Lịch tập | **Đã khóa**; phần bài tập từng mở riêng để thêm badge/kéo, sau đó đã được duyệt “ok rồi” |
| Frame 5 — Thư viện bài tập | **Đã khóa** |
| Frame 6 — QR vào phòng | **Đã khóa** |
| Frame 7 — Cá nhân Member | **Đã khóa** |
| Frame 23 — Chi tiết gói | **Đã khóa** |
| Frame 24 — Xác nhận mua gói | **Đã khóa** |
| Frame 27 — Thông báo/Bảng tin Member | **Phần nội dung đã khóa; tiêu đề từng mở riêng để thêm back**, chưa thấy lời khóa lại phần tiêu đề sau đó |
| Lịch PT của tôi | **Đã khóa** sau sắp xếp Còn hạn/Hết hạn và rút chữ Hủy lịch |
| Gói tập của tôi / lịch sử gói đã mua | Chưa thấy lời duyệt khóa riêng |
| Lịch sử check-in Member | Chưa thấy lời duyệt khóa riêng |
| Đăng nhập | Chưa thấy lời duyệt khóa riêng |
| Đăng ký | Chưa thấy lời duyệt khóa riêng |
| Sửa thông tin cá nhân | Chưa thấy lời duyệt riêng; là phần thuộc Cá nhân nên cần xác nhận phạm vi trước khi đổi |

### Admin

| Trang | Trạng thái hiện tại |
|---|---|
| Frame 8 — Tổng quan quản trị | **Đã khóa** sau chỉnh thao tác nhanh và cỡ chữ |
| Frame 9 — Hội viên | **Đã khóa** |
| Frame 10 — Quét QR Admin | **Đã khóa** |
| Frame 11 — Quản lý gói | **Đã khóa** |
| Frame 12 — Thêm/sửa gói | **Đã duyệt “ok”**, coi là khóa theo quy ước |
| Frame 13 — Quản lý PT | **Đã khóa** |
| Frame 14 — Thêm/sửa PT | **Đã khóa** |
| Frame 15 — Chi tiết hội viên | **Đã khóa** |
| Frame 16 — Gia hạn hội viên | **Đã duyệt “ok”**, coi là khóa theo quy ước |
| Frame 17 — Lịch PT Admin | **Đã khóa** |
| Frame 18 — Quản lý thông báo | Chưa thấy lời khóa sau lần chỉnh gần nhất |
| Frame 19 — Đăng thông báo | Chưa thấy lời khóa sau lần chỉnh gần nhất |
| Frame 20 — Check-in hôm nay | **Đã khóa** |
| Cá nhân Admin | Chưa thấy lời duyệt riêng; dùng chung thành phần với Cá nhân Member đã khóa |
| Kết quả quét QR / phần kết quả trong scanner | Chưa thấy lời duyệt riêng; thuộc luồng QR đã khóa |

### Hộp thoại và thành phần chung

| Hộp thoại / thành phần | Trạng thái |
|---|---|
| Xác nhận đăng xuất | **Đã khóa**; giữ kiểu cũ, chỉ bo góc |
| Hồ sơ huấn luyện viên | Đã cho mở khóa, chưa thấy lời khóa lại sau thiết kế mới |
| Chi tiết thông báo | Đã cho sửa riêng hộp thoại, chưa thấy chốt khóa riêng |
| Thêm/sửa kế hoạch tập | Đã cho sửa riêng hộp thoại; chưa thấy chốt khóa riêng sau lượt đồng bộ gần nhất |
| Thêm/sửa bài tập | Đã cho sửa riêng hộp thoại; việc duyệt hàng bài tập không tự đồng nghĩa duyệt lại mọi trạng thái form |
| Chi tiết buổi PT | Đã cho sửa riêng hộp thoại, chưa thấy chốt khóa riêng |
| Xác nhận hủy lịch PT | Đã cho sửa riêng hộp thoại; trang danh sách PT sau đó đã khóa, chưa có câu khóa riêng hộp thoại |
| Xác nhận xóa kế hoạch/bài tập, khóa hội viên, các hộp chọn ngày | Chưa thấy duyệt riêng; chịu giới hạn trang chứa nó |
| **Thanh nav và icon** | **Đã khóa toàn app**, không thay đổi |

## 6. Thứ tự xử lý đề xuất khi được yêu cầu sửa

1. Luồng hủy/đặt lại ca và ngăn Member trùng giờ với nhiều PT.
2. Nút mua gói hết lượt, ghi chú hồ sơ PT, rủi ro đổi lựa chọn trong lúc đang đặt nhiều ca.
3. Dọn 7 lỗi lint, chạy kiểm thử Rules/giao dịch và Android thấp nhất.
4. Sau khi được mở khóa đúng phạm vi: đồng bộ ngày giờ, form sửa hồ sơ, chữ theo vai trò, bỏ tiêu đề lặp.
5. Cuối cùng mới dọn tài nguyên dư và tinh chỉnh thẩm mỹ nhỏ.

Các báo cáo máy sinh: `app/build/reports/lint-results-debug.html`, `app/build/reports/tests/testDebugUnitTest/index.html`.
