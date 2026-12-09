package vn.hutech.foodexpress.customer.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountRulesTest {
    @Test
    fun passwordChangeValidation() {
        assertEquals(setOf("currentPassword", "newPassword", "confirmPassword"), validatePasswordChange("", "short", "x").keys)
        assertEquals("Mật khẩu mới phải khác mật khẩu hiện tại",
            validatePasswordChange("Demo@12345", "Demo@12345", "Demo@12345")["newPassword"])
        assertTrue(validatePasswordChange("Demo@12345", "Moi@123456", "Moi@123456").isEmpty())
    }

    @Test
    fun backendPasswordErrorsGoToTheRightField() {
        assertEquals("currentPassword", passwordErrorField("Mật khẩu hiện tại không đúng"))
        assertEquals("newPassword", passwordErrorField("Mật khẩu mới phải khác mật khẩu hiện tại"))
        assertNull(passwordErrorField("Có lỗi xảy ra"))
    }

    @Test
    fun ticketValidationAndStatusLabels() {
        assertEquals(setOf("subject"), validateTicket(" ", "").keys)
        assertTrue(validateTicket("Món bị nguội", "").isEmpty())
        assertEquals("Mới tạo", ticketStatus("OPEN").first)
        assertEquals("Đã giải quyết", ticketStatus("RESOLVED").first)
        assertEquals("ABC", ticketStatus("ABC").first)
    }

    @Test
    fun shortDateTimeFormatsServerTimestamps() {
        assertEquals("07:44 09/12/2026", shortDateTime("2026-12-09T07:44:59"))
        assertEquals("07:44 09/12/2026", shortDateTime("2026-12-09T07:44:59.123456"))
        assertEquals("", shortDateTime(null))
        assertEquals("", shortDateTime("2026"))
    }
}
