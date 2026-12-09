# Commit plan — CHƯA stage/commit

Thời điểm 05/12/2026 13:18 (Asia/Ho_Chi_Minh). Đề xuất6 commit trên source hiện có; chưa có lệnh Git ghi nào ngoài fetch được cho phép. Dừng chờ An/ChatWeb review.

## Quy trình sau phê duyệt

1. Chốt allowlist dưới đây và cách xử lý local history/QA harness; giữ backup patch + untracked manifest ở ngoài vùng stage trước mọi tích hợp.
2. Chỉ stage từng đường dẫn chính xác/hunk đã duyệt, kiểm tra staged diff + staged secret scan trước mỗi commit. Không dùng git add . hoặc stage nguyên thư mục Android/docs chứa file HOLD.
3. Ưu tiên bảo toàn thành6 commit trên branch An trước; sau đó mới xin phép tạo môi trường tích hợp riêng với origin/main đã fetch. Không merge/rebase working tree dirty. Không push/PR nếu chưa được cho phép.
4. Sau hòa giải main, chạy build/test trực tiếp chịu ảnh hưởng (User/Admin/avatar/scoring, Web polling/refund/routing, Driver compilation/session); không kế thừa PASS cũ thành PASS bản tích hợp.

`application.yml` là đường dẫn duy nhất dùng hai commit theo hunk: C1 multipart/Tomcat/avatar, C5 app.tracking.route.enabled. Cần stage hunk từ source gốc đã review; không thay file production để chia commit. Nếu không muốn partial staging, gộp C1 và C5 thành một commit Backend/Web Routing có chủ đích sau phê duyệt, không stage file hai lần nguyên bản.

## C1 — `feat(driver): hoan thien ho so tai khoan avatar va xet duyet phuong tien`

Mục đích: Prompt 31: personal/password theo API Khang, Driver guard/vehicle reapproval/Admin CAS, avatar storage/ImageIO-WebP, performance batch và tích hợp Admin Web tối thiểu.

Dependency/rủi ro: Không phụ thuộc commit Tuần 8 trước; là nền cho C2/C3. File User/DTO trùng origin/main cần hòa giải khi tích hợp, không ghi đè upstream Admin methods.

Evidence: Prompt 31 functional accepted, Prompt 32 guard/concurrency và Prompt 32.1 evidence; đây là kết quả lịch sử, không chạy lại hôm nay.

Danh sách đường dẫn chính xác:

```text
backend/pom.xml
backend/src/main/java/vn/hutech/fooddelivery/admin/AdminDriverRepository.java
backend/src/main/java/vn/hutech/fooddelivery/admin/AdminDriverService.java
backend/src/main/java/vn/hutech/fooddelivery/common/GlobalExceptionHandler.java
backend/src/main/java/vn/hutech/fooddelivery/driver/DriverController.java
backend/src/main/java/vn/hutech/fooddelivery/driver/DriverProfileEditController.java
backend/src/main/java/vn/hutech/fooddelivery/driver/DriverProfileEditGuard.java
backend/src/main/java/vn/hutech/fooddelivery/driver/DriverRepository.java
backend/src/main/java/vn/hutech/fooddelivery/driver/DriverService.java
backend/src/main/java/vn/hutech/fooddelivery/driver/avatar/DriverAvatarController.java
backend/src/main/java/vn/hutech/fooddelivery/driver/avatar/DriverAvatarService.java
backend/src/main/java/vn/hutech/fooddelivery/driver/avatar/LocalAvatarStorage.java
backend/src/main/java/vn/hutech/fooddelivery/driver/dto/UpdateDriverProfileRequest.java
backend/src/main/java/vn/hutech/fooddelivery/driver/performance/DriverPerformanceController.java
backend/src/main/java/vn/hutech/fooddelivery/driver/performance/DriverPerformanceRepository.java
backend/src/main/java/vn/hutech/fooddelivery/driver/performance/DriverPerformanceService.java
backend/src/main/java/vn/hutech/fooddelivery/user/UserController.java
backend/src/main/java/vn/hutech/fooddelivery/user/UserRepository.java
backend/src/main/java/vn/hutech/fooddelivery/user/UserService.java
backend/src/main/java/vn/hutech/fooddelivery/user/dto/ChangePasswordRequest.java
backend/src/main/java/vn/hutech/fooddelivery/user/dto/UpdateProfileRequest.java
backend/src/main/resources/application.yml
backend/src/test/java/vn/hutech/fooddelivery/admin/AdminDriverServiceTest.java
backend/src/test/java/vn/hutech/fooddelivery/driver/DriverAccountWeek8IntegrationTest.java
backend/src/test/java/vn/hutech/fooddelivery/driver/DriverProfileIntegrationTest.java
backend/src/test/java/vn/hutech/fooddelivery/driver/DriverProfileWebMvcTest.java
backend/src/test/java/vn/hutech/fooddelivery/driver/DriverRepositoryTest.java
backend/src/test/java/vn/hutech/fooddelivery/driver/DriverServiceTest.java
backend/src/test/resources/week8-avatar.webp
web/src/api/adminApproval.ts
web/src/pages/admin/AdminDriverApprovalPage.tsx
```

