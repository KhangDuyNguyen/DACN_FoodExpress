package vn.hutech.foodexpress.driver.ui.profile

/** UI recovery metadata only; never grants edit permission. Errors override cached normal state. */
internal fun profileRetryRequired(loadError: Boolean, permissionRecoveryRequired: Boolean,
                                  verificationRequired: Boolean): Boolean =
    loadError || permissionRecoveryRequired || verificationRequired
