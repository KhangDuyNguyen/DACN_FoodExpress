package vn.hutech.foodexpress.driver.order

import android.content.Context
import java.io.Closeable
import java.math.BigDecimal
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.time.LocalDateTime
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import vn.hutech.foodexpress.driver.data.order.*
import vn.hutech.foodexpress.driver.ui.order.*

/** Synthetic orders, real licensed test photos and a GET-only loopback image server. */
internal class Prompt36UiFixtures(private val context: Context) : Closeable {
    data class Case(val id: String, val width: Int = 360, val height: Int = 640,
                    val font: Float = 1f, val image: String? = "photo-square.jpg",
                    val longText: Boolean = false, val largeValues: Boolean = false,
                    val mixed: Boolean = false, val count: Int = 2, val slow: Boolean = false,
                    val payment: String = "COD", val orderStatus: String = "DELIVERING")
    data class ImageRequest(val path: String, val status: Int, val authorizationPresent: Boolean)
    val requests = CopyOnWriteArrayList<ImageRequest>()
    private val running = AtomicBoolean(true)
    private val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
    private val workers = CopyOnWriteArrayList<Thread>()
    private val sockets = CopyOnWriteArrayList<Socket>()
    @Volatile private var slowGate = CountDownLatch(0)
    @Volatile var slowStarted = CountDownLatch(1)
        private set
    @Volatile var slowCompleted = CountDownLatch(1)
        private set
    private val listener = thread(name = "qa36-images", isDaemon = true) {
        while (running.get()) {
            val socket = try { server.accept() } catch (_: Exception) { break }
            sockets.add(socket)
            workers.add(thread(name = "qa36-image", isDaemon = true) {
                try { respond(socket) } finally { sockets.remove(socket); socket.close() }
            })
        }
    }

    val cases = listOf(
        Case("photo"), Case("missing", image = null), Case("invalid-url", image = "invalid"),
        Case("http-error", image = "missing.jpg"), Case("decode-error", image = "corrupt.jpg"),
        Case("slow", image = "photo-landscape.jpg", slow = true),
        Case("long-name-options-note", longText = true), Case("large-values", largeValues = true),
        Case("mixed-list", mixed = true, count = 8),
        Case("landscape", image = "photo-landscape.jpg"), Case("portrait", image = "photo-portrait.jpg"),
        Case("small-320", width = 320, height = 568, mixed = true, longText = true),
        Case("small-360-font13", font = 1.3f, longText = true),
        Case("small-320-font20", width = 320, height = 568, font = 2f, longText = true),
        Case("momo-paid", payment = "MOMO"), Case("vnpay-paid", payment = "VNPAY"),
        Case("unconfirmed", payment = "UNCONFIRMED"), Case("refund", payment = "REFUND"),
    )
    val timelineCases = listOf(320 to 1f, 320 to 1.3f, 320 to 2f, 360 to 1f, 360 to 1.3f, 360 to 2f, 412 to 1f).flatMap { (w,f) ->
        listOf("PENDING_PAYMENT","PLACED","ACCEPTED","PREPARING","READY_FOR_PICKUP","DELIVERING","DELIVERED").map { status ->
            Case("timeline-${w}-${f}-$status",width=w,height=if(w==320)568 else 640,font=f,orderStatus=status)
        }
    }
    private var selectedStatus = "DELIVERING"
    val now: LocalDateTime = LocalDateTime.of(2026, 12, 7, 10, 0)
    val owner = 990036L
    val current get() = DriverCurrentOrder(990036, "FIXTURE-UI36", selectedStatus, now, now,
        990036, "Quán QA tổng hợp", "Điểm lấy hàng QA", null, 10.0, 106.0,
        "Người nhận QA tổng hợp", "0000000000", "Điểm giao hàng QA", 10.1, 106.1, null)

