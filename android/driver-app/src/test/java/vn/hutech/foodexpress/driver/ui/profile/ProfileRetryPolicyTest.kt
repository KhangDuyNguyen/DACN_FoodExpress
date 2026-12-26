package vn.hutech.foodexpress.driver.ui.profile
import org.junit.Test
import org.junit.Assert.*
class ProfileRetryPolicyTest {
 @Test fun verifiedStatesDoNotNeedRetry(){assertFalse(profileRetryRequired(false,false,false))}
 @Test fun networkFailureOverridesVerifiedCachedOnline(){assertTrue(profileRetryRequired(true,false,false))}
 @Test fun permissionFailureOverridesVerifiedCachedOnline(){assertTrue(profileRetryRequired(false,true,false))}
 @Test fun uncertainOrderOrAcceptRetainsRecovery(){assertTrue(profileRetryRequired(false,false,true))}
}
