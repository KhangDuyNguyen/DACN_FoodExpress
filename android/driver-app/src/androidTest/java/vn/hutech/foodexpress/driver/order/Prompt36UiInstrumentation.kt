package vn.hutech.foodexpress.driver.order

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.PixelCopy
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.json.JSONArray
import org.json.JSONObject
import vn.hutech.foodexpress.core.ui.theme.FoodExpressTheme
import vn.hutech.foodexpress.driver.MainActivity
import vn.hutech.foodexpress.driver.data.order.OrderDetailsResult
import vn.hutech.foodexpress.driver.ui.order.*

/** Explicit QA36 permission required. No credentials, real order API, GPS or external intents. */
class Prompt36UiInstrumentation : Instrumentation() {
    private var phase = ""
    private var selected = "all"
    private val packageName = "vn.hutech.foodexpress.driver.week9uiux"
    private val commands = AtomicInteger()
    @Volatile private var fixtureBounds: ComposeRect? = null
    private val captures = JSONArray()

    override fun onCreate(arguments: Bundle?) {
        require(arguments?.getString("qa36Approved") == "true") { "QA36 device authorization required" }
        phase = arguments.getString("phase").orEmpty()
        require(phase in setOf("before", "after", "final"))
        selected = arguments.getString("case") ?: "all"
        require(targetContext.packageName == packageName)
        super.onCreate(arguments); start()
    }

