package vn.hutech.foodexpress.driver.ui.onboarding

internal enum class OnboardingPermissionAction { LOCATION, NOTIFICATIONS, SETTINGS, COMPLETE, WAIT }

/** Android grants, not cached dashboard/session data, own this decision. */
internal fun onboardingPermissionAction(
    preciseLocation: Boolean,
    notifications: Boolean,
    notificationRequired: Boolean,
    locationAsked: Boolean,
    locationRationale: Boolean,
    notificationAsked: Boolean,
    notificationRationale: Boolean,
    busy: Boolean,
): OnboardingPermissionAction = when {
    busy -> OnboardingPermissionAction.WAIT
    !preciseLocation -> if (locationAsked && !locationRationale) OnboardingPermissionAction.SETTINGS
        else OnboardingPermissionAction.LOCATION
    notificationRequired && !notifications -> if (notificationAsked && !notificationRationale) OnboardingPermissionAction.SETTINGS
        else OnboardingPermissionAction.NOTIFICATIONS
    else -> OnboardingPermissionAction.COMPLETE
}
