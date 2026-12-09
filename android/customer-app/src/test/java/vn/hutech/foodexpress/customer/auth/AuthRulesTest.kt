package vn.hutech.foodexpress.customer.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthRulesTest {
    private fun user(role: String = "CUSTOMER", status: String = "ACTIVE") =
        CustomerUser(id = 7, fullName = "Khách", phone = "0911000001", role = role, status = status)

    @Test
    fun loginFormRequiresIdentifierAndPassword() {
        assertEquals(setOf("identifier", "password"), validateLogin(" ", "").keys)
        assertTrue(validateLogin("0911000001", "x").isEmpty())
    }

    @Test
    fun registerFormFollowsBackendRules() {
        val errors = validateRegister("", "911000001", "khong-phai-email", "short", "khac")
        assertEquals(setOf("fullName", "phone", "email", "password", "confirmPassword"), errors.keys)
        assertTrue(validateRegister("Khách Mới", "0911222333", "", "Demo@12345", "Demo@12345").isEmpty())
        assertTrue(validateRegister("Khách Mới", "0911222333", "a@b.vn", "Demo@12345", "Demo@12345").isEmpty())
    }

    @Test
    fun successfulCustomerLoginKeepsTokenAndUser() {
        val decision = decideLogin(200, CustomerAuthResponse("jwt-token", user()), null)
        assertEquals(AuthOutcome.Success, decision.outcome)
        assertEquals("jwt-token", decision.token)
        assertEquals(7L, decision.user?.id)
    }

    @Test
    fun otherRolesAreRejectedWithoutKeepingTheirToken() {
        for (role in listOf("MERCHANT", "DRIVER", "ADMIN")) {
            val decision = decideLogin(200, CustomerAuthResponse("jwt", user(role)), null)
            assertTrue(decision.outcome is AuthOutcome.Failed)
            assertNull(decision.token)
        }
    }

    @Test
    fun loginErrorsUseFriendlyMessages() {
        val wrong = decideLogin(401, null, """{"status":401,"message":"Bad credentials"}""").outcome as AuthOutcome.Failed
        assertEquals("Sai số điện thoại/email hoặc mật khẩu.", wrong.message)
        val locked = decideLogin(403, null, """{"status":403,"message":"Tài khoản đã bị khóa"}""").outcome as AuthOutcome.Failed
        assertEquals("Tài khoản đã bị khóa", locked.message)
        val server = decideLogin(502, null, "<html>Bad gateway</html>").outcome as AuthOutcome.Failed
        assertTrue(server.message.startsWith("Máy chủ tạm thời"))
    }

    @Test
    fun registerCreatesSessionAndMapsConflictToField() {
        val ok = decideRegister(201, CustomerAuthResponse("jwt", user()), null)
        assertEquals(AuthOutcome.Success, ok.outcome)
        assertEquals("jwt", ok.token)

        val conflict = decideRegister(409, null, """{"message":"Số điện thoại đã được đăng ký"}""").outcome as AuthOutcome.Failed
        assertEquals("Số điện thoại đã được đăng ký", conflict.fieldErrors["phone"])

        val invalid = decideRegister(400, null, """{"message":"x","fieldErrors":{"email":"Email không hợp lệ"}}""").outcome as AuthOutcome.Failed
        assertEquals("Email không hợp lệ", invalid.fieldErrors["email"])
    }

    @Test
    fun registerResponseForAnotherRoleIsNotAccepted() {
        val decision = decideRegister(201, CustomerAuthResponse("jwt", user(role = "DRIVER")), null)
        assertTrue(decision.outcome is AuthOutcome.Failed)
        assertNull(decision.token)
    }
}