    override fun onStart() {
        if (selected == "real-qa-login") { runApprovedQaLogin(); return }
        var activity: MainActivity? = null
        var fixtures: Prompt36UiFixtures? = null
        val result = JSONObject().put("phase", phase).put("fixtureOnly", true)
            .put("backendE2E", false).put("visualAcceptance", "PENDING_AN")
        try {
            val source = Prompt36UiFixtures(context)
            fixtures = source
            val actualConfig=targetContext.resources.configuration
            val deviceCases=listOf("PENDING_PAYMENT","PLACED","ACCEPTED","PREPARING","READY_FOR_PICKUP","DELIVERING","DELIVERED").map {
                Prompt36UiFixtures.Case("timeline-device-$it",width=actualConfig.screenWidthDp,height=actualConfig.screenHeightDp,
                    font=actualConfig.fontScale,orderStatus=it)
            }
            val cases = if (selected == "timeline") source.timelineCases+deviceCases else
                (source.cases + Prompt36UiFixtures.Case("single-item",count=1)).filter { selected == "all" || it.id == selected }
            require(cases.isNotEmpty() || (phase == "final" && selected == "native-navigation"))
            val main = startActivitySync(Intent(targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
            activity = main
            val version = targetContext.packageManager.getPackageInfo(packageName, 0)
            check(version.longVersionCode in setOf(14L,15L))
            result.put("versionName", version.versionName)
            val folder = File(targetContext.getExternalFilesDir(null), "prompt36/$phase").apply { mkdirs() }
            require(!File(folder, "VISUAL_MANIFEST.json").exists()) { "Retain previous evidence; do not overwrite" }
            for (case in cases) {
                source.begin(case)
                val details = source.details(case)
                val model = DriverOrderDetailsViewModel { OrderDetailsResult.Loaded(details) }
                runOnMainSync {
                    model.bind(OrderDetailsContext(source.owner, source.current.orderId, source.current.status, source.now.toString()))
                    fixtureBounds = null
                    main.setContent {
                        val windowDensity = LocalDensity.current
                        BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFFE9E9ED)), contentAlignment = Alignment.TopCenter) {
                            val density = minOf(maxWidth.value * windowDensity.density / case.width,
                                maxHeight.value * windowDensity.density / case.height)
                            CompositionLocalProvider(LocalDensity provides Density(density, case.font)) {
                                key(case.id) {
                                    Box(Modifier.requiredSize(case.width.dp, case.height.dp)
                                        .onGloballyPositioned { fixtureBounds = it.boundsInWindow() }) {
                                        FoodExpressTheme {
                                            DriverOrderDetailScreen(
                                                DriverCurrentOrderUiState(order = source.current, verified = true, ownerId = source.owner),
                                                source.owner, onBack = {}, onRetry = {},
                                                onDirections = { error("External directions excluded from QA36 fixture") },
                                                onDelivery = { commands.incrementAndGet() }, onRetryDelivery = { commands.incrementAndGet() },
                                                details = model)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                await { fixtureBounds != null && model.state.value.details != null }
                idle()
                capture(main, folder, case, "top")
                val timelineSeen=mutableSetOf<String>()
                fun checkTimeline() {
                  if (case.id.startsWith("timeline-")) {
                    val labels=listOf("Chuẩn bị","Sẵn sàng","Đang giao","Hoàn thành")
                    val values=nodes().filter { it.isVisibleToUser && it.text?.toString() in labels }.distinctBy { it.text.toString() }
                    val rectangles=values.associate { node -> node.text.toString() to Rect().also {node.getBoundsInScreen(it)} }
                    rectangles.values.toList().forEachIndexed {i,a -> rectangles.values.toList().drop(i+1).forEach {b ->check(!Rect.intersects(a,b)){"Timeline overlap"}} }
                    val step=when(case.orderStatus){"PLACED","PREPARING"->0;"READY_FOR_PICKUP"->1;"DELIVERING"->2;"DELIVERED"->3;else->-1}
                    values.forEach {node ->
                        val index=labels.indexOf(node.text.toString())
                        val expected=when {index<step||case.orderStatus=="DELIVERED"->"Đã hoàn thành";index==step->"Hiện tại";else->"Chưa hoàn thành"}
                        check(node.stateDescription?.toString()==expected) {"Wrong progress state"}
                        val bounds=rectangles.getValue(node.text.toString())
                        check(bounds.left>=checkNotNull(fixtureBounds).left-1&&bounds.right<=checkNotNull(fixtureBounds).right+1)
                        val pxPerDp=checkNotNull(fixtureBounds).width/case.width
                        check(bounds.height()<=20f*case.font*pxPerDp+4) { "Timeline caption wrapped unexpectedly" }
                        timelineSeen.add(node.text.toString())
                    }
                  }
                }
                checkTimeline()
                // Capture the complete real production screen scroll sequence; no screen replica.
                var scrollStep = 0
                while (scrollStep < 64) {
                    val scroll = nodes().firstOrNull { it.isVisibleToUser && it.isScrollable }
                    if (scroll == null || !scroll.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) break
                    idle()
                    scrollStep++
                    capture(main, folder, case, "scroll-$scrollStep")
                    checkTimeline()
                }
                check(scrollStep < 64) { "Viewport did not reach end; full scroll coverage incomplete" }
                if(case.id.startsWith("timeline-")) {
                    check(timelineSeen==setOf("Chuẩn bị","Sẵn sàng","Đang giao","Hoàn thành")) {"Missing timeline step across scroll"}
                    result.put("timelineCasesChecked",result.optInt("timelineCasesChecked")+1)
                }
                if (case.slow) {
                    check(source.slowStarted.await(10, TimeUnit.SECONDS)) { "Slow image was never requested" }
                    // Coil exposes image semantics on success; its loading slot has a text node instead.
                    // Measure the centered placeholder against the loaded frame, plus sibling anchors.
                    val before = placeholderCenters()
                    val anchorsBefore = itemAnchors()
                    capture(main, folder, case, "loading")
                    source.releaseSlow()
                    check(source.slowCompleted.await(10, TimeUnit.SECONDS))
                    await { visibleImages().size == before.size && before.isNotEmpty() }
                    idle()
                    val after = visibleImages()
                    val anchorsAfter = itemAnchors()
                    capture(main, folder, case, "loaded")
                    result.put("loadingGeometry", JSONObject()
                        .put("placeholderCenters", JSONArray(before.map { "${it.first},${it.second}" }))
                        .put("loadedFrames", JSONArray(after.map { it.flattenToString() }))
                        .put("textAnchorsBefore", JSONArray(anchorsBefore))
                        .put("textAnchorsAfter", JSONArray(anchorsAfter)))
                    check(anchorsBefore == anchorsAfter && anchorsBefore.isNotEmpty()) { "Item text shifted on image load" }
                    val density = checkNotNull(fixtureBounds).width / case.width
                    val expectedSize = (if (phase == "before") 56 else 64) * density
                    check(before.size == after.size && before.isNotEmpty()) { "Missing visible thumbnail coverage" }
                    before.zip(after).forEach { (center, frame) ->
                        check(kotlin.math.abs(center.first - frame.exactCenterX()) <= 2f &&
                            kotlin.math.abs(center.second - frame.exactCenterY()) <= 2f) { "Thumbnail center moved on load" }
                        check(kotlin.math.abs(frame.width() - expectedSize) <= 2f &&
                            kotlin.math.abs(frame.height() - expectedSize) <= 2f) { "Unexpected loaded thumbnail dimensions" }
                    }
                }
                runOnMainSync { model.bind(null) }
                check(commands.get() == 0) { "Fixture invoked an order command" }
            }
            check(source.requests.none { it.authorizationPresent }) { "Image request carried Authorization" }
            if (phase == "final" && selected != "timeline") runNavigationRegression(main, folder, source, result)
            result.put("captureStatus", "PASS").put("caseCount", cases.size).put("captures", captures)
                .put("protectedCommandCount", commands.get()).put("images", JSONArray().apply {
                    source.requests.forEach { put(JSONObject().put("path", it.path).put("status", it.status)
                        .put("authorizationPresent", it.authorizationPresent)) }
                })
            File(folder, "VISUAL_MANIFEST.json").writeText(result.toString(2), Charsets.UTF_8)
            finish(Activity.RESULT_OK, Bundle().apply { putString("stream", "QA36 capture complete; visual acceptance PENDING_AN; no real Backend writes.\n") })
        } catch (error: Throwable) {
            result.put("captureStatus", "FAIL").put("exceptionClass", error.javaClass.simpleName)
                .put("captures", captures).put("protectedCommandCount", commands.get())
            File(targetContext.getExternalFilesDir(null), "prompt36/$phase").apply { mkdirs() }
                .resolve("CAPTURE_FAILURE.json").writeText(result.toString(2), Charsets.UTF_8)
            finish(Activity.RESULT_CANCELED, Bundle().apply { putString("stream", "QA36 FAIL ${error.javaClass.simpleName}: ${error.message}\n") })
        } finally {
            fixtures?.close()
            runOnMainSync { activity?.setContent { Text("QA36 fixture đã kết thúc") }; activity?.finish() }
        }
    }

    private fun nodes(): List<AccessibilityNodeInfo> {
        if (android.os.Build.VERSION.SDK_INT >= 34) uiAutomation.clearCache()
        val root = checkNotNull(uiAutomation.rootInActiveWindow)
        check(root.packageName?.toString() == packageName) { "Foreground outside QA36: stop" }
        val result = mutableListOf<AccessibilityNodeInfo>()
        fun visit(node: AccessibilityNodeInfo) {
            result.add(node)
            for (index in 0 until node.childCount) node.getChild(index)?.let(::visit)
        }
        visit(root); return result
    }

    /** Explicit owner approval for this session only. Never dumps fields, credentials or screenshots. */
    private fun runApprovedQaLogin() {
        val oneUse=File(targetContext.cacheDir,"qa36-login-once.json")
        var identifier="";var password=""
        try {
            require(oneUse.isFile)
            val credentials=JSONObject(oneUse.readText(Charsets.UTF_8))
            identifier=credentials.getString("identifier");password=credentials.getString("password")
            check(oneUse.delete())
            startActivitySync(Intent(targetContext,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            fun tap(label:String):Boolean {
                var node=nodes().firstOrNull{!it.isEditable&&!it.isPassword&&it.text?.toString()==label&&it.isVisibleToUser}?:return false
                while(!node.isClickable)node=node.parent?:return false
                return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            val until=SystemClock.elapsedRealtime()+30000
            while(SystemClock.elapsedRealtime()<until&&nodes().count{it.isEditable}<2){
                // Only app-owned onboarding actions, never Android permission/settings dialogs.
                tap(targetContext.getString(vn.hutech.foodexpress.driver.R.string.permission_later))
                tap("Bỏ qua");SystemClock.sleep(250)
            }
            val fields=nodes().filter{it.isEditable&&it.isVisibleToUser}
            check(fields.size==2)
            check(fields[0].performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,Bundle().apply{
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,identifier)
            }))
            check(fields[1].performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,Bundle().apply{
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,password)
            }))
            identifier="";password=""
            check(tap("Đăng nhập"))
            await{nodes().any{!it.isEditable&&it.text?.toString()=="Xin chào,"}}
            File(targetContext.getExternalFilesDir(null),"prompt36/COLD_LOGIN_RESULT.json").writeText(
                JSONObject().put("status","PASS").put("scope","NATIVE_UI_REAL_QA_BACKEND")
                    .put("credentialLogging",false).put("clearData",false).toString(),Charsets.UTF_8)
            finish(Activity.RESULT_OK,Bundle().apply{putString("stream","QA36 real QA cold login PASS; credentials withheld.\n")})
        } catch (_:Throwable) {
            finish(Activity.RESULT_CANCELED,Bundle().apply{putString("stream","QA36 cold login not confirmed; no field dump or credential output.\n")})
        } finally {identifier="";password="";oneUse.delete()}
        // Leave real QA36 on Home; do not finish/recreate it while handing control to An.
    }

    private fun runNavigationRegression(main: MainActivity, folder: File, images: Prompt36UiFixtures, report: JSONObject) {
        var activeActivity=main
        val tests=JSONArray();report.put("nativeNavigationTests",tests)
        val fixture=Prompt36NavigationFixture(targetContext,context,images)
        fun test(name:String, action:()->Unit) {
            try {action();tests.put(JSONObject().put("name",name).put("status","PASS"))}
            catch(e:Throwable) {
                tests.put(JSONObject().put("name",name).put("status","FAIL").put("exceptionClass",e.javaClass.simpleName))
                report.put("nativeFailureState",JSONObject().put("authPhase",fixture.auth.state.value.phase.name)
                    .put("owner",fixture.orders.state.value.ownerId).put("verified",fixture.orders.state.value.verified)
                    .put("orderStatus",fixture.orders.state.value.order?.status).put("read",fixture.orders.state.value.readOutcome.name)
                    .put("detailBound",fixture.details.state.value.context!=null).put("detailLoaded",fixture.details.state.value.details!=null)
                    .put("detailBlocked",fixture.details.state.value.blockedCode)
                    .put("avatarOwner",fixture.profile.avatar.value.ownerId).put("avatarVerified",fixture.profile.avatar.value.sessionVerified)
                    .put("avatarLoaded",fixture.profile.avatar.value.loaded).put("avatarLoading",fixture.profile.avatar.value.loading)
                    .put("avatarGets",fixture.avatarGets).put("profileLoaded",fixture.profile.state.value.profile!=null)
                    .put("visibleFixtureTexts",JSONArray(runCatching {nodes().filter{it.isVisibleToUser}.mapNotNull{it.text?.toString()}.take(70)}.getOrDefault(emptyList()))))
                runCatching {capture(main,folder,Prompt36UiFixtures.Case("native-failure"),"view")}
                throw e
            }
        }
        fun text(value:String)=runCatching{nodes().any{it.isVisibleToUser && it.text?.toString()==value}}.getOrDefault(false)
        fun description(value:String)=runCatching{nodes().any{it.isVisibleToUser && it.contentDescription?.toString()==value}}.getOrDefault(false)
        // Fixed Home header stays visible when its saved scroll position hides the greeting.
        fun home()=text("Food Express")&&text("Tài xế")
        fun verifiedHome()=home()&&fixture.orders.state.value.ownerId==fixture.user.id&&fixture.orders.state.value.verified&&
            fixture.auth.state.value.phase==vn.hutech.foodexpress.driver.ui.auth.DriverAuthPhase.AUTHENTICATED&&
            fixture.profile.avatar.value.ownerId==fixture.user.id&&fixture.profile.avatar.value.sessionVerified
        fun signedOut()=fixture.auth.state.value.phase==vn.hutech.foodexpress.driver.ui.auth.DriverAuthPhase.SIGNED_OUT&&
            text("Đăng nhập")&&!home()&&!text("Hồ sơ tài xế")&&fixture.profile.avatar.value.ownerId==null
        fun tap(label:String) {
            repeat(30) {
                val node=nodes().firstOrNull{it.isVisibleToUser && (it.text?.toString()==label || it.contentDescription?.toString()==label)}
                if(node!=null){var target:AccessibilityNodeInfo?=node;while(target!=null&&!target.isClickable)target=target.parent
                    check(target?.performAction(AccessibilityNodeInfo.ACTION_CLICK)==true);idle();return}
                nodes().firstOrNull{it.isVisibleToUser&&it.isScrollable}?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);idle()
            };error("QA36 navigation target not visible: $label")
        }
        fun shot(id:String) { idle();capture(main,folder,Prompt36UiFixtures.Case("native-$id"),"view") }
        try {
            runOnMainSync {main.setContent {Text("QA36 Navigation fixture preparation")}}
            test("Activity owner uses Hilt factory before fixture injection") {
                runOnMainSync {
                    check(main.defaultViewModelProviderFactory.javaClass.name=="dagger.hilt.android.internal.lifecycle.HiltViewModelFactory")
                    val model=androidx.lifecycle.ViewModelProvider(main)[vn.hutech.foodexpress.driver.ui.profile.DriverProfileViewModel::class.java]
                    check(androidx.lifecycle.ViewModelProvider(main)[vn.hutech.foodexpress.driver.ui.profile.DriverProfileViewModel::class.java]===model)
                }
            }
            // This isolated repository never reads/writes the app's real session store or sends real credentials.
            check(kotlinx.coroutines.runBlocking {fixture.authRepository.login("independent-fixture","not-a-real-password",false)} is vn.hutech.foodexpress.driver.data.auth.DriverAuthResult.Authenticated)
            runOnMainSync {
                fixture.seed(main)
                main.setContent {Box(Modifier.fillMaxSize().onGloballyPositioned {fixtureBounds=it.boundsInWindow()}) {
                    FoodExpressTheme {vn.hutech.foodexpress.driver.navigation.DriverAppNavigation()}
                }}
            }
            test("Production Navigation reaches Home with Activity-owned Avatar and one read") {
                await{verifiedHome()&&fixture.profile.avatar.value.loaded};idle()
                check(description("Ảnh đại diện") && fixture.avatarGets==1);shot("avatar-home")
            }
            test("Home to Profile uses same owner/image/cache without extra read") {
                tap("Hồ sơ");await{text("Hồ sơ tài xế")&&fixture.profile.state.value.performance!=null}
                check(description("Ảnh đại diện")&&fixture.avatarGets==1);shot("avatar-profile")
            }
            test("Fixture replace uses existing multipart repository and refreshes shared Avatar") {
                val old=fixture.profile.avatar.value.bytes
                val file=File(targetContext.cacheDir,"prompt36-upload-fixture.jpg")
                context.assets.open("prompt36/food/photo-landscape.jpg").use {input->file.outputStream().use{input.copyTo(it)}}
                runOnMainSync {fixture.profile.upload(file)}
                await{fixture.profile.avatar.value.loaded&&!fixture.profile.state.value.saving&&fixture.avatarGets==2}
                check(fixture.profile.avatar.value.bytes!=null && !fixture.profile.avatar.value.bytes!!.contentEquals(checkNotNull(old)))
                check(description("Ảnh đại diện") && !file.exists())
            }
            test("Returning Home after replace shows shared Avatar with no extra GET") {
                tap("Quay lại");await{home()};check(description("Ảnh đại diện")&&fixture.avatarGets==2)
            }
            test("Fixture delete clears Profile image and Home fallback without polling") {
                tap("Hồ sơ");await{text("Hồ sơ tài xế")&&fixture.profile.state.value.editAllowed}
                runOnMainSync {fixture.profile.deleteAvatar()}
                await{fixture.profile.avatar.value.loaded&&fixture.profile.avatar.value.bytes==null&&!fixture.profile.state.value.saving}
                check(description("Ảnh đại diện mặc định"));tap("Quay lại");await{home()}
                check(description("Ảnh đại diện mặc định")&&fixture.avatarGets==3);shot("avatar-deleted-home")
            }
            var oldGeneration=fixture.profile.avatar.value.generation
            test("Logout through production Navigation hides old Avatar and session") {
                tap("Hồ sơ");await{text("Hồ sơ tài xế")};tap("Đăng xuất")
                await{signedOut()}
                check(fixture.profile.avatar.value.bytes==null && fixture.profile.avatar.value.ownerId==null)
            }
            test("Same-owner fixture login gets a new generation and fresh image") {
                fixture.avatar=context.assets.open("prompt36/food/photo-square.jpg").use{it.readBytes()}
                runOnMainSync {fixture.auth.login("independent-fixture","not-a-real-password",false)}
                await{verifiedHome()&&fixture.profile.avatar.value.loaded}
                check(fixture.profile.avatar.value.generation>oldGeneration && fixture.avatarGets==4 && description("Ảnh đại diện"))
            }
            test("Truncated Avatar stream falls back without crash and Profile retry recovers") {
                tap("Hồ sơ");await{text("Hồ sơ tài xế")};tap("Đăng xuất")
                await{signedOut()}
                fixture.truncateAvatarStream=true
                runOnMainSync{fixture.auth.login("independent-fixture","not-a-real-password",false)}
                report.put("nativeStep","truncated-stream-login")
                await{verifiedHome()&&!fixture.profile.avatar.value.loading&&fixture.avatarGets==5}
                check(!fixture.profile.avatar.value.loaded&&description("Ảnh đại diện mặc định"))
                fixture.truncateAvatarStream=false;tap("Hồ sơ")
                report.put("nativeStep","truncated-stream-profile-retry")
                await{text("Hồ sơ tài xế")&&fixture.profile.avatar.value.loaded&&fixture.profile.state.value.performance!=null}
                check(description("Ảnh đại diện")&&fixture.avatarGets==6)
                tap("Quay lại");await{home()}
            }
            test("Account switch through logout/login cannot retain previous Avatar") {
                tap("Hồ sơ");await{text("Hồ sơ tài xế")};tap("Đăng xuất")
                await{signedOut()}
                fixture.user=fixture.user.copy(id=990037,fullName="Tài xế fixture thứ hai");fixture.avatar=null
                runOnMainSync {fixture.auth.login("independent-fixture","not-a-real-password",false)}
                await{verifiedHome()&&fixture.profile.avatar.value.loaded}
                check(fixture.profile.avatar.value.ownerId==990037L&&fixture.profile.avatar.value.bytes==null&&description("Ảnh đại diện mặc định"))
            }
            test("Production Navigation opens/closes/reopens Details, binds same Activity VM") {
                fixture.current=images.current;runOnMainSync {fixture.orders.refresh()}
                await{fixture.orders.state.value.verified&&fixture.orders.state.value.order!=null};idle()
                repeat(2) {
                    report.put("nativeStep","details-open-$it")
                    tap("Xem chi tiết đơn hàng");await{text("Chi tiết đơn hàng")&&fixture.details.state.value.details!=null}
                    runOnMainSync {check(androidx.lifecycle.ViewModelProvider(main)[DriverOrderDetailsViewModel::class.java]===fixture.details)}
                    report.put("nativeStep","details-back-$it")
                    tap("Quay lại Trang chủ");await{home()&&fixture.details.state.value.context==null}
                }
            }
            test("Read failure is presented separately and does not authorize writes") {
                fixture.readFailure=true;runOnMainSync {fixture.orders.refresh()}
                await{fixture.orders.state.value.readOutcome==DriverOrderReadOutcome.FAILED}
                check(!fixture.orders.state.value.verified&&fixture.commands.get()==0)
            }
            test("Read success with uncertain write keeps guard/pending, no automatic replay") {
                fixture.readFailure=false;fixture.current=images.current.copy(status="READY_FOR_PICKUP")
                runOnMainSync {fixture.orders.refresh()};await{fixture.orders.state.value.verified}
                runOnMainSync {fixture.orders.changeDeliveryStatus("DELIVERING")}
                await{fixture.orders.state.value.readOutcome==DriverOrderReadOutcome.SUCCESS&&fixture.orders.state.value.deliveryPending!=null}
                check(!fixture.orders.state.value.verified&&fixture.commands.get()==1)
                repeat(3){runOnMainSync{fixture.orders.refresh()};await{!fixture.orders.state.value.loading}}
                check(fixture.commands.get()==1 && fixture.orders.state.value.presentation()!!.kind==DriverOrderNoticeKind.PENDING_WRITE)
                idle();shot("pending-read-success")
            }
            test("Server reconciliation clears pending through existing rules, no replay") {
                fixture.current=images.current;runOnMainSync{fixture.orders.refresh()}
                await{fixture.orders.state.value.verified&&fixture.orders.state.value.deliveryPending==null}
                check(fixture.commands.get()==1)
            }
            test("Activity recreation retains Activity-owned VMs and re-verifies without duplicate Avatar GET/write") {
                val count=fixture.avatarGets;val generation=fixture.profile.avatar.value.generation
                val monitor=addMonitor(MainActivity::class.java.name,null,false)
                try {
                    runOnMainSync {main.recreate()}
                    activeActivity=checkNotNull(waitForMonitorWithTimeout(monitor,20000)) as MainActivity
                    check(activeActivity!==main)
                    await{fixture.auth.state.value.phase==vn.hutech.foodexpress.driver.ui.auth.DriverAuthPhase.AUTHENTICATED&&fixture.orders.state.value.verified&&home()}
                    runOnMainSync {
                        check(androidx.lifecycle.ViewModelProvider(activeActivity)[vn.hutech.foodexpress.driver.ui.profile.DriverProfileViewModel::class.java]===fixture.profile)
                        check(androidx.lifecycle.ViewModelProvider(activeActivity)[DriverOrderDetailsViewModel::class.java]===fixture.details)
                    }
                } finally {removeMonitor(monitor)}
                check(fixture.avatarGets==count&&fixture.profile.avatar.value.generation==generation&&fixture.commands.get()==1)
            }
            report.put("nativeFixtureAccountRequests",JSONArray(fixture.calls)).put("nativeFixtureOrderCommands",fixture.commands.get())
                .put("realBackendCommands",0).put("nativeNavigationStatus","PASS")
        } finally {
            File(folder,"NATIVE_NAVIGATION_RESULTS.json").writeText(report.toString(2),Charsets.UTF_8)
            runOnMainSync {activeActivity.setContent {Text("QA36 native fixture complete")};fixture.orders.clear();fixture.profile.endAvatarSession();if(activeActivity!==main)activeActivity.finish()}
            fixture.close()
        }
    }

    private fun visibleImages(): List<Rect> = nodes().filter {
        it.isVisibleToUser && it.contentDescription?.toString() in setOf("Ảnh minh họa món", "Ảnh món ăn")
    }.map { node -> Rect().also { node.getBoundsInScreen(it) } }.distinctBy { it.flattenToString() }.sortedBy { it.top }

    private fun placeholderCenters(): List<Pair<Float, Float>> = nodes().filter {
        it.isVisibleToUser && (it.text?.toString() == "Món ăn" ||
            it.contentDescription?.toString() == "Ảnh món ăn mặc định")
    }.map { node -> Rect().also { node.getBoundsInScreen(it) } }.sortedBy { it.top }
        .map { it.exactCenterX() to it.exactCenterY() }

    private fun itemAnchors(): List<String> = nodes().filter {
        it.isVisibleToUser && it.text?.toString()?.startsWith("Món ăn QA") == true
    }.map { node -> node.text.toString() + ":" + Rect().also { node.getBoundsInScreen(it) }.flattenToString() }.sorted()

    private fun idle() { runCatching { uiAutomation.waitForIdle(120, 1500) }; waitForIdleSync() }
    private fun await(condition: () -> Boolean) {
        val until = SystemClock.elapsedRealtime() + 15000
        while (SystemClock.elapsedRealtime() < until) { if (condition()) return; SystemClock.sleep(50) }
        error("QA36 fixture readiness timeout")
    }

    private fun capture(main: MainActivity, folder: File, case: Prompt36UiFixtures.Case, scroll: String) {
        nodes() // Refuse to capture any other application/window.
        val box = checkNotNull(fixtureBounds)
        val rect = Rect(box.left.toInt(), box.top.toInt(), box.right.toInt(), box.bottom.toInt())
        check(rect.width() > 0 && rect.height() > 0)
        val bitmap = Bitmap.createBitmap(rect.width(), rect.height(), Bitmap.Config.ARGB_8888)
        val latch = CountDownLatch(1)
        var status = -1
        PixelCopy.request(main.window, rect, bitmap, { status = it; latch.countDown() }, Handler(Looper.getMainLooper()))
        check(latch.await(5, TimeUnit.SECONDS) && status == PixelCopy.SUCCESS)
        val file = File(folder, "${case.id}-$scroll.png")
        check(!file.exists())
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }; bitmap.recycle()
        val digest = MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }
        captures.put(JSONObject().put("file", file.name).put("sha256", digest).put("fixture", case.id)
            .put("viewportDp", "${case.width}x${case.height}").put("fontScale", case.font)
            .put("scrollState", scroll).put("windowBoundsPx", rect.flattenToString())
            .put("source", if(case.id.startsWith("native-")) "production DriverAppNavigation with independent fixture" else "production DriverOrderDetailScreen with independent fixture")
            .put("visualResult", "NOT REVIEWED"))
    }
}
