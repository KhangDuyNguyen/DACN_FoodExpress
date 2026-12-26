package vn.hutech.foodexpress.driver.order

import android.app.Instrumentation
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.core.view.WindowCompat
import vn.hutech.foodexpress.core.ui.theme.FoodExpressTheme
import vn.hutech.foodexpress.driver.MainActivity
import vn.hutech.foodexpress.driver.data.order.*
import vn.hutech.foodexpress.driver.ui.order.*
import kotlinx.coroutines.CompletableDeferred
import java.io.File
import java.time.LocalDateTime

/** Isolated AVD. Real production Screen/VM; all account, command and order data below is FIXTURE. */
class DriverDeliveryUiInstrumentation : Instrumentation() {
    private var phoneSafePayments = false
    private var directory = "week5d1"
    override fun onCreate(arguments: Bundle?) {
        phoneSafePayments = arguments?.getString("phoneSafePayments") == "true"
        if (phoneSafePayments) {
            require(targetContext.packageName == "vn.hutech.foodexpress.driver.week9orderdetails")
            require(context.packageName == "vn.hutech.foodexpress.driver.week9orderdetails.test")
        }
        directory = arguments?.getString("directory") ?: directory
        require(directory in setOf("week5d1", "week5d1-large"))
        super.onCreate(arguments); start()
    }
    override fun onStart() {
        val report = StringBuilder("FIXTURE API/session, production Compose Screen and CurrentOrder VM. NOT real Backend E2E.\n")
        var passed = 0; var failed = 0
        var model: DriverCurrentOrderViewModel? = null
        var detailsModel: DriverOrderDetailsViewModel? = null
        var activity: MainActivity? = null
        fun test(name: String, block: () -> Unit) {
            if (phoneSafePayments && name !in setOf(
                    "Payment dialog reads fresh immediately and hides cached collection while loading",
                    "Payment HTTP409 offers no warning override and sends no delivery command",
                    "Financial read failure supports retry without guessing or sending a command",
                    "Changed amount on final read requires another explicit confirmation",
                    "Phone-safe final confirmation performs another fresh financial read",
                    "Phone-safe financial warning requires explicit continuation")) return
            try { block(); passed++; report.append("PASS $name\n") }
            catch (e: Throwable) { failed++; report.append("FAIL $name: $e\n${e.stackTrace.take(3).joinToString("\n")}\n") }
        }
        try {
            val main = startActivitySync(Intent(targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
            activity = main
            var originalLightStatusBar = false
            runOnMainSync { originalLightStatusBar = WindowCompat.getInsetsController(main.window, main.window.decorView).isAppearanceLightStatusBars }
            val owner = mutableStateOf<Long?>(7)
            var source = FixtureSource("PREPARING")
            val maps = mutableListOf<OrderDirectionsTarget>()
            var home = 0
            var renderIndex = 0
            var financialMode = "READY"
            var financialAmount = "25000"
            var financialGate: CompletableDeferred<Unit>? = null
            var financialReads = 0
            fun render(status: String) {
                val marker = "5D fixture ${++renderIndex}: $status"
                runOnMainSync {
                    model?.clear(); detailsModel?.bind(null); source = FixtureSource(status)
                    financialMode = "READY"; financialAmount = "25000"; financialGate = null
                    financialReads = 0
                    val vm = DriverCurrentOrderViewModel(source); model = vm
                    val detailVm = DriverOrderDetailsViewModel(DriverOrderDetailsSource {
                        financialReads++
                        financialGate?.await()
                        val order = source.current
                        if (order == null) OrderDetailsResult.Blocked(404)
                        else if (financialMode == "409") OrderDetailsResult.Blocked(409)
                        else if (financialMode == "UNAVAILABLE") OrderDetailsResult.Unavailable
                        else OrderDetailsResult.Loaded(DriverOrderDetails(order.orderId, order.status, order.updatedAt,
                            DriverOrderPaymentDto("VND", "COD", null, null,
                                java.math.BigDecimal(if (financialAmount == "25000") "20000" else "21000"),
                                java.math.BigDecimal("5000"), java.math.BigDecimal.ZERO, java.math.BigDecimal(financialAmount),
                                "COLLECT_CASH", java.math.BigDecimal(financialAmount)), emptyList()))
                    }); detailsModel = detailVm
                    owner.value = 7; vm.setForeground(true); vm.activateSession(7)
                    main.setContent {
                        val current by vm.state.collectAsState()
                        LaunchedEffect(current, owner.value) {
                            val order = current.order
                            detailVm.bind(if (current.verified && current.error == null && current.ownerId == owner.value && order != null)
                                OrderDetailsContext(current.ownerId!!, order.orderId, order.status, order.updatedAt.toString()) else null)
                        }
                        key(marker) { FoodExpressTheme { Surface(Modifier.semantics { contentDescription = marker }) {
                            DriverOrderDetailScreen(current, owner.value,
                                onBack = { home++; vm.dismissCompletion() }, onRetry = vm::refresh,
                                onDirections = { maps.add(it); MapsOpenResult.OPENED },
                                onDelivery = vm::changeDeliveryStatus, onRetryDelivery = vm::retryPendingDelivery, details = detailVm)
                        } } }
                    }
                }
                await { model!!.state.value.verified && nodes().any { it.contentDescription?.toString() == marker } && text("FIXTURE-5D-950501") != null }
            }
            test("PREPARING waits for the merchant and shows four-step progress") {
                render("PREPARING")
                check(text("Đang chờ quán") != null)
                check(text("Chuẩn bị") != null && text("Sẵn sàng") != null && text("Đang giao") != null && text("Hoàn thành") != null)
                check(button("Đã lấy món") == null)
                runOnMainSync { check(!WindowCompat.getInsetsController(main.window, main.window.decorView).isAppearanceLightStatusBars) }
                capture("01-preparing.png")
            }
            test("All information and both vector direction buttons remain reachable by scrolling") {
                check(text("Thời gian đặt: 12/11/2026 12:00") != null && text("Cập nhật: 12/11/2026 12:00") != null)
                reveal("Chỉ đường đến nhà hàng"); click("Chỉ đường đến nhà hàng")
                reveal("Người nhận: FIXTURE Receiver"); check(text("Người nhận: FIXTURE Receiver")?.isVisibleToUser == true)
                reveal("Ghi chú: Ghi chú thử nghiệm"); check(text("Ghi chú: Ghi chú thử nghiệm")?.isVisibleToUser == true)
                reveal("Chỉ đường đến khách hàng"); click("Chỉ đường đến khách hàng")
                check(maps == listOf(OrderDirectionsTarget.RESTAURANT, OrderDirectionsTarget.CUSTOMER))
                reveal("Thông tin món ăn chưa khả dụng.")
                check(text("Thông tin thanh toán chưa khả dụng.") != null)
                check(button("Đã lấy món") == null && source.commands.isEmpty())
                capture("08-detail-scrolled.png")
            }
            test("READY_FOR_PICKUP keeps pickup enabled without an invented wait") {
                render("READY_FOR_PICKUP"); check(text("Món đã sẵn sàng") != null)
                check(button("Đã lấy món")?.isEnabled == true); capture("02-ready-for-pickup.png")
            }
            test("Cancel pickup confirmation sends zero PATCH and shows only one dialog") {
                click("Đã lấy món"); await { text("Bạn đã thực sự nhận món từ nhà hàng chưa?") != null }
                check(source.commands.isEmpty()); check(text("Xác nhận giao hàng thành công?") == null)
                checkDialogActions("Xác nhận đã lấy món")
                capture("03-confirm-pickup.png"); click("Hủy")
                await { text("Bạn đã thực sự nhận món từ nhà hàng chưa?") == null }
                check(source.commands.isEmpty() && model!!.state.value.order?.status == "READY_FOR_PICKUP")
            }
            test("Confirmed pickup sends one command; busy guard prevents double tap") {
                source.gate = CompletableDeferred()
                click("Đã lấy món"); await { text("Xác nhận đã lấy món") != null }; click("Xác nhận đã lấy món")
                try {
                    await { model!!.state.value.deliverySending && button("Đã lấy món")?.isEnabled == false }
                    check(source.commands.size == 1)
                    runOnMainSync { model!!.changeDeliveryStatus("DELIVERING") }
                    check(source.commands.size == 1)
                } finally { runOnMainSync { source.gate?.complete(Unit) } }
                await { text("Đang giao hàng") != null && text("Đã giao") != null && model!!.state.value.verified }
                check(source.commands == listOf("DELIVERING")); capture("05-delivering.png")
            }
            test("Cancel delivered confirmation does not send DELIVERED") {
                click("Đã giao"); await { text("Xác nhận giao hàng thành công?") != null }
                checkDialogActions("Xác nhận giao thành công")
                capture("06-confirm-delivered.png"); click("Hủy")
                await { text("Xác nhận giao hàng thành công?") == null }
                check(source.commands == listOf("DELIVERING"))
            }
            test("Server confirms DELIVERED; null current order does not erase success or expose recipient") {
                click("Đã giao"); await { button("Xác nhận giao thành công")?.isEnabled == true }; click("Xác nhận giao thành công")
                await { text("Giao hàng thành công!") != null && model!!.state.value.verified }
                check(model!!.state.value.order == null && source.current == null)
                repeat(2) { runOnMainSync { model!!.refresh() }; await { !model!!.state.value.loading } }
                check(text("Giao hàng thành công!") != null && text("FIXTURE Receiver") == null)
                check(text("Thu nhập") == null && text("80%") == null && text("COD") == null)
                capture("07-delivered.png")
            }
            test("Completion survives same-owner recheck but disappears immediately for another owner") {
                runOnMainSync { model!!.setForeground(false); model!!.pauseSessionVerification(); model!!.setForeground(true); model!!.activateSession(7) }
                await { text("Giao hàng thành công!") != null && model!!.state.value.verified }
                runOnMainSync { owner.value = 8 }
                await { text("Giao hàng thành công!") == null && text("Đơn FIXTURE-5D-950501") == null }
                runOnMainSync { model!!.clear() }
                check(model!!.state.value.order == null && model!!.state.value.completion == null)
            }
            test("PLACED waits for the merchant with no pickup action") {
                render("PLACED"); check(text("Đang chờ quán") != null)
                check(button("Đã lấy món") == null && button("Đã giao") == null)
                check(source.commands.isEmpty())
            }
            test("Unknown GET hides recipient and prevents delivery commands") {
                render("PREPARING"); source.failure = CurrentOrderResult.Failed("FIXTURE connection unavailable")
                runOnMainSync { model!!.refresh() }
                await { !model!!.state.value.verified && !model!!.state.value.loading && text("Chưa xác minh được đơn hiện tại") != null }
                check(text("Chưa xác minh được đơn hiện tại") != null && text("FIXTURE Receiver") == null)
                check(button("Đã lấy món") == null && source.commands.isEmpty())
            }
            test("Lost DELIVERED response stays uncertain until exact history evidence arrives") {
                render("DELIVERING"); source.loseResponse = true
                click("Đã giao"); await { button("Xác nhận giao thành công")?.isEnabled == true }; click("Xác nhận giao thành công")
                await { model!!.state.value.deliveryPending != null && !model!!.state.value.deliverySending && !model!!.state.value.loading }
                check(text("Giao hàng thành công!") == null && source.commands == listOf("DELIVERED"))
                runOnMainSync { source.history[950501] = source.now.plusSeconds(1) }
                click("Kiểm tra lịch sử"); await { text("Giao hàng thành công!") != null }
                check(source.commands == listOf("DELIVERED"))
            }
            test("Home acknowledgement removes the completion receipt") {
                click("Quay về Trang chủ"); await { model!!.state.value.completion == null }; check(home == 1)
            }
            test("Pickup becomes available after the merchant marks the order ready") {
                render("PREPARING"); check(button("Đã lấy món") == null)
                runOnMainSync {
                    source.current = source.current!!.copy(status = "READY_FOR_PICKUP")
                    model!!.refresh()
                }
                await { button("Đã lấy món")?.isEnabled == true }
                check(source.commands.isEmpty())
            }
            test("Payment dialog reads fresh immediately and hides cached collection while loading") {
                render("DELIVERING")
                runOnMainSync { financialGate = CompletableDeferred() }
                click("Đã giao")
                try {
                    await { text("Đang xác minh thanh toán…") != null }
                    check(button("Xác nhận giao thành công")?.isEnabled == false)
                    check(text("25.000đ") == null && source.commands.isEmpty())
                } finally { runOnMainSync { financialGate?.complete(Unit); financialGate = null } }
                await { button("Xác nhận giao thành công")?.isEnabled == true }
                click("Hủy"); check(source.commands.isEmpty())
            }
            test("Payment HTTP409 offers no warning override and sends no delivery command") {
                render("DELIVERING"); runOnMainSync { financialMode = "409" }
                click("Đã giao")
                await { text("Chưa xác minh được quyền hoặc trạng thái đơn. Vui lòng đóng và đồng bộ lại; không thể xác nhận giao.") != null }
                check(button("Xác nhận giao thành công")?.isEnabled == false)
                check(button("Tôi đã đọc cảnh báo và vẫn tiếp tục") == null && source.commands.isEmpty())
                click("Hủy")
            }
            test("Financial read failure supports retry without guessing or sending a command") {
                render("DELIVERING"); runOnMainSync { financialMode = "UNAVAILABLE" }
                click("Đã giao"); await { button("Tôi đã đọc cảnh báo và vẫn tiếp tục") != null }
                check(button("Xác nhận giao thành công")?.isEnabled == false && source.commands.isEmpty())
                runOnMainSync { financialMode = "READY" }; click("Thử xác minh lại")
                await { button("Xác nhận giao thành công")?.isEnabled == true }
                click("Hủy"); check(source.commands.isEmpty())
            }
            test("Changed amount on final read requires another explicit confirmation") {
                render("DELIVERING"); click("Đã giao")
                await { button("Xác nhận giao thành công")?.isEnabled == true }
                runOnMainSync { financialAmount = "26000" }; click("Xác nhận giao thành công")
                await { text("Thông tin thanh toán đã thay đổi. Hãy kiểm tra và xác nhận lại.") != null }
                check(source.commands.isEmpty() && button("Xác nhận giao thành công")?.isEnabled == true)
                click("Hủy")
            }
            if (phoneSafePayments) test("Phone-safe final confirmation performs another fresh financial read") {
                render("DELIVERING"); click("Đã giao")
                await { button("Xác nhận giao thành công")?.isEnabled == true }
                val before = financialReads
                runOnMainSync { financialGate = CompletableDeferred() }
                click("Xác nhận giao thành công")
                try {
                    await { financialReads > before && button("Xác nhận giao thành công")?.isEnabled == false }
                    check(source.commands.isEmpty())
                } finally { runOnMainSync { financialGate?.complete(Unit); financialGate = null } }
                await { text("Giao hàng thành công!") != null }
                check(source.commands == listOf("DELIVERED"))
            }
            if (phoneSafePayments) test("Phone-safe financial warning requires explicit continuation") {
                render("DELIVERING"); runOnMainSync { financialMode = "UNAVAILABLE" }
                click("Đã giao"); await { button("Tôi đã đọc cảnh báo và vẫn tiếp tục")?.isEnabled == true }
                check(source.commands.isEmpty() && button("Xác nhận giao thành công")?.isEnabled == false)
                click("Tôi đã đọc cảnh báo và vẫn tiếp tục")
                await { text("Giao hàng thành công!") != null }
                check(source.commands == listOf("DELIVERED"))
            }
            test("Dashboard recovery action reopens an uncertain delivery and hides itself for a different owner") {
                render("DELIVERING"); source.loseResponse = true
                click("Đã giao"); await { button("Xác nhận giao thành công")?.isEnabled == true }; click("Xác nhận giao thành công")
                await { model!!.state.value.deliveryPending != null && !model!!.state.value.deliverySending && !model!!.state.value.loading }
                val showDetail = mutableStateOf(false)
                runOnMainSync { main.setContent {
                    val current by model!!.state.collectAsState()
                    FoodExpressTheme { Surface {
                        if (showDetail.value) DriverOrderDetailScreen(current, owner.value,
                            onBack = { showDetail.value = false }, onRetry = { model!!.refresh() },
                            onDirections = { MapsOpenResult.UNVERIFIED }, onDelivery = { model!!.changeDeliveryStatus(it) },
                            onRetryDelivery = { model!!.retryPendingDelivery() })
                        else DriverDeliveryRecoveryAction(current, owner.value) { showDetail.value = true }
                    } }
                } }
                await { button("Kiểm tra thao tác giao hàng") != null }
                runOnMainSync { owner.value = 8 }; await { button("Kiểm tra thao tác giao hàng") == null }
                runOnMainSync { owner.value = 7 }; await { button("Kiểm tra thao tác giao hàng") != null }
                click("Kiểm tra thao tác giao hàng"); await { button("Kiểm tra lịch sử") != null }
                check(source.commands == listOf("DELIVERED") && text("FIXTURE Receiver") == null)
                runOnMainSync { source.history[950501] = source.now.plusSeconds(1) }
                click("Kiểm tra lịch sử"); await { text("Giao hàng thành công!") != null }
                check(source.commands == listOf("DELIVERED"))
            }
            test("Detail status-bar appearance is local and restores after leaving the screen") {
                runOnMainSync { main.setContent { FoodExpressTheme { Surface { androidx.compose.material3.Text("FIXTURE detail closed") } } } }
                await { text("FIXTURE detail closed") != null }
                runOnMainSync { check(WindowCompat.getInsetsController(main.window, main.window.decorView).isAppearanceLightStatusBars == originalLightStatusBar) }
            }
            report.append("FONT_SCALE=${targetContext.resources.configuration.fontScale}\n")
        } catch (e: Throwable) { failed++; report.append("FAIL runner: $e\n") }
        finally {
            runOnMainSync { detailsModel?.bind(null); model?.clear(); activity?.finish() }
            report.append("RESULT: PASS=$passed FAIL=$failed\n")
            finish(if (failed == 0) android.app.Activity.RESULT_OK else android.app.Activity.RESULT_CANCELED,
                Bundle().apply { putString("stream", report.toString()) })
        }
    }

    private fun nodes(): List<AccessibilityNodeInfo> {
        if (android.os.Build.VERSION.SDK_INT >= 34) uiAutomation.clearCache()
        val root = uiAutomation.rootInActiveWindow ?: return emptyList()
        if (phoneSafePayments) check(root.packageName?.toString() == targetContext.packageName) { "Foreground outside QA35" }
        val result = mutableListOf<AccessibilityNodeInfo>()
        fun visit(node: AccessibilityNodeInfo) { result.add(node); for (i in 0 until node.childCount) node.getChild(i)?.let(::visit) }
        visit(root); return result
    }
    private fun text(value: String) = nodes().firstOrNull { it.text?.toString() == value }
    private fun button(value: String): AccessibilityNodeInfo? {
        var n = text(value)
        repeat(5) { if (n?.isClickable == true || n?.isEnabled == false) return n; n = n?.parent }
        return null
    }
    private fun click(value: String) {
        // VM publication can precede Compose's next frame; interact only with the actual enabled UI node.
        await { button(value)?.let { it.isEnabled && it.isVisibleToUser } == true }
        check(button(value)?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) { "Missing/cannot click: $value" }
    }
    private fun checkDialogActions(confirmLabel: String) {
        await { button(confirmLabel)?.isVisibleToUser == true && button("Hủy")?.isVisibleToUser == true }
        val confirm = Rect(); val cancel = Rect()
        button(confirmLabel)!!.getBoundsInScreen(confirm); button("Hủy")!!.getBoundsInScreen(cancel)
        check(confirm.left == cancel.left && confirm.right == cancel.right && confirm.bottom <= cancel.top) {
            "Both dialogs must use the same full-width Confirm then Cancel arrangement: $confirm / $cancel"
        }
    }
    private fun reveal(value: String) {
        val end = SystemClock.elapsedRealtime() + 15_000
        while (SystemClock.elapsedRealtime() < end) {
            val snapshot = nodes()
            if (snapshot.any { it.text?.toString() == value && it.isVisibleToUser }) return
            snapshot.firstOrNull { it.isScrollable && it.isVisibleToUser &&
                it.actionList.any { action -> action.id == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD } }
                ?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
            try { uiAutomation.waitForIdle(100, 1_000) } catch (_: Exception) { }
        }
        error("Detail content not reachable within 15 seconds: $value")
    }
    private fun await(check: () -> Boolean) {
        val end = SystemClock.elapsedRealtime() + 15_000
        while (SystemClock.elapsedRealtime() < end) { if (check()) return; SystemClock.sleep(100) }
        error("Condition timed out after 15 seconds")
    }
    private fun capture(name: String) {
        if (phoneSafePayments) return
        try { uiAutomation.waitForIdle(150, 2_000) } catch (_: Exception) { }
        val folder = File(targetContext.getExternalFilesDir(null), directory).apply { mkdirs() }
        val bitmap = checkNotNull(uiAutomation.takeScreenshot())
        File(folder, name).outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        bitmap.recycle()
    }

    private class FixtureSource(status: String) : DriverCurrentOrderSource {
        val now = LocalDateTime.of(2026, 11, 12, 12, 0)
        var current: DriverCurrentOrder? = DriverCurrentOrder(950501, "FIXTURE-5D-950501", status, now, now,
            950901, "FIXTURE Nhà hàng", "Địa chỉ nhà hàng thử nghiệm", "0280000000", 10.77, 106.70,
            "FIXTURE Receiver", "0900000000", "Địa chỉ giao hàng thử nghiệm", 10.78, 106.71, "Ghi chú thử nghiệm")
        var failure: CurrentOrderResult? = null
        var gate: CompletableDeferred<Unit>? = null
        var loseResponse = false
        val commands = mutableListOf<String>()
        override suspend fun load(): CurrentOrderResult = failure ?: CurrentOrderResult.Loaded(current, now)
        val history = mutableMapOf<Long, LocalDateTime>()
        override suspend fun findDeliveredAt(orderId: Long) = history[orderId]
        override suspend fun changeStatus(orderId: Long, target: String): DriverDeliveryResult {
            commands.add(target); gate?.await(); gate = null
            current = if (target == "DELIVERED") null else current?.copy(status = target, updatedAt = now.plusSeconds(1))
            if (loseResponse) { loseResponse = false; return DriverDeliveryResult.Uncertain("FIXTURE mất phản hồi; chưa rõ kết quả.") }
            return DriverDeliveryResult.Updated(DriverDeliveryStatus(orderId, target,
                if (target == "DELIVERED") now.plusSeconds(1) else null))
        }
    }
}