## C2 — `feat(assignment): xep hang tai xe theo multi criteria scoring`

Mục đích: Prompt 32: scoring đã duyệt, lifetime delivered/performance từ C1; eligibility/lock/retry giữ nguyên.

Dependency/rủi ro: C1 bắt buộc (DriverPerformanceRepository). Constructor AssignmentService và các test được đổi cùng commit.

Evidence: Prompt 32 TEST_RESULTS.json: 316 invocation PASS; Prompt 32.1 hoàn thiện evidence 36/36, không coi là test trên main mới.

Danh sách đường dẫn chính xác:

```text
backend/src/main/java/vn/hutech/fooddelivery/assignment/AssignmentService.java
backend/src/main/java/vn/hutech/fooddelivery/assignment/DriverAssignmentScoring.java
backend/src/test/java/vn/hutech/fooddelivery/assignment/AssignmentOfferIntegrationTest.java
backend/src/test/java/vn/hutech/fooddelivery/assignment/AssignmentRecoveryIntegrationTest.java
backend/src/test/java/vn/hutech/fooddelivery/assignment/AssignmentServiceTest.java
backend/src/test/java/vn/hutech/fooddelivery/assignment/DriverAssignmentScoringTest.java
backend/src/test/java/vn/hutech/fooddelivery/assignment/DriverOfferApiIntegrationTest.java
```

## C3 — `feat(driver): hoan thien profile GPS nen thong bao va cap quyen tuan 8`

Mục đích: Toàn bộ Android Driver Tuần 8: Profile V2.1/Retry, avatar/session cleanup, GPS hai chế độ/FGS/offer notification, Onboarding asset và quyền hệ thống.

Dependency/rủi ro: C1 API; C2 để E2E có scoring. Giữ Android cùng một commit vì Navigation/Auth/Runtime/Permission liên kết nhiều tính năng; tách nhỏ theo file lúc này có thể tạo commit không compile. Không sửa source để chia commit.

Evidence: Prompt 31.1 31/31 accepted; Prompt 32.1 13/13 Android/R01–R10; Onboarding permission accepted; chuyến03–04/12 GPS/FGS/reconnect accepted; showcase97ảnh/18 routes. Giữ Customer/FCM/NOT RUN.

Danh sách đường dẫn chính xác:

