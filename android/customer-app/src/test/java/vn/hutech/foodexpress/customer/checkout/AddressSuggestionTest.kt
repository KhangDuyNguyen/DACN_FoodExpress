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

    @Test fun explicitPinReplacesOnlyTextPresentWhenRequestStarted() {
        val original = state.copy(addressLine = "First", confirmed = true)
        val result = original.applySuggestion(point, "Second", "First")
        assertEquals("Second", result.addressLine)
        assertFalse(result.confirmed)
        val edited = original.copy(addressLine = "Added house number")
        assertSame(edited, edited.applySuggestion(point, "Late", "First"))
        val moved = original.copy(lng = 107.0)
        assertSame(moved, moved.applySuggestion(point, "Late", "First"))
    }

    @Test fun failedReverseKeepsManualTextAndRequiresConfirmation() {
        val manual = state.copy(addressLine = "Manual", confirmed = true)
        for (response in listOf(null, " ", "x".repeat(256))) {
            val result = manual.applySuggestion(point, response, "Manual")
            assertEquals("Manual", result.addressLine)
            assertFalse(result.confirmed)
            assertNotNull(result.lookupStatus)
        }
    }
}