    fun begin(case: Case) {
        selectedStatus = case.orderStatus
        slowGate.countDown()
        slowStarted = CountDownLatch(1)
        slowCompleted = CountDownLatch(1)
        slowGate = CountDownLatch(if (case.slow) 1 else 0)
    }
    fun releaseSlow() = slowGate.countDown()

    private fun imageUrl(case: Case, index: Int): String? {
        if (case.mixed && index % 2 == 1) return null
        return when (case.image) {
            null -> null
            "invalid" -> "javascript:qa36-invalid"
            else -> "http://127.0.0.1:${server.localPort}/${if (case.slow) "slow/" else ""}${case.image}?case=${case.id}&line=$index"
        }
    }

    fun details(case: Case): DriverOrderDetails {
        val items = (0 until case.count).map { index ->
            val first = index == 0
            DriverOrderItemDto(orderItemId = 990036L + index, menuItemId = 990036L + index,
                name = if (case.longText && first)
                    "Món QA tên rất dài: phần ăn đặc biệt cùng rau củ, nước sốt và lựa chọn theo yêu cầu của khách hàng"
                else if (first) "Món ăn QA có size và topping" else "Món ăn QA ${index + 1}",
                quantity = if (case.largeValues && first) 999 else if (first) 2 else 1,
                unitPrice = BigDecimal(if (case.largeValues && first) "123456789" else if (first) "47000" else "20000"),
                lineTotal = BigDecimal(if (case.largeValues && first) "123333332211" else if (first) "94000" else "20000"),
                imageUrl = imageUrl(case, index),
                note = if (case.longText && first) "Không cay, để riêng nước sốt. Ghi chú QA dài để kiểm tra nội dung được xuống dòng đầy đủ và không bị ảnh hoặc giá tiền che mất." else null,
                options = if (!first) emptyList() else if (case.longText) listOf(
                    DriverOrderOptionDto("Size lớn với tên lựa chọn dài", BigDecimal("10000")),
                    DriverOrderOptionDto("Topping QA kèm hướng dẫn để riêng", BigDecimal("7000")),
                    DriverOrderOptionDto("Không hành và không thêm gia vị", BigDecimal.ZERO))
                else listOf(DriverOrderOptionDto("Size lớn", BigDecimal("10000")),
                    DriverOrderOptionDto("Topping", BigDecimal("7000"))))
        }
        // Explicit synthetic snapshots; no production payment calculation is changed.
        val subtotal = BigDecimal(if (case.largeValues) "123333352211" else if (case.count == 8) "234000" else if (case.count == 1) "94000" else "114000")
        val total = BigDecimal(if (case.largeValues) "123333367211" else if (case.count == 8) "249000" else if (case.count == 1) "109000" else "129000")
        val online = case.payment in setOf("MOMO", "VNPAY")
        val known = case.payment == "COD" || online
        val payment = DriverOrderPaymentDto(currency = "VND", method = if (case.payment == "COD") "COD" else if (online) case.payment else "MOMO",
            status = if (case.payment == "COD") null else if (online) "SUCCESS" else if (case.payment == "REFUND") "REFUNDING" else null,
            refundStatus = if (case.payment == "REFUND") "PENDING" else null,
            subtotal = subtotal, deliveryFee = BigDecimal("15000"), discountAmount = BigDecimal.ZERO,
            totalAmount = total, collectionStatus = if (online) "NO_COLLECTION" else if (known) "COLLECT_CASH" else "UNCONFIRMED",
            amountToCollect = if (online) BigDecimal.ZERO else if (known) total else null)
        return DriverOrderDetails(current.orderId, current.status, now, payment, items)
    }

