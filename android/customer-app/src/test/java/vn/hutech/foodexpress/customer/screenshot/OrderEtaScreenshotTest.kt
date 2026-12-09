package vn.hutech.foodexpress.customer.screenshot

import androidx.compose.runtime.Composable
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.hutech.foodexpress.customer.cart.Cart
import vn.hutech.foodexpress.customer.checkout.Address
import vn.hutech.foodexpress.customer.checkout.PaymentMethod
import vn.hutech.foodexpress.customer.checkout.PriceBreakdown
import vn.hutech.foodexpress.customer.checkout.ui.CheckoutActions
import vn.hutech.foodexpress.customer.checkout.ui.CheckoutContent
import vn.hutech.foodexpress.customer.checkout.ui.CheckoutUiState
import vn.hutech.foodexpress.customer.orders.eta.OrderEta
import vn.hutech.foodexpress.customer.orders.eta.describeOrderEta
import vn.hutech.foodexpress.customer.tracking.OrderTrackingScreen
import vn.hutech.foodexpress.customer.tracking.OrderTrackingState
import vn.hutech.foodexpress.customer.tracking.TrackingConnection
import vn.hutech.foodexpress.customer.tracking.TrackingOrderDetails
import java.math.BigDecimal

/** Anh thoi gian giao du kien (ETA) o man thanh toan va man theo doi don, du lieu tu phan hoi that cua backend. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xxhdpi")
class OrderEtaScreenshotTest {
    private val gson = Gson()
    private fun fixture(name: String) = requireNotNull(javaClass.getResource("/fixtures/$name.json")).readText()
    private fun eta(name: String): OrderEta = gson.fromJson(fixture(name), OrderEta::class.java)

    @Test
    @Config(qualifiers = "w400dp-h1500dp-xxhdpi") // man cao hon de thay phan "Chi tiet thanh toan" o cuoi
    fun checkoutShowsTheEstimate() = captureScreen("eta-01-thanh-toan-du-kien-giao") {
        val cart = gson.fromJson(fixture("cart"), Cart::class.java)
        val addresses: List<Address> = gson.fromJson(fixture("addresses"), object : TypeToken<List<Address>>() {}.type)
        // Gia cua gio hang nay, kem phan ETA ma backend tra ve trong /orders/preview.
        val estimate = gson.fromJson(fixture("preview-eta"), PriceBreakdown::class.java)
        val price = gson.fromJson(fixture("preview"), PriceBreakdown::class.java).copy(
            estimatedMinutes = estimate.estimatedMinutes,
            estimatedMinutesLow = estimate.estimatedMinutesLow,
            estimatedMinutesHigh = estimate.estimatedMinutesHigh,
            etaMethod = estimate.etaMethod,
            etaMethodLabel = estimate.etaMethodLabel,
        )
        CheckoutContent(
            CheckoutUiState(
                loading = false, cart = cart, addresses = addresses,
                selectedAddressId = addresses.first { it.isDefault }.id, price = price,
                paymentMethod = PaymentMethod.COD,
            ),
            CheckoutActions(),
        )
    }

    @Test
    fun trackingShowsTheExpectedTime() = captureScreen("eta-02-theo-doi-du-kien-giao") {
        tracking(eta("order-eta-active"))
    }

    @Test
    fun trackingWarnsWhenTheOrderIsLate() = captureScreen("eta-03-theo-doi-tre-hon-du-kien") {
        tracking(eta("order-eta-active").copy(late = true, remainingMinutes = 0))
    }

    @Test
    fun deliveredOrderComparesWithTheEstimate() = captureScreen("eta-04-da-giao-so-voi-du-kien") {
        tracking(eta("order-eta-delivered"))
    }

    @Composable
    private fun tracking(eta: OrderEta) {
        OrderTrackingScreen(
            state = OrderTrackingState(
                orderId = eta.orderId,
                orderCode = "FE-${eta.orderId}",
                status = eta.status,
                connection = TrackingConnection.Connected,
            ),
            onBack = {},
            onSignIn = {},
            details = TrackingOrderDetails(
                orderId = eta.orderId,
                deliveryAddress = "10 Lê Lợi, Phường Bến Nghé, Quận 1, TP.HCM",
                totalAmount = BigDecimal("141000"),
            ),
            eta = describeOrderEta(eta),
        )
    }
}
