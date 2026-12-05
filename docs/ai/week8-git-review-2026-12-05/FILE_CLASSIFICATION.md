# File classification

Inventory tại 05/12/2026 13:18:54 tracked modified,0 staged,65 untracked file trước báo cáo. Bốn báo cáo mới làm dự kiến69 untracked file (directory entries trong git status có thể ít hơn). Tổng123 đường dẫn cần phân loại; candidate107/HOLD16. Không có tracked deletion.

| Nhóm | Số file | Quyết định |
|---|---:|---|
| C1 | 31 | CANDIDATE sau review |
| C2 | 7 | CANDIDATE sau review |
| C3 | 54 | CANDIDATE sau review |
| C4 | 1 | CANDIDATE sau review |
| C5 | 7 | CANDIDATE sau review |
| C6 | 7 | CANDIDATE sau review |
| LOCAL_HISTORY | 2 | HOLD local / không stage |
| LOCAL_QA_HARNESS | 3 | HOLD local / không stage |
| DEFERRED_LEGACY | 5 | HOLD local / không stage |
| HOLD_REFERENCE | 6 | HOLD local / không stage |

## Phân loại từng file

M = tracked modified; U = untracked; NEW REPORT = tài liệu mới nhiệm vụ này. Không có staged. C5 còn dùng hunk routing của application.yml (file hiện liệt kê ở C1).