    private fun respond(socket: Socket) {
        socket.soTimeout = 5000
        val reader = socket.getInputStream().bufferedReader(Charsets.US_ASCII)
        val requestLine = reader.readLine().orEmpty().split(" ")
        val headers = mutableListOf<String>()
        while (true) { val line = reader.readLine() ?: break; if (line.isEmpty()) break; headers.add(line) }
        val raw = requestLine.getOrNull(1).orEmpty()
        val path = raw.substringBefore('?')
        val authorization = headers.any { it.startsWith("Authorization:", ignoreCase = true) }
        val asset = path.substringAfterLast('/')
        val allowed = asset in setOf("photo-square.jpg", "photo-landscape.jpg", "photo-portrait.jpg")
        val status = if (requestLine.firstOrNull() != "GET") 405 else if (allowed || asset == "corrupt.jpg") 200 else 404
        requests.add(ImageRequest(path, status, authorization))
        if (path.startsWith("/slow/")) { slowStarted.countDown(); check(slowGate.await(30, TimeUnit.SECONDS)) }
        val data = if (status == 200 && allowed) context.assets.open("prompt36/food/$asset").use { it.readBytes() }
            else if (asset == "corrupt.jpg") "not-an-image".toByteArray() else ByteArray(0)
        val header = "HTTP/1.1 $status QA\r\nContent-Type: image/jpeg\r\nContent-Length: ${data.size}\r\nConnection: close\r\nCache-Control: no-store\r\n\r\n"
        socket.getOutputStream().apply { write(header.toByteArray(Charsets.US_ASCII)); write(data); flush() }
        if (path.startsWith("/slow/")) slowCompleted.countDown()
    }

    override fun close() {
        running.set(false); releaseSlow(); server.close()
        sockets.forEach { runCatching { it.close() } }
        listener.join(1000); workers.forEach { it.join(1000) }
    }
}