```text
android/driver-app/src/main/AndroidManifest.xml
android/driver-app/src/main/java/vn/hutech/foodexpress/driver/data/auth/DriverAuthRepository.kt
android/driver-app/src/main/java/vn/hutech/foodexpress/driver/data/location/DriverDeliveryLocationEffect.kt
android/driver-app/src/main/java/vn/hutech/foodexpress/driver/data/location/DriverDeliveryLocationService.kt
android/driver-app/src/main/java/vn/hutech/foodexpress/driver/data/location/DriverForegroundLocationSource.kt
android/driver-app/src/main/java/vn/hutech/foodexpress/driver/data/location/DriverLocationApi.kt
android/driver-app/src/main/java/vn/hutech/foodexpress/driver/data/location/DriverLocationPolicy.kt
android/driver-app/src/main/java/vn/hutech/foodexpress/driver/data/location/DriverLocationRepository.kt
android/driver-app/src/main/java/vn/hutech/foodexpress/driver/data/location/DriverLocationRuntime.kt
android/driver-app/src/main/java/vn/hutech/foodexpress/driver/data/offer/DriverOfferRepository.kt
android/driver-app/src/main/java/vn/hutech/foodexpress/driver/data/profile/DriverAccountRepository.kt
android/driver-app/src/main/java/vn/hutech/foodexpress/driver/navigation/DriverAppNavigation.kt
android/driver-app/src/main/java/vn/hutech/foodexpress/driver/notification/DriverAlertLedger.kt
android/driver-app/src/main/java/vn/hutech/foodexpress/driver/notification/DriverNotifications.kt
android/driver-app/src/main/java/vn/hutech/foodexpress/driver/ui/auth/DriverAuthViewModel.kt
android/driver-app/src/main/java/vn/hutech/foodexpress/driver/ui/dashboard/DriverDashboardScreen.kt
android/driver-app/src/main/java/vn/hutech/foodexpress/driver/ui/dashboard/DriverDashboardViewModel.kt
android/driver-app/src/main/java/vn/hutech/foodexpress/driver/ui/offer/DriverOffersViewModel.kt
android/driver-app/src/main/java/vn/hutech/foodexpress/driver/ui/onboarding/DriverOnboardingScreen.kt
android/driver-app/src/main/java/vn/hutech/foodexpress/driver/ui/onboarding/DriverPermissionIntroScreen.kt
android/driver-app/src/main/java/vn/hutech/foodexpress/driver/ui/onboarding/OnboardingPermissionAction.kt
android/driver-app/src/main/java/vn/hutech/foodexpress/driver/ui/onboarding/OnboardingPermissions.kt
android/driver-app/src/main/java/vn/hutech/foodexpress/driver/ui/profile/DriverAvatarSheet.kt
android/driver-app/src/main/java/vn/hutech/foodexpress/driver/ui/profile/DriverProfileScreen.kt
android/driver-app/src/main/java/vn/hutech/foodexpress/driver/ui/profile/DriverProfileViewModel.kt
android/driver-app/src/main/java/vn/hutech/foodexpress/driver/ui/profile/ProfileRetryPolicy.kt
android/driver-app/src/main/res/drawable-nodpi/driver_onboarding_income_reference.png
android/driver-app/src/main/res/drawable/ic_profile_back.xml
android/driver-app/src/main/res/drawable/ic_profile_bag.xml
android/driver-app/src/main/res/drawable/ic_profile_camera.xml
android/driver-app/src/main/res/drawable/ic_profile_car.xml
android/driver-app/src/main/res/drawable/ic_profile_chart.xml
android/driver-app/src/main/res/drawable/ic_profile_check.xml
android/driver-app/src/main/res/drawable/ic_profile_edit.xml
android/driver-app/src/main/res/drawable/ic_profile_email.xml
android/driver-app/src/main/res/drawable/ic_profile_eye.xml
android/driver-app/src/main/res/drawable/ic_profile_info.xml
android/driver-app/src/main/res/drawable/ic_profile_lock.xml
android/driver-app/src/main/res/drawable/ic_profile_logout.xml
android/driver-app/src/main/res/drawable/ic_profile_motorbike.xml
android/driver-app/src/main/res/drawable/ic_profile_percent.xml
android/driver-app/src/main/res/drawable/ic_profile_person.xml
android/driver-app/src/main/res/drawable/ic_profile_phone.xml
android/driver-app/src/main/res/drawable/ic_profile_plate.xml
android/driver-app/src/main/res/drawable/ic_profile_send.xml
android/driver-app/src/main/res/drawable/ic_profile_star.xml
android/driver-app/src/main/res/xml/driver_avatar_paths.xml
android/driver-app/src/test/gps-host/DriverDashboardGpsChecks.kt
android/driver-app/src/test/gps-host/run_checks.py
android/driver-app/src/test/java/vn/hutech/foodexpress/driver/data/location/DriverGpsModesTest.kt
android/driver-app/src/test/java/vn/hutech/foodexpress/driver/data/location/DriverLocationPolicyChecks.kt
android/driver-app/src/test/java/vn/hutech/foodexpress/driver/notification/DriverAlertLedgerTest.kt
android/driver-app/src/test/java/vn/hutech/foodexpress/driver/ui/onboarding/OnboardingPermissionActionTest.kt
android/driver-app/src/test/java/vn/hutech/foodexpress/driver/ui/profile/ProfileRetryPolicyTest.kt
```

## C4 — `fix(tracking): dong bo trang thai don khi tab chay nen`

Mục đích: Chỉ refetchIntervalInBackground:true trong query chi tiết đơn, giữ scope/session/access guard.

