package vn.hutech.foodexpress.customer.checkout

import org.junit.Assert.*
import org.junit.Test
import vn.hutech.foodexpress.customer.checkout.ui.AddAddressState
import vn.hutech.foodexpress.customer.checkout.ui.applySuggestion

class AddressSuggestionTest {
    private val point = LookupPoint(10.0, 106.0)
    private val state = AddAddressState(lat = point.lat, lng = point.lng)
    @Test fun acceptsValidAddressOnly() {
        assertEquals("Test", state.applySuggestion(point, " Test ").addressLine)
        listOf(null, " ", "x".repeat(256)).forEach {
            assertEquals("", state.applySuggestion(point, it).addressLine)
            assertNotNull(state.applySuggestion(point, it).lookupStatus)
        }
    }
    @Test fun ignoresStaleOrEditedResponses() {
        for (current in listOf(state.copy(lat = 11.0), state.copy(saving = true),
            state.copy(addressLine = "Manual"), state.copy(saved = true))) {
            assertSame(current, current.applySuggestion(point, "Old"))
        }
    }
}
