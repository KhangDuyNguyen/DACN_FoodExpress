package vn.hutech.foodexpress.customer.auth

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.Response

class CustomerSessionTest {
    private val first = CustomerUser(id = 1, role = "CUSTOMER", status = "ACTIVE")
    private val second = first.copy(id = 2)
    private val requested = CompletableDeferred<Unit>()
    private val reply = CompletableDeferred<Response<CustomerUser>>()
    private var saved: String? = "first-session"

    private val store = object : CustomerTokenStore {
        override fun readToken() = saved
        override fun saveToken(token: String) { saved = token }
        override fun clear() { saved = null }
    }
    private val api = object : CustomerAuthApi {
        override suspend fun me(authorization: String): Response<CustomerUser> {
            assertEquals("Bearer first-session", authorization)
            requested.complete(Unit)
            return reply.await()
        }

        override suspend fun login(request: CustomerLoginRequest) =
            Response.success(CustomerAuthResponse("second-session", second))

        override suspend fun register(request: CustomerRegisterRequest) = error("Unexpected registration")
        override suspend fun updateProfile(authorization: String, request: UpdateProfileRequest) =
            error("Unexpected profile update")
    }
    private val session = CustomerSession(api, store)

    private fun restoreWhile(response: Response<CustomerUser>, action: suspend () -> Unit) = runBlocking {
        withTimeout(5000) {
            val pending = launch { session.restore() }
            requested.await()
            action()
            reply.complete(response)
            pending.join()
        }
    }

    private suspend fun login() {
        assertEquals(AuthOutcome.Success, session.login("customer", "fixture"))
    }

    private fun checkSecondSession() {
        assertEquals(second, session.user.value)
        assertEquals("Bearer second-session", session.bearer())
        assertEquals("second-session", saved)
    }

    @Test fun lateUnauthorizedCannotClearNewLogin() {
        restoreWhile(Response.error(401, "".toResponseBody())) { login() }
        checkSecondSession()
    }

    @Test fun lateProfileCannotReplaceNewCustomer() {
        restoreWhile(Response.success(first)) { login() }
        checkSecondSession()
    }

    @Test fun lateProfileCannotUndoLogout() {
        restoreWhile(Response.success(first)) { session.signOut() }
        assertNull(session.user.value)
        assertNull(session.bearer())
        assertNull(saved)
    }

    @Test fun lateForbiddenCannotClearNewLogin() {
        restoreWhile(Response.error(403, "".toResponseBody())) { login() }
        checkSecondSession()
    }

    @Test fun oldProfileSaveAndWrongUserCannotOverwriteNewSession() = runBlocking {
        login()
        assertEquals(false, session.updateUser("Bearer first-session", first))
        assertEquals(false, session.updateUser("Bearer second-session", first))
        checkSecondSession()
        val edited = second.copy(fullName = "New name")
        assertEquals(true, session.updateUser("Bearer second-session", edited))
        assertEquals(edited, session.user.value)
    }

    @Test fun restoreCannotReopenSessionAfterSignOut() = runBlocking {
        session.signOut()
        session.restore()
        assertNull(session.bearer())
        assertNull(session.user.value)
    }

    @Test fun currentUnauthorizedStillClearsStoredSession() {
        restoreWhile(Response.error(401, "".toResponseBody())) {}
        assertNull(session.user.value)
        assertNull(session.bearer())
        assertNull(saved)
    }

    @Test fun validCurrentSessionStillRestores() {
        restoreWhile(Response.success(first)) {}
        assertEquals(first, session.user.value)
        assertEquals("Bearer first-session", session.bearer())
        assertEquals("first-session", saved)
    }
}
