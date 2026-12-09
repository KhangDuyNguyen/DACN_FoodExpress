package vn.hutech.foodexpress.customer.screenshot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.hutech.foodexpress.customer.cart.Cart
import vn.hutech.foodexpress.customer.cart.ui.CartContent
import vn.hutech.foodexpress.customer.cart.ui.CartUiState
import vn.hutech.foodexpress.customer.cart.ui.OptionPickerContent
import vn.hutech.foodexpress.customer.checkout.Address
import vn.hutech.foodexpress.customer.checkout.PaymentMethod
import vn.hutech.foodexpress.customer.checkout.PriceBreakdown
import vn.hutech.foodexpress.customer.checkout.ui.AddAddressContent
import vn.hutech.foodexpress.customer.checkout.ui.AddAddressState
import vn.hutech.foodexpress.customer.checkout.ui.CheckoutActions
import vn.hutech.foodexpress.customer.checkout.ui.CheckoutContent
import vn.hutech.foodexpress.customer.checkout.ui.CheckoutUiState
import vn.hutech.foodexpress.customer.restaurants.data.model.MenuDto

/** Anh cac man dat mon, du lieu lay tu fixture (phan hoi that cua backend). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xxhdpi")
class OrderFlowScreenshotTest {
    private val gson = Gson()
    private fun fixture(name: String) = requireNotNull(javaClass.getResource("/fixtures/$name.json")).readText()
    private val cart: Cart get() = gson.fromJson(fixture("cart"), Cart::class.java)
    private val addresses: List<Address> get() = gson.fromJson(fixture("addresses"), object : TypeToken<List<Address>>() {}.type)
    private val price: PriceBreakdown get() = gson.fromJson(fixture("preview"), PriceBreakdown::class.java)

    @Test
    fun optionPicker() = captureScreen("order-01-chon-tuy-chon") {
        val item = gson.fromJson(fixture("menu-13"), MenuDto::class.java).categories.flatMap { it.items }.first { it.id == 105L }
        val sizeGroup = item.optionGroups.first { it.name == "Size" }
        val extraGroup = item.optionGroups.first { it.name == "Thêm" }
        Box(Modifier.fillMaxSize().background(Color(0x99000000)), contentAlignment = Alignment.BottomCenter) {
            Box(Modifier.background(Color.White)) {
                OptionPickerContent(
                    item = item,
                    selection = mapOf(
                        sizeGroup.id to setOf(sizeGroup.options.first { it.name == "Lớn" }.id),
                        extraGroup.id to setOf(extraGroup.options.first().id),
                    ),
                    quantity = 2, showErrors = false, onToggle = { _, _ -> }, onQuantity = {}, onConfirm = {},
                )
            }
        }
    }

    @Test
    fun cart() = captureScreen("order-02-gio-hang") {
        CartContent(
            CartUiState(loading = false, cart = cart),
            onBack = {}, onRetry = {}, onQuantity = { _, _ -> }, onRemove = {}, onCheckout = {}, onBrowse = {},
        )
    }

    @Test
    fun cartBelowMinimum() = captureScreen("order-03-gio-hang-chua-du-toi-thieu") {
        val small = cart.copy(subtotal = 25_000.0, minOrderAmount = 50_000.0)
        CartContent(
            CartUiState(loading = false, cart = small),
            onBack = {}, onRetry = {}, onQuantity = { _, _ -> }, onRemove = {}, onCheckout = {}, onBrowse = {},
        )
    }

    @Test
    fun checkout() = captureScreen("order-04-thanh-toan") {
        val list = addresses
        CheckoutContent(
            CheckoutUiState(
                loading = false, cart = cart, addresses = list,
                selectedAddressId = list.first { it.isDefault }.id, price = price,
                paymentMethod = PaymentMethod.COD, note = "Ít cay",
            ),
            CheckoutActions(),
        )
    }

    @Test
    fun checkoutWrongVoucher() = captureScreen("order-05-thanh-toan-ma-sai") {
        val list = addresses
        CheckoutContent(
            CheckoutUiState(
                loading = false, cart = cart, addresses = list, selectedAddressId = list.first().id, price = price,
                paymentMethod = PaymentMethod.VNPAY, voucherInput = "KHONGCO", voucherError = "Mã voucher không tồn tại",
            ),
            CheckoutActions(),
        )
    }

    @Test
    fun addAddress() = captureScreen("order-06-them-dia-chi") {
        AddAddressContent(
            AddAddressState(
                receiverName = "Khách Demo Một", receiverPhone = "0911000001",
                addressLine = "25 Nguyễn Huệ, Phường Bến Nghé, Quận 1", lat = 10.77412, lng = 106.70348, isDefault = true,
            ),
            onBack = {}, onChange = {}, onLocate = {}, onSave = {},
        )
    }
}