| File | Trạng thái | Nhóm / nguồn |
|---|---|---|
| `AgentLeAn.md` | U | LOCAL_HISTORY |
| `android/driver-app/src/main/AndroidManifest.xml` | M | C3 |
| `android/driver-app/src/main/java/vn/hutech/foodexpress/driver/data/auth/DriverAuthRepository.kt` | M | C3 |
| `android/driver-app/src/main/java/vn/hutech/foodexpress/driver/data/location/DriverDeliveryLocationEffect.kt` | M | C3 |
| `android/driver-app/src/main/java/vn/hutech/foodexpress/driver/data/location/DriverDeliveryLocationService.kt` | M | C3 |
| `android/driver-app/src/main/java/vn/hutech/foodexpress/driver/data/location/DriverForegroundLocationSource.kt` | M | C3 |
| `android/driver-app/src/main/java/vn/hutech/foodexpress/driver/data/location/DriverLocationApi.kt` | M | C3 |
| `android/driver-app/src/main/java/vn/hutech/foodexpress/driver/data/location/DriverLocationPolicy.kt` | U | C3 |
| `android/driver-app/src/main/java/vn/hutech/foodexpress/driver/data/location/DriverLocationRepository.kt` | M | C3 |
| `android/driver-app/src/main/java/vn/hutech/foodexpress/driver/data/location/DriverLocationRuntime.kt` | U | C3 |
| `android/driver-app/src/main/java/vn/hutech/foodexpress/driver/data/offer/DriverOfferRepository.kt` | M | C3 |
| `android/driver-app/src/main/java/vn/hutech/foodexpress/driver/data/profile/DriverAccountRepository.kt` | U | C3 |
| `android/driver-app/src/main/java/vn/hutech/foodexpress/driver/navigation/DriverAppNavigation.kt` | M | C3 |
| `android/driver-app/src/main/java/vn/hutech/foodexpress/driver/notification/DriverAlertLedger.kt` | U | C3 |
| `android/driver-app/src/main/java/vn/hutech/foodexpress/driver/notification/DriverNotifications.kt` | M | C3 |
| `android/driver-app/src/main/java/vn/hutech/foodexpress/driver/ui/auth/DriverAuthViewModel.kt` | M | C3 |
| `android/driver-app/src/main/java/vn/hutech/foodexpress/driver/ui/dashboard/DriverDashboardScreen.kt` | M | C3 |
| `android/driver-app/src/main/java/vn/hutech/foodexpress/driver/ui/dashboard/DriverDashboardViewModel.kt` | M | C3 |
| `android/driver-app/src/main/java/vn/hutech/foodexpress/driver/ui/offer/DriverOffersViewModel.kt` | M | C3 |
| `android/driver-app/src/main/java/vn/hutech/foodexpress/driver/ui/onboarding/DriverOnboardingScreen.kt` | M | C3 |
| `android/driver-app/src/main/java/vn/hutech/foodexpress/driver/ui/onboarding/DriverPermissionIntroScreen.kt` | M | C3 |
| `android/driver-app/src/main/java/vn/hutech/foodexpress/driver/ui/onboarding/OnboardingPermissionAction.kt` | U | C3 |
| `android/driver-app/src/main/java/vn/hutech/foodexpress/driver/ui/onboarding/OnboardingPermissions.kt` | U | C3 |
| `android/driver-app/src/main/java/vn/hutech/foodexpress/driver/ui/profile/DriverAvatarSheet.kt` | U | C3 |
| `android/driver-app/src/main/java/vn/hutech/foodexpress/driver/ui/profile/DriverProfileScreen.kt` | M | C3 |
| `android/driver-app/src/main/java/vn/hutech/foodexpress/driver/ui/profile/DriverProfileViewModel.kt` | M | C3 |
| `android/driver-app/src/main/java/vn/hutech/foodexpress/driver/ui/profile/ProfileRetryPolicy.kt` | U | C3 |
| `android/driver-app/src/main/res/drawable-nodpi/driver_onboarding_income_reference.png` | M | C3 |
| `android/driver-app/src/main/res/drawable/ic_profile_back.xml` | U | C3 |
| `android/driver-app/src/main/res/drawable/ic_profile_bag.xml` | U | C3 |
| `android/driver-app/src/main/res/drawable/ic_profile_camera.xml` | U | C3 |
| `android/driver-app/src/main/res/drawable/ic_profile_car.xml` | U | C3 |
| `android/driver-app/src/main/res/drawable/ic_profile_chart.xml` | U | C3 |
| `android/driver-app/src/main/res/drawable/ic_profile_check.xml` | U | C3 |
| `android/driver-app/src/main/res/drawable/ic_profile_edit.xml` | U | C3 |
| `android/driver-app/src/main/res/drawable/ic_profile_email.xml` | U | C3 |
| `android/driver-app/src/main/res/drawable/ic_profile_eye.xml` | U | C3 |
| `android/driver-app/src/main/res/drawable/ic_profile_info.xml` | U | C3 |
| `android/driver-app/src/main/res/drawable/ic_profile_lock.xml` | U | C3 |
| `android/driver-app/src/main/res/drawable/ic_profile_logout.xml` | U | C3 |
| `android/driver-app/src/main/res/drawable/ic_profile_motorbike.xml` | U | C3 |
| `android/driver-app/src/main/res/drawable/ic_profile_percent.xml` | U | C3 |
| `android/driver-app/src/main/res/drawable/ic_profile_person.xml` | U | C3 |
| `android/driver-app/src/main/res/drawable/ic_profile_phone.xml` | U | C3 |
| `android/driver-app/src/main/res/drawable/ic_profile_plate.xml` | U | C3 |
| `android/driver-app/src/main/res/drawable/ic_profile_send.xml` | U | C3 |
| `android/driver-app/src/main/res/drawable/ic_profile_star.xml` | U | C3 |
| `android/driver-app/src/main/res/xml/driver_avatar_paths.xml` | U | C3 |
| `android/driver-app/src/test/current-order-host/REPORT.md` | U | DEFERRED_LEGACY |
| `android/driver-app/src/test/gps-host/DriverDashboardGpsChecks.kt` | M | C3 |
| `android/driver-app/src/test/gps-host/run_checks.py` | M | C3 |
| `android/driver-app/src/test/java/vn/hutech/foodexpress/driver/data/location/DriverGpsModesTest.kt` | U | C3 |
| `android/driver-app/src/test/java/vn/hutech/foodexpress/driver/data/location/DriverLocationPolicyChecks.kt` | M | C3 |
| `android/driver-app/src/test/java/vn/hutech/foodexpress/driver/notification/DriverAlertLedgerTest.kt` | U | C3 |
| `android/driver-app/src/test/java/vn/hutech/foodexpress/driver/ui/onboarding/OnboardingPermissionActionTest.kt` | U | C3 |
| `android/driver-app/src/test/java/vn/hutech/foodexpress/driver/ui/profile/ProfileRetryPolicyTest.kt` | U | C3 |
| `android/driver-app/src/test/polling-host/REPORT.md` | U | DEFERRED_LEGACY |
| `backend/pom.xml` | M | C1 |
| `backend/src/main/java/vn/hutech/fooddelivery/admin/AdminDriverRepository.java` | M | C1 |
| `backend/src/main/java/vn/hutech/fooddelivery/admin/AdminDriverService.java` | M | C1 |
| `backend/src/main/java/vn/hutech/fooddelivery/assignment/AssignmentService.java` | M | C2 |
| `backend/src/main/java/vn/hutech/fooddelivery/assignment/DriverAssignmentScoring.java` | U | C2 |
| `backend/src/main/java/vn/hutech/fooddelivery/common/GlobalExceptionHandler.java` | M | C1 |
| `backend/src/main/java/vn/hutech/fooddelivery/driver/DriverController.java` | M | C1 |
| `backend/src/main/java/vn/hutech/fooddelivery/driver/DriverProfileEditController.java` | U | C1 |
| `backend/src/main/java/vn/hutech/fooddelivery/driver/DriverProfileEditGuard.java` | U | C1 |
| `backend/src/main/java/vn/hutech/fooddelivery/driver/DriverRepository.java` | M | C1 |
| `backend/src/main/java/vn/hutech/fooddelivery/driver/DriverService.java` | M | C1 |
| `backend/src/main/java/vn/hutech/fooddelivery/driver/avatar/DriverAvatarController.java` | U | C1 |
| `backend/src/main/java/vn/hutech/fooddelivery/driver/avatar/DriverAvatarService.java` | U | C1 |
| `backend/src/main/java/vn/hutech/fooddelivery/driver/avatar/LocalAvatarStorage.java` | U | C1 |
| `backend/src/main/java/vn/hutech/fooddelivery/driver/dto/UpdateDriverProfileRequest.java` | M | C1 |
| `backend/src/main/java/vn/hutech/fooddelivery/driver/performance/DriverPerformanceController.java` | U | C1 |
| `backend/src/main/java/vn/hutech/fooddelivery/driver/performance/DriverPerformanceRepository.java` | U | C1 |
| `backend/src/main/java/vn/hutech/fooddelivery/driver/performance/DriverPerformanceService.java` | U | C1 |
| `backend/src/main/java/vn/hutech/fooddelivery/tracking/TrackingRouteQuota.java` | M | C5 |
| `backend/src/main/java/vn/hutech/fooddelivery/user/UserController.java` | M | C1 |
| `backend/src/main/java/vn/hutech/fooddelivery/user/UserRepository.java` | M | C1 |
| `backend/src/main/java/vn/hutech/fooddelivery/user/UserService.java` | M | C1 |
| `backend/src/main/java/vn/hutech/fooddelivery/user/dto/ChangePasswordRequest.java` | U | C1 |
| `backend/src/main/java/vn/hutech/fooddelivery/user/dto/UpdateProfileRequest.java` | U | C1 |
| `backend/src/main/resources/application.yml` | M | C1 |
| `backend/src/test/java/vn/hutech/fooddelivery/admin/AdminDriverServiceTest.java` | M | C1 |
| `backend/src/test/java/vn/hutech/fooddelivery/assignment/AssignmentOfferIntegrationTest.java` | M | C2 |
| `backend/src/test/java/vn/hutech/fooddelivery/assignment/AssignmentRecoveryIntegrationTest.java` | M | C2 |
| `backend/src/test/java/vn/hutech/fooddelivery/assignment/AssignmentServiceTest.java` | M | C2 |
| `backend/src/test/java/vn/hutech/fooddelivery/assignment/DriverAssignmentScoringTest.java` | U | C2 |
| `backend/src/test/java/vn/hutech/fooddelivery/assignment/DriverOfferApiIntegrationTest.java` | M | C2 |
| `backend/src/test/java/vn/hutech/fooddelivery/assignment/Week8ScoringQaEnvironment.java` | U | LOCAL_QA_HARNESS |
| `backend/src/test/java/vn/hutech/fooddelivery/driver/DriverAccountWeek8IntegrationTest.java` | U | C1 |
| `backend/src/test/java/vn/hutech/fooddelivery/driver/DriverProfileIntegrationTest.java` | M | C1 |
| `backend/src/test/java/vn/hutech/fooddelivery/driver/DriverProfileWebMvcTest.java` | M | C1 |
| `backend/src/test/java/vn/hutech/fooddelivery/driver/DriverRepositoryTest.java` | M | C1 |
| `backend/src/test/java/vn/hutech/fooddelivery/driver/DriverServiceTest.java` | M | C1 |
| `backend/src/test/java/vn/hutech/fooddelivery/driver/Week8PhysicalQaEnvironment.java` | U | LOCAL_QA_HARNESS |
| `backend/src/test/java/vn/hutech/fooddelivery/driver/Week8UiEnvironment.java` | U | LOCAL_QA_HARNESS |
| `backend/src/test/java/vn/hutech/fooddelivery/tracking/TrackingRouteQuotaTest.java` | M | C5 |
| `backend/src/test/resources/week8-avatar.webp` | U | C1 |
| `docs/ai/An_KeHoach_Tuan7_2026-11-23_28.md` | U | DEFERRED_LEGACY |
| `docs/ai/An_KeHoach_Tuan8_2026-11-30_12-05.md` | U | LOCAL_HISTORY |
| `docs/ai/An_Profile_Account_Business_Week8_2026-12-01.md` | U | C6 |
| `docs/ai/references/week8/01_Profile_V2.1_APPROVED.png` | U | HOLD_REFERENCE |
| `docs/ai/references/week8/02_Password_Flow.png` | U | HOLD_REFERENCE |
| `docs/ai/references/week8/03_Personal_Info_Flow.png` | U | HOLD_REFERENCE |
| `docs/ai/references/week8/04_Vehicle_Review_Flow.png` | U | HOLD_REFERENCE |
| `docs/ai/references/week8/05_Avatar_Flow.png` | U | HOLD_REFERENCE |
| `docs/ai/references/week8/README_UI.txt` | U | HOLD_REFERENCE |
| `docs/ai/week8-git-review-2026-12-05/COMMIT_PLAN.md` | NEW REPORT | C6 |
| `docs/ai/week8-git-review-2026-12-05/FILE_CLASSIFICATION.md` | NEW REPORT | C6 |
| `docs/ai/week8-git-review-2026-12-05/GIT_PREFLIGHT_REPORT.md` | NEW REPORT | C6 |
| `docs/ai/week8-git-review-2026-12-05/INTEGRATION_RISK_REPORT.md` | NEW REPORT | C6 |
| `docs/api/driver-delivery-week5.md` | U | DEFERRED_LEGACY |
| `docs/api/driver-profile-week8.md` | U | C6 |
| `docs/api/driver-read-week5c.md` | U | DEFERRED_LEGACY |
| `docs/api/tracking-routing-budget-week8.md` | U | C6 |
| `web/.env.example` | M | C5 |
| `web/src/api/adminApproval.ts` | M | C1 |
| `web/src/pages/admin/AdminDriverApprovalPage.tsx` | M | C1 |
| `web/src/pages/customer/OrderTracking.tsx` | M | C4 |
| `web/src/pages/customer/tracking/OrderTrackingPanel.tsx` | M | C5 |
| `web/src/pages/customer/tracking/trackingRoutePlanner.spec.ts` | M | C5 |
| `web/src/pages/customer/tracking/trackingRoutePlanner.ts` | M | C5 |
| `web/src/pages/customer/tracking/trackingRouteSession.spec.ts` | M | C5 |

