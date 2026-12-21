package vn.hutech.foodexpress.customer.checkout.ui
import org.junit.Assert.*
import org.junit.Test
class CustomerFixPolicyTest {
    @Test fun freshAccurateFixAccepted() { assertTrue(customerFixUsable(10.0, 106.0, 20.0, 1000L)) }
    @Test fun staleOrFutureRejected() { assertFalse(customerFixUsable(10.0, 106.0, 20.0, 30_001)); assertFalse(customerFixUsable(10.0, 106.0, 20.0, -1)) }
    @Test fun invalidOrApproximateRejected() { assertFalse(customerFixUsable(Double.NaN, 106.0, 20.0, 0)); assertFalse(customerFixUsable(10.0, 106.0, 201.0, 0)); assertFalse(customerFixUsable(10.0, 181.0, 20.0, 0)) }
}