Dependency/rủi ro: Dựa trên Web tracking Tuần7; phối hợp logic REFUNDING30 giây mới của Khang trên main, không khôi phục query cũ đè upstream.

Evidence: Fixture/build polling accepted và Web tự đổi trạng thái không reload trong chuyến QA/thật; không tái chạy hôm nay.

Danh sách đường dẫn chính xác:

```text
web/src/pages/customer/OrderTracking.tsx
```

## C5 — `feat(routing): bat routing va tang ngan sach len 10 luot moi don`

Mục đích: Bật Routing mặc định ở hai phía, giữ công tắc tắt khẩn cấp; cap 10/đơn đồng bộ Backend/Web, giữ 50/ngày và 15/tài khoản/ngày, cooldown 15 giây, ngưỡng 45 m/3 fix, trim và retry.

Dependency/rủi ro: C1 và C4. Chỉ đưa hunk app.tracking của application.yml vào C5; avatar/multipart thuộc C1. Không deploy giữa các commit hoặc reset counter.

Evidence: Routing 10: 48 Backend batch+1 mới = 49 unique PASS, 97 Web unique PASS; Web build và Backend executable output riêng PASS. Fixture/mock, 0 VIETMAP thật; chưa field test policy 10.

Danh sách đường dẫn chính xác:

```text
backend/src/main/java/vn/hutech/fooddelivery/tracking/TrackingRouteQuota.java
backend/src/test/java/vn/hutech/fooddelivery/tracking/TrackingRouteQuotaTest.java
web/.env.example
web/src/pages/customer/tracking/OrderTrackingPanel.tsx
web/src/pages/customer/tracking/trackingRoutePlanner.spec.ts
web/src/pages/customer/tracking/trackingRoutePlanner.ts
web/src/pages/customer/tracking/trackingRouteSession.spec.ts
backend/src/main/resources/application.yml
```

## C6 — `docs(week8): chot nghiem thu va ke hoach tich hop co gioi han`

Mục đích: Tài liệu công khai về business/API/profile/budget, nghiệm thu với giới hạn và bốn báo cáo Git review.

Dependency/rủi ro: Sau C1–C5. Journal/kế hoạch cá nhân nguyên bản chứa URL tunnel được giữ local; không đưa runtime evidence vào Git.

Evidence: Đối chiếu file classification, scan và inventory; không đại diện E2E mới.

Danh sách đường dẫn chính xác:

```text
docs/ai/An_Profile_Account_Business_Week8_2026-12-01.md
docs/ai/week8-git-review-2026-12-05/COMMIT_PLAN.md
docs/ai/week8-git-review-2026-12-05/FILE_CLASSIFICATION.md
docs/ai/week8-git-review-2026-12-05/GIT_PREFLIGHT_REPORT.md
docs/ai/week8-git-review-2026-12-05/INTEGRATION_RISK_REPORT.md
docs/api/driver-profile-week8.md
docs/api/tracking-routing-budget-week8.md
```

## File không nằm trong kế hoạch commit

Không delete/reset các file dưới đây; giữ local và chờ quyết định riêng:

### LOCAL_HISTORY

```text
AgentLeAn.md
docs/ai/An_KeHoach_Tuan8_2026-11-30_12-05.md
```

### HOLD_REFERENCE

```text
docs/ai/references/week8/01_Profile_V2.1_APPROVED.png
docs/ai/references/week8/02_Password_Flow.png
docs/ai/references/week8/03_Personal_Info_Flow.png
docs/ai/references/week8/04_Vehicle_Review_Flow.png
docs/ai/references/week8/05_Avatar_Flow.png
docs/ai/references/week8/README_UI.txt
```

### LOCAL_QA_HARNESS

```text
backend/src/test/java/vn/hutech/fooddelivery/assignment/Week8ScoringQaEnvironment.java
backend/src/test/java/vn/hutech/fooddelivery/driver/Week8PhysicalQaEnvironment.java
backend/src/test/java/vn/hutech/fooddelivery/driver/Week8UiEnvironment.java
```

### DEFERRED_LEGACY

```text
android/driver-app/src/test/current-order-host/REPORT.md
android/driver-app/src/test/polling-host/REPORT.md
docs/ai/An_KeHoach_Tuan7_2026-11-23_28.md
docs/api/driver-delivery-week5.md
docs/api/driver-read-week5c.md
```