## Phân loại chức năng và liên module
- Backend Driver/Profile: guard, reapproval, avatar và performance — Prompt 31. Admin Backend/Web CAS/hiển thị thông tin xe đã được An cho phép. User controller/service/repository/DTO tích hợp tối thiểu từ Khang, không merge toàn branch.
- Assignment: Prompt 32 chỉ ranking/scoring + các test; Backend GPS/eligibility60 giây, retry/offer timeout/lock policy không có file thay đổi ngoài AssignmentService ranking.
- Android Driver: Profile31/31.1/Retry32.1; GPS/FGS/offer/session33; income illustration31; Onboarding permission bổ sung sau review. Manifest FileProvider phục vụ avatar, vector/XML phục vụ Profile. Không có delta Customer Android/shared core.
- Web Customer: polling nền đã duyệt, Routing default và10/order; Admin chỉ reapproval tối thiểu. Không có thay đổi Web Merchant/AI bởi An.
- Dependency mới: backend/pom.xml ImageIO WebP3.15.0 (nhỏ, avatar); không đổi lockfile/Gradle/library chính của Android/Web. Config mẫu web/.env.example chỉ boolean/placeholder, không phải .env local.
- Migration: không có migration local thêm/sửa. Trên main mới có1 migration forecast của Điệp; xem risk report, không apply.
- LOCAL_HISTORY: AgentLeAn và kế hoạch Tuần 8 giữ lịch sử URL tunnel/path local; không đủ điều kiện commit nguyên trạng. Chỉ append nghiệm thu mới, không xóa quá khứ.
- LOCAL_QA_HARNESS:3 Java Environment là server vận hành Testcontainers, sinh credentials ngoài repo, port/thời lượng QA; không phải regression bắt buộc. Không có credential thật hardcode được phát hiện, nhưng đề xuất không commit công cụ vận hành hiện tại.
- DEFERRED_LEGACY:2 báo cáo Android từ06/11, kế hoạch Tuần7 và2 API tài liệu Tuần5 đã tồn tại trước Tuần 8. Nguồn lịch sử được nhận diện, chưa được chấp thuận gộp vào Tuần 8; không xóa.
- HOLD_REFERENCE:6 tài nguyên mockup/README, khoảng9MB, không runtime evidence nhưng không cần cho build. Chỉ đưa vào Git khi An quyết định chia sẻ reference với nhóm; không tự coi là ảnh runtime để xóa.

## Artifact/local không đưa vào Git
- Toàn bộ android/build/** (APK QA/showcase, QA snapshot, clone/harness scripts, screenshot/contact sheet, ZIP, log, report evidence, source/protected-hash snapshots); backend/target/**; web/dist/**; .gradle/node_modules.
- .env thật, web/.env.local, local.properties, credential/config dưới hồ sơ người dùng. Ignore được kiểm tra bằng git check-ignore; không in nội dung bí mật.
- Không có migration/dump SQL mới, tunnel endpoint hoặc binary APK trong candidate. Asset onboardingPNG và testWebP là tài nguyên sản phẩm/fixture có chủ đích, không runtime screenshot.
- Không xác định được file production lạ ngoài phạm vi đã duyệt. Đó là kết luận đối chiếu diff/phân công, không khẳng định full regression mới.
