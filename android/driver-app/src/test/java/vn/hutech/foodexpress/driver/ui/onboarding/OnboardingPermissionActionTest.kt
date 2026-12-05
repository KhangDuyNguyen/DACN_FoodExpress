package vn.hutech.foodexpress.driver.ui.onboarding

import org.junit.Assert.assertEquals
import org.junit.Test

class OnboardingPermissionActionTest {
    private fun action(fine: Boolean = false, notifications: Boolean = false, api33: Boolean = true,
                       locationAsked: Boolean = false, locationRationale: Boolean = false,
                       notificationAsked: Boolean = false, notificationRationale: Boolean = false,
                       busy: Boolean = false) = onboardingPermissionAction(fine, notifications, api33,
        locationAsked, locationRationale, notificationAsked, notificationRationale, busy)
    @Test fun freshRequestsLocationFirst() = assertEquals(OnboardingPermissionAction.LOCATION, action())
    @Test fun approximateIsNotPrecise() = assertEquals(OnboardingPermissionAction.LOCATION, action(locationAsked = true, locationRationale = true))
    @Test fun blockedLocationOpensSettings() = assertEquals(OnboardingPermissionAction.SETTINGS, action(locationAsked = true))
    @Test fun preciseAlreadyGrantedRequestsOnlyNotifications() = assertEquals(OnboardingPermissionAction.NOTIFICATIONS, action(fine = true))
    @Test fun blockedNotificationOpensSettings() = assertEquals(OnboardingPermissionAction.SETTINGS, action(fine = true, notificationAsked = true))
    @Test fun deniedNotificationCanRetry() = assertEquals(OnboardingPermissionAction.NOTIFICATIONS, action(fine = true, notificationAsked = true, notificationRationale = true))
    @Test fun preAndroid13DoesNotRequestNotification() = assertEquals(OnboardingPermissionAction.COMPLETE, action(fine = true, api33 = false))
    @Test fun grantedDoesNotRequestAgain() = assertEquals(OnboardingPermissionAction.COMPLETE, action(fine = true, notifications = true, locationAsked = true, notificationAsked = true))
    @Test fun busySuppressesDuplicateDialog() = assertEquals(OnboardingPermissionAction.WAIT, action(busy = true))
    @Test fun busyPreventsDuplicateNavigation() = assertEquals(OnboardingPermissionAction.WAIT, action(fine = true, notifications = true, busy = true))
}