/** Native Navigation fixture. Its account HTTP server binds loopback and never forwards a request. */
internal class Prompt36NavigationFixture(private val app: Context, private val assets: Context,
    private val orderFixture: Prompt36UiFixtures) : Closeable {
    val calls = CopyOnWriteArrayList<String>()
    private val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
    private val running = AtomicBoolean(true)
    private val workers = CopyOnWriteArrayList<Thread>()
    private val sockets = CopyOnWriteArrayList<Socket>()
    @Volatile var avatar: ByteArray? = assets.assets.open("prompt36/food/photo-square.jpg").use { it.readBytes() }
    @Volatile var user = vn.hutech.foodexpress.driver.data.auth.DriverAuthUser(990036, "Tài xế fixture QA36", "DRIVER", "ACTIVE")
    @Volatile var current: DriverCurrentOrder? = null
    @Volatile var readFailure = false
    @Volatile var truncateAvatarStream = false
    val commands = java.util.concurrent.atomic.AtomicInteger()
    val avatarGets get() = calls.count { it == "GET /api/driver/profile/avatar" }
    private val sessionDirectory = java.io.File(app.cacheDir, "prompt36-independent-session").apply { mkdirs() }
    private val fixtureContext = object : android.content.ContextWrapper(app) {
        override fun getNoBackupFilesDir(): java.io.File = sessionDirectory
    }
    private val sessions = vn.hutech.foodexpress.driver.data.session.DriverSessionStore(fixtureContext)
    val authRepository = vn.hutech.foodexpress.driver.data.auth.DriverAuthRepository(object : vn.hutech.foodexpress.driver.data.auth.DriverAuthApi {
        override suspend fun register(request: vn.hutech.foodexpress.driver.data.auth.DriverRegisterRequest): retrofit2.Response<vn.hutech.foodexpress.driver.data.auth.DriverRegisterResponse> = error("No registration")
        override suspend fun login(request: vn.hutech.foodexpress.driver.data.auth.DriverLoginRequest): retrofit2.Response<vn.hutech.foodexpress.driver.data.auth.DriverLoginResponse> {
            fun enc(s:String)=android.util.Base64.encodeToString(s.toByteArray(),android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING)
            val token=enc("{}")+"."+enc("{\"exp\":${System.currentTimeMillis()/1000+3600}}")+".independent-fixture"
            return retrofit2.Response.success(vn.hutech.foodexpress.driver.data.auth.DriverLoginResponse(token,user))
        }
        override suspend fun currentUser(authorization:String)=retrofit2.Response.success(user)
    },sessions)
    private val profiles = vn.hutech.foodexpress.driver.data.profile.DriverProfileRepository(object : vn.hutech.foodexpress.driver.data.profile.DriverProfileApi {
        override suspend fun getProfile(authorization:String)=retrofit2.Response.success(vn.hutech.foodexpress.driver.data.profile.DriverProfile(
            fullName=user.fullName,phone="0000000000",vehicleType="MOTORBIKE",status="APPROVED",isOnline=false))
        override suspend fun updateProfile(authorization:String,request:vn.hutech.foodexpress.driver.data.profile.DriverProfileUpdate):retrofit2.Response<vn.hutech.foodexpress.driver.data.profile.DriverProfile> = error("No vehicle updates")
    },authRepository)
    private val client = okhttp3.OkHttpClient.Builder().retryOnConnectionFailure(false).build()
    private val accountRetrofit=retrofit2.Retrofit.Builder().baseUrl("http://127.0.0.1:${server.localPort}/api/")
        .client(client).addConverterFactory(Class.forName("retrofit2.converter.gson.GsonConverterFactory")
            .getMethod("create").invoke(null) as retrofit2.Converter.Factory).build()
    lateinit var auth: vn.hutech.foodexpress.driver.ui.auth.DriverAuthViewModel
    lateinit var profile: vn.hutech.foodexpress.driver.ui.profile.DriverProfileViewModel
    lateinit var orders: DriverCurrentOrderViewModel
    lateinit var details: DriverOrderDetailsViewModel
    lateinit var dashboard: vn.hutech.foodexpress.driver.ui.dashboard.DriverDashboardViewModel
    private val listener=thread(name="qa36-account-fixture",isDaemon=true) {
        while(running.get()) {
            val socket=try { server.accept() }catch(_:Exception){break}; sockets.add(socket)
            workers.add(thread(isDaemon=true) { try { respond(socket) }finally {sockets.remove(socket);socket.close()} })
        }
    }
    fun seed(main: vn.hutech.foodexpress.driver.MainActivity) {
        fun put(model:androidx.lifecycle.ViewModel) {
            main.viewModelStore.put("androidx.lifecycle.ViewModelProvider.DefaultKey:"+model.javaClass.canonicalName,model)
        }
        auth=vn.hutech.foodexpress.driver.ui.auth.DriverAuthViewModel(authRepository)
        profile=vn.hutech.foodexpress.driver.ui.profile.DriverProfileViewModel(profiles,
            vn.hutech.foodexpress.driver.data.profile.DriverAccountRepository(accountRetrofit,authRepository))
        val statuses=vn.hutech.foodexpress.driver.data.status.DriverStatusRepository(object:vn.hutech.foodexpress.driver.data.status.DriverStatusApi {
            override suspend fun updateStatus(authorization:String,request:vn.hutech.foodexpress.driver.data.status.DriverStatusRequest):retrofit2.Response<vn.hutech.foodexpress.driver.data.status.DriverStatusResponse> { commands.incrementAndGet();error("No Online/Offline writes") }
        },authRepository)
        val location=vn.hutech.foodexpress.driver.data.location.DriverLocationRepository(object:vn.hutech.foodexpress.driver.data.location.DriverLocationApi {
            override suspend fun recordLocation(authorization:String,request:vn.hutech.foodexpress.driver.data.location.DriverLocationRequest):retrofit2.Response<vn.hutech.foodexpress.driver.data.location.DriverLocationResponse> {commands.incrementAndGet();error("No GPS writes")}
        },authRepository)
        dashboard=vn.hutech.foodexpress.driver.ui.dashboard.DriverDashboardViewModel(profiles,statuses,location,
            vn.hutech.foodexpress.driver.data.location.DriverForegroundLocationSource(app))
        val offers=vn.hutech.foodexpress.driver.ui.offer.DriverOffersViewModel(object:vn.hutech.foodexpress.driver.data.offer.DriverOffersSource {
            override suspend fun load()=vn.hutech.foodexpress.driver.data.offer.OffersResult.Loaded(emptyList(),orderFixture.now,android.os.SystemClock.elapsedRealtime())
            override suspend fun decide(action:vn.hutech.foodexpress.driver.data.offer.OfferAction,offerId:Long,orderId:Long):vn.hutech.foodexpress.driver.data.offer.OfferActionResult {commands.incrementAndGet();error("No offer writes")}
        },vn.hutech.foodexpress.driver.data.offer.OfferMonotonicClock {android.os.SystemClock.elapsedRealtime()},androidx.lifecycle.SavedStateHandle())
        orders=DriverCurrentOrderViewModel(object:DriverCurrentOrderSource {
            override suspend fun load():CurrentOrderResult = if(readFailure) CurrentOrderResult.Failed("Fixture read failure") else CurrentOrderResult.Loaded(current,orderFixture.now)
            override suspend fun changeStatus(orderId:Long,target:String):DriverDeliveryResult {
                commands.incrementAndGet(); return DriverDeliveryResult.Uncertain("Fixture write unresolved")
            }
        })
        details=DriverOrderDetailsViewModel { OrderDetailsResult.Loaded(orderFixture.details(orderFixture.cases.first()).copy(status=current?.status?:"DELIVERING")) }
        listOf(auth,profile,dashboard,offers,orders,details).forEach(::put)
    }
    private fun respond(socket:Socket) {
        socket.soTimeout=10000
        val stream=socket.getInputStream().buffered()
        fun line():String {
            val b=java.io.ByteArrayOutputStream()
            while(true) {val c=stream.read();if(c<0||c==10)break;if(c!=13)b.write(c);check(b.size()<8192)}
            return b.toString("US-ASCII")
        }
        val request=line().split(" ");val method=request.first();val path=request.getOrNull(1).orEmpty()
        var length=0L
        while(true){val h=line();if(h.isEmpty())break;if(h.startsWith("Content-Length:",true))length=h.substringAfter(':').trim().toLong()}
        check(length<=3*1024*1024)
        val buffer=ByteArray(8192);var remaining=length
        while(remaining>0){val n=stream.read(buffer,0,minOf(remaining,buffer.size.toLong()).toInt());check(n>0);remaining-=n}
        calls.add("$method $path")
        var status=200;var mime="application/json";var data=ByteArray(0)
        when("$method $path") {
            "GET /api/driver/profile/edit-permission" -> data="{\"allowed\":true}".toByteArray()
            "GET /api/driver/profile/performance" -> data="{\"deliveredCount\":0}".toByteArray()
            "GET /api/driver/profile/avatar" -> data=(if(avatar==null) "{}" else "{\"avatarUrl\":\"/api/driver/profile/avatar/${"a".repeat(32)}.jpg\"}").toByteArray()
            "GET /api/driver/profile/avatar/${"a".repeat(32)}.jpg" -> {mime="image/jpeg";data=avatar?:ByteArray(0)}
            "POST /api/driver/profile/avatar" -> {avatar=assets.assets.open("prompt36/food/photo-landscape.jpg").use{it.readBytes()};data="{}".toByteArray()}
            "DELETE /api/driver/profile/avatar" -> {avatar=null;status=204}
            else -> status=404
        }
        val h="HTTP/1.1 $status QA\r\nContent-Type: $mime\r\nContent-Length: ${data.size}\r\nConnection: close\r\n\r\n"
        val emitted=if(truncateAvatarStream&&mime=="image/jpeg")data.copyOf(data.size/2) else data
        socket.getOutputStream().apply {write(h.toByteArray());write(emitted);flush()}
    }
    override fun close() {
        running.set(false);server.close();sockets.forEach {runCatching{it.close()}};listener.join(1000)
        workers.forEach{it.join(1000)};client.dispatcher.executorService.shutdown();client.connectionPool.evictAll();sessions.clear()
    }
}
