import androidx.lifecycle.*
import kotlinx.coroutines.*
import vn.hutech.foodexpress.driver.data.order.*
import vn.hutech.foodexpress.driver.ui.order.*
import vn.hutech.foodexpress.driver.data.auth.DriverAuthRepository
import com.google.gson.Gson
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.math.BigDecimal

private val json = """{"orderId":301,"orderStatus":"DELIVERING","updatedAt":"2026-12-06T18:00:00","serverTime":"2026-12-06T18:00:01","payment":{"currency":"VND","method":"COD","status":null,"refundStatus":null,"subtotal":94000,"deliveryFee":15000,"discountAmount":10000,"totalAmount":99000,"collectionStatus":"COLLECT_CASH","amountToCollect":99000},"items":[{"orderItemId":701,"name":"Snapshot meal","quantity":2,"unitPrice":47000,"lineTotal":94000,"options":[{"name":"Large","extraPrice":10000},{"name":"Jelly","extraPrice":7000}]}]}"""
private fun dto() = Gson().fromJson(json, DriverOrderDetailsDto::class.java)
private fun loaded(value: DriverOrderDetailsDto = dto()) = parseOrderDetails(value,301) as OrderDetailsResult.Loaded
private val context = OrderDetailsContext(42,301,"DELIVERING","2026-12-06T18:00:00")
private class Source : DriverOrderDetailsSource {
    var result: OrderDetailsResult = loaded()
    var calls = 0
    var gate: CompletableDeferred<Unit>? = null
    var ignoreCancel = false
    override suspend fun load(orderId: Long): OrderDetailsResult {
        calls++; val captured = result; val waiting = gate
        if (ignoreCancel) withContext(NonCancellable) { waiting?.await() } else waiting?.await()
        return captured
    }
}
fun main() = runBlocking {
    testDispatcher = Dispatchers.Unconfined
    var passed = 0
    suspend fun test(name: String, check: suspend () -> Unit) { check(); passed++; println("PASS $name") }
    test("COD snapshot uses supplied collection; options are not added again") {
        val d = loaded().details
        check(d.payment!!.amountToCollect == BigDecimal("99000")); check(d.items!![0].unitPrice == BigDecimal("47000"))
    }
    test("Missing financial data is unknown, never zero") {
        check(loaded(dto().copy(payment=null)).details.payment == null)
        check(loaded(dto().copy(payment=dto().payment!!.copy(amountToCollect=null))).details.payment!!.collectionStatus == "UNCONFIRMED")
    }
    test("VietQR: only verified payment with zero collection and no refund") {
        val p = dto().payment!!.copy(method="VIETQR", status="SUCCESS", collectionStatus="NO_COLLECTION", amountToCollect=BigDecimal.ZERO)
        check(loaded(dto().copy(payment=p)).details.payment!!.collectionStatus == "NO_COLLECTION")
        for (bad in listOf(p.copy(status="PENDING"), p.copy(refundStatus="PENDING"),
                p.copy(amountToCollect=BigDecimal.ONE), p.copy(collectionStatus="COLLECT_CASH"))) {
            val result = loaded(dto().copy(payment=bad)).details.payment!!
            check(result.collectionStatus == "UNCONFIRMED" && result.amountToCollect == null)
        }
    }
    test("Online requires SUCCESS and zero Backend collection") {
        val p = dto().payment!!.copy(method="MOMO",status="SUCCESS",collectionStatus="NO_COLLECTION",amountToCollect=BigDecimal.ZERO)
        check(loaded(dto().copy(payment=p)).details.payment!!.collectionStatus == "NO_COLLECTION")
        check(loaded(dto().copy(payment=p.copy(status="PENDING"))).details.payment!!.amountToCollect == null)
        check(loaded(dto().copy(payment=p.copy(refundStatus="PENDING"))).details.payment!!.amountToCollect == null)
    }
    test("Missing nullable status/refund fields are not confirmed absence") {
        for (field in listOf("status", "refundStatus")) {
            val tree = Gson().fromJson(json, com.google.gson.JsonObject::class.java)
            tree.getAsJsonObject("payment").remove(field)
            val parsed = Gson().fromJson(tree, DriverOrderDetailsDto::class.java)
            check(loaded(parsed).details.payment!!.amountToCollect == null)
        }
    }
    test("Malformed null item/option isolates item failure from valid payment") {
        for (items in listOf("[null]", "[{\"orderItemId\":701,\"name\":\"QA\",\"quantity\":1,\"unitPrice\":1,\"lineTotal\":1,\"options\":[null]}]")) {
            val tree = Gson().fromJson(json, com.google.gson.JsonObject::class.java)
            tree.add("items", Gson().fromJson(items, com.google.gson.JsonArray::class.java))
            val d = loaded(Gson().fromJson(tree, DriverOrderDetailsDto::class.java)).details
            check(d.items == null && d.payment!!.amountToCollect != null)
        }
    }
    test("Missing/invalid items do not destroy valid payment") {
        val d = loaded(dto().copy(items=listOf(DriverOrderItemDto()))).details
        check(d.items == null && d.payment!!.amountToCollect != null)
    }
    test("Foreign order and terminal response block state") {
        check(parseOrderDetails(dto().copy(orderId=302),301) == OrderDetailsResult.Blocked(409))
        check(parseOrderDetails(dto().copy(orderStatus="DELIVERED"),301) == OrderDetailsResult.Blocked(409))
    }
    test("Bind once; same context does not add detail polling") {
        val s=Source(); val vm=DriverOrderDetailsViewModel(s);vm.bind(context); repeat(3){vm.bind(context)};check(s.calls==1)
    }
    test("Opening dialog immediately reads fresh and hides cache") {
        val s=Source();val vm=DriverOrderDetailsViewModel(s);vm.bind(context)
        s.gate=CompletableDeferred();vm.openPaymentCheck()
        check(s.calls==2 && vm.state.value.check==PaymentCheck.LOADING && vm.state.value.details==null && vm.state.value.checkedPayment==null)
        s.gate!!.complete(Unit);yield();check(vm.state.value.check==PaymentCheck.READY)
    }
    test("Final confirmation performs fresh GET before delivery callback") {
        val s=Source();val vm=DriverOrderDetailsViewModel(s);vm.bind(context);vm.openPaymentCheck()
        s.gate=CompletableDeferred();var commands=0;vm.confirmDelivery{commands++};check(commands==0 && s.calls==3)
        vm.confirmDelivery{commands++};s.gate!!.complete(Unit);yield();check(commands==1)
    }
    test("Changed payment requires reconfirmation") {
        val s=Source();val vm=DriverOrderDetailsViewModel(s);vm.bind(context);vm.openPaymentCheck()
        val p=dto().payment!!.copy(subtotal=BigDecimal("95000"),totalAmount=BigDecimal("100000"),amountToCollect=BigDecimal("100000"))
        s.result=loaded(dto().copy(payment=p));var commands=0;vm.confirmDelivery{commands++}
        check(commands==0 && vm.state.value.changed && vm.state.value.checkedPayment==p)
        vm.confirmDelivery{commands++};check(commands==1)
    }
    for(code in listOf(400,401,403,404,409)) test("HTTP $code cannot continue past delivery guard") {
        val s=Source();val vm=DriverOrderDetailsViewModel(s);vm.bind(context);s.result=OrderDetailsResult.Blocked(code);vm.openPaymentCheck()
        var commands=0;vm.continueAfterWarning{commands++};vm.confirmDelivery{commands++}
        check(commands==0 && vm.state.value.check==PaymentCheck.BLOCKED)
    }
    test("Read failure requires explicit warning acknowledgement") {
        val s=Source();val vm=DriverOrderDetailsViewModel(s);vm.bind(context);s.result=OrderDetailsResult.Unavailable;vm.openPaymentCheck()
        var commands=0;vm.confirmDelivery{commands++};check(commands==0 && vm.state.value.details==null)
        vm.continueAfterWarning{commands++};check(commands==1)
    }
    test("Unknown payment follows warning policy, not a guessed amount") {
        val s=Source();val vm=DriverOrderDetailsViewModel(s);vm.bind(context);s.result=loaded(dto().copy(payment=null));vm.openPaymentCheck()
        check(vm.state.value.check==PaymentCheck.WARNING && vm.state.value.checkedPayment==null)
    }
    test("Order status conflict is a hard guard") {
        val s=Source();val vm=DriverOrderDetailsViewModel(s);vm.bind(context);s.result=loaded(dto().copy(orderStatus="READY_FOR_PICKUP"));vm.openPaymentCheck()
        check(vm.state.value.blockedCode==409)
    }
    test("Account/order switch ignores non-cooperative old response") {
        val s=Source();val vm=DriverOrderDetailsViewModel(s);s.gate=CompletableDeferred();s.ignoreCancel=true;vm.bind(context)
        vm.bind(null);s.gate!!.complete(Unit);yield();check(vm.state.value.details==null && vm.state.value.context==null)
    }
    test("Closing dialog cancels final confirmation callback") {
        val s=Source();val vm=DriverOrderDetailsViewModel(s);vm.bind(context);vm.openPaymentCheck()
        s.gate=CompletableDeferred();s.ignoreCancel=true;var commands=0;vm.confirmDelivery{commands++};vm.closePaymentCheck()
        s.gate!!.complete(Unit);yield();check(commands==0)
    }
    test("Real Retrofit details path, authorization, HTTP error mapping") {
        val server=HttpServer.create(InetSocketAddress("127.0.0.1",0),0);var code=200
        server.createContext("/api/driver/orders/301/details") { e ->
            check(e.requestMethod=="GET" && e.requestHeaders.getFirst("Authorization")=="Bearer fixture-token")
            val bytes=json.toByteArray();e.responseHeaders.add("Content-Type","application/json");e.sendResponseHeaders(code,bytes.size.toLong());e.responseBody.use{it.write(bytes)}
        };server.start()
        try {
            val api=Retrofit.Builder().baseUrl("http://127.0.0.1:${server.address.port}/api/").addConverterFactory(GsonConverterFactory.create()).build().create(DriverOrderApi::class.java)
            val auth=DriverAuthRepository();val repo=DriverOrderDetailsRepository(api,auth)
            check(repo.load(301) is OrderDetailsResult.Loaded)
            for(c in listOf(401,403,404,409)){code=c;check(repo.load(301)==OrderDetailsResult.Blocked(c))}
            code=503;check(repo.load(301)==OrderDetailsResult.Unavailable)
            auth.token=null;check(repo.load(301)==OrderDetailsResult.Blocked(401))
        } finally {server.stop(0)}
    }
    finishTestScopes();println("RESULT: PASS=$passed FAIL=0; real Kotlin/Retrofit, synthetic fixtures only")
}
