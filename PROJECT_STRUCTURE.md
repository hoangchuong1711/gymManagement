# PROJECT_STRUCTURE — gymManagement

## Tổng quan và cách chạy

Dự án Android quản lý phòng gym, hiện mới có nền tảng dữ liệu/nghiệp vụ. Đây là ứng dụng **Java 11 + Android Views/XML**, một module `:app`, package `com.example.gymmanagement`. Định hướng MVVM + Repository nhưng chưa có ViewModel, màn hình chức năng, implementation repository, Firebase SDK hay backend. `MainActivity` hiện hiển thị layout trống.

| Cấu hình | Giá trị |
|---|---|
| Android Gradle Plugin / Gradle Wrapper | 9.5.1 / 9.6.0 |
| JDK Gradle daemon / Java source | 25 (Foojay resolver 1.0.0) / Java 11 |
| SDK | compile 37, target 37, min 24 |
| App | versionCode 1, versionName 1.0 |
| UI | Material 3 DayNight NoActionBar, View/XML |

Mở thư mục gốc bằng Android Studio, cài Android SDK 37, sync Gradle và Run `:app` trên thiết bị/emulator API 24+. Kiểm tra bằng PowerShell:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
.\gradlew.bat :app:connectedDebugAndroidTest
```

Lệnh test thiết bị cần emulator/thiết bị kết nối. macOS/Linux dùng `./gradlew`. Đây là lệnh cấu hình trong dự án, chưa xác nhận kết quả build khi lập tài liệu.

## Cây thư mục

Rút gọn duy nhất các thư mục trung gian `java/com/example/gymmanagement`. Bỏ qua `.git`, `.gradle`, `build`, file lock và nhị phân (`gradle-wrapper.jar`, launcher icon `.webp`). Không thấy `node_modules`, `dist`, `__pycache__`, `.venv`.

```text
gymManagement/
├── .gitignore
├── .idea/
│   ├── .gitignore
│   ├── .name
│   ├── AndroidProjectSystem.xml
│   ├── appInsightsSettings.xml
│   ├── compiler.xml
│   ├── deploymentTargetSelector.xml
│   ├── deviceManager.xml
│   ├── gradle.xml
│   ├── misc.xml
│   ├── runConfigurations.xml
│   └── vcs.xml
├── README.md
├── PROJECT_STRUCTURE.md
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradlew
├── gradlew.bat
├── docs/
│   └── BACKEND_CONTRACT.md
├── gradle/
│   ├── gradle-daemon-jvm.properties
│   ├── libs.versions.toml
│   └── wrapper/gradle-wrapper.properties
└── app/
    ├── .gitignore
    ├── build.gradle.kts
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── java/com/example/gymmanagement/
        │   │   ├── MainActivity.java
        │   │   ├── core/
        │   │   │   ├── GymDates.java
        │   │   │   └── Result.java
        │   │   └── data/
        │   │       ├── logic/GymRules.java
        │   │       ├── model/
        │   │       │   ├── Announcement.java
        │   │       │   ├── CheckIn.java
        │   │       │   ├── GymPackage.java
        │   │       │   ├── Membership.java
        │   │       │   ├── PtBooking.java
        │   │       │   ├── PtEntitlement.java
        │   │       │   ├── Purchase.java
        │   │       │   ├── Role.java
        │   │       │   ├── Trainer.java
        │   │       │   ├── UserProfile.java
        │   │       │   └── WorkoutPlan.java
        │   │       ├── remote/GymFunctions.java
        │   │       └── repository/
        │   │           ├── AuthRepository.java
        │   │           └── GymRepository.java
        │   ├── keepRules/rules.keep
        │   └── res/
        │       ├── drawable/
        │       │   ├── ic_launcher_background.xml
        │       │   └── ic_launcher_foreground.xml
        │       ├── layout/activity_main.xml
        │       ├── mipmap-anydpi-v26/
        │       │   ├── ic_launcher.xml
        │       │   └── ic_launcher_round.xml
        │       ├── mipmap-{hdpi,mdpi,xhdpi,xxhdpi,xxxhdpi}/  # icon .webp bỏ qua
        │       ├── values/
        │       │   ├── colors.xml
        │       │   ├── strings.xml
        │       │   └── themes.xml
        │       ├── values-night/themes.xml
        │       └── xml/
        │           ├── backup_rules.xml
        │           └── data_extraction_rules.xml
        ├── test/java/com/example/gymmanagement/
        │   ├── ExampleUnitTest.java
        │   ├── core/GymDatesTest.java
        │   └── data/logic/GymRulesTest.java
        └── androidTest/java/com/example/gymmanagement/
            └── ExampleInstrumentedTest.java
```

## Vai trò file và thư mục

| Đường dẫn | Mô tả |
|---|---|
| `README.md` | Trạng thái triển khai, quy ước nghiệp vụ, lệnh build/test. |
| `docs/BACKEND_CONTRACT.md` | Đặc tả backend dự kiến: auth, idempotency, transaction, phân quyền và ca test; chưa triển khai. |
| `settings.gradle.kts`, `build.gradle.kts` | Khai báo `:app`, repository Gradle, plugin Android và Foojay. |
| `gradle/libs.versions.toml`, `app/build.gradle.kts` | Version catalog, SDK/build type/Java và dependencies. |
| `gradle.properties`, `gradle/gradle-daemon-jvm.properties`, `gradle/wrapper/`, `gradlew*` | Tùy chọn Gradle, toolchain và launcher wrapper. |
| `.gitignore`, `app/.gitignore`, `.idea/` | Loại trừ output/file cục bộ; metadata IDE, không phải mã runtime. |
| `AndroidManifest.xml`, `MainActivity.java`, `res/layout/activity_main.xml` | Entry point launcher; bật edge-to-edge, xử lý system bar insets, nạp `FrameLayout` trống. |
| `core/GymDates.java`, `core/Result.java` | Ngày/tuần theo múi giờ gym; kết quả/callback bất đồng bộ. |
| `data/logic/GymRules.java` | Quy tắc client: giờ PT, trùng lịch, ngày còn lại, gia hạn. Server phải kiểm tra lại. |
| `data/model/` | POJO domain bất biến cho user/role, gói, mua hàng, membership, PT, lịch, check-in, thông báo; chưa phải DTO Firestore. |
| `data/repository/AuthRepository.java` | Interface đăng nhập/đăng ký/đăng xuất, quan sát user qua LiveData. |
| `data/repository/GymRepository.java` | Interface quan sát catalog, lịch, thông báo, kế hoạch, membership; thêm/xóa kế hoạch. |
| `data/remote/GymFunctions.java` | Interface callable cho mua gói, đặt PT, cấp QR, check-in, hoàn thành PT. |
| `res/drawable/`, `res/mipmap-*/`, `res/values*/` | Artwork/icon, tên app, màu và theme. |
| `res/xml/`, `keepRules/rules.keep` | Mẫu backup/data extraction và R8 keep rules, chưa tùy chỉnh. |
| `src/test/`, `src/androidTest/` | JUnit nghiệp vụ/ngày và hai test scaffold; test thiết bị dùng AndroidJUnit4. |

## Entry point và luồng dữ liệu

`AndroidManifest.xml` khai báo `MainActivity` với `MAIN/LAUNCHER`. `onCreate()` nạp `activity_main.xml`; hiện **chưa có luồng tương tác hay dữ liệu runtime**.

Luồng dự kiến: Activity/Fragment → ViewModel → `AuthRepository`/`GymRepository` → implementation/DTO/mapper/Firebase. Các lớp sau ViewModel hiện chưa tồn tại. Repository định trả trạng thái qua `LiveData`, thao tác qua `Result.Callback<T>`. Ghi dữ liệu nhạy cảm dự kiến đi qua `GymFunctions` → Cloud Functions/server, nhưng hiện chỉ có interface. `GymRules` và `GymDates` phục vụ tính toán/hiển thị trên client, không phải nguồn quyết định giao dịch.

Các thao tác backend được định nghĩa: `purchasePackage(packageId, trainerId, requestId)`, `bookPt(entitlementId, startsAtMillis, requestId)`, `issueQr()`, `checkIn(opaqueToken, requestId)`, `completePtBooking(bookingId, requestId)`. `requestId` phải được giữ khi retry; callback dự kiến gọi trên main thread.

## Dependencies chính

| Nhóm | Artifact (phiên bản) |
|---|---|
| Runtime | `androidx.lifecycle:lifecycle-livedata:2.10.0`; `androidx.activity:activity-ktx:1.13.0`; `androidx.appcompat:appcompat:1.8.0`; `androidx.constraintlayout:constraintlayout:2.2.2`; `com.google.android.material:material:1.14.0` |
| Unit test | `junit:junit:4.13.2` |
| Instrumented test | `androidx.test.ext:junit:1.3.0`; `androidx.test.espresso:espresso-core:3.7.0` |

Không có `package.json`/`requirements.txt`; chưa có Firebase SDK, database, DI, Retrofit hay Compose.

## Cấu hình và quy ước

- Chưa khai báo biến môi trường bắt buộc hoặc secret. `local.properties` được ignore, chỉ dành cho SDK cục bộ khi cần; không thấy `google-services.json`.
- Múi giờ nghiệp vụ `Asia/Ho_Chi_Minh`; timestamp là epoch milliseconds; `WorkoutPlan.dateKey` theo `yyyy-MM-dd`; tuần bắt đầu thứ Hai.
- Tiền là số nguyên VND (`long priceVnd`). `GymPackage.Type` gồm GYM/PT/COMBO; `Role` gồm MEMBER/ADMIN; `PtBooking.Status` gồm BOOKED/COMPLETED/CANCELLED.
- Java class dùng PascalCase, method/field camelCase, constant UPPER_SNAKE_CASE. Model `final`, field `public final`, constructor; repository tách thành interface.
- PT dài 90 phút, bắt đầu 06:00–21:30. Khoảng thời gian `[start, end)` cho phép hai lịch nối tiếp. `remainingDays` làm tròn lên cho hiển thị; gia hạn từ `max(currentExpiry, now)`.
- Server quyết định role, giá, thời hạn, số buổi, thời gian và giao dịch. Đăng ký luôn tạo MEMBER; Trainer là nhân viên, không có tài khoản đăng nhập.

## Dang dở và điểm dễ nhầm

- MVVM chỉ là định hướng; UI hiện trống. Không có implementation cho ba interface, Firebase Auth/Firestore/Cloud Functions, DTO/mapper hay database.
- Model domain không thể dùng trực tiếp làm Firestore `toObject()`; khi tích hợp cần DTO/mapper cho timestamp, enum và trường thiếu.
- `docs/BACKEND_CONTRACT.md` là **thiết kế**, không phải endpoint đang chạy. Thời hạn hủy/no-show, tuổi thọ QR, giới hạn check-in/ngày và endpoint Admin còn cần chốt/triển khai.
- `data_extraction_rules.xml` còn TODO include/exclude; backup rules, keep rules, theme/color và `Example*` tests là scaffold.
- `GymRules.extendedExpiry` cộng ngày bằng mili giây cố định; nếu nghiệp vụ đòi cộng ngày lịch qua DST thì cần xem lại. Múi giờ nghiệp vụ hiện tại là Asia/Ho_Chi_Minh.
