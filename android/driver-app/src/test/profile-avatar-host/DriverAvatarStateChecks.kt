import kotlinx.coroutines.*
import vn.hutech.foodexpress.driver.ui.profile.*

fun main() = runBlocking {
    var passed = 0
    suspend fun case(name: String, test: suspend (CoroutineScope) -> Unit) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try { test(scope); println("PASS $name"); passed++ } finally { scope.cancel() }
    }
    case("Unverified owner cannot read") { scope ->
        var calls=0; val h=DriverAvatarStateHolder(scope) { calls++; byteArrayOf(1) }
        try { h.read(); error("read allowed") } catch (_: CancellationException) { }; check(calls==0)
    }
    case("Coalescing and one cache across recompositions/routes") { scope ->
        val gate=CompletableDeferred<ByteArray?>(); var calls=0; val h=DriverAvatarStateHolder(scope) { calls++; gate.await() }; h.activate(1)
        val a=scope.async { h.read() }; val b=scope.async { h.read() }; check(calls==1)
        gate.complete(byteArrayOf(1)); check(a.await()!!.contentEquals(b.await()!!))
        repeat(50) { check(h.read()!![0]==1.toByte()) }; check(calls==1)
    }
    case("No-avatar cached without repeated GET") { scope ->
        var calls=0; val h=DriverAvatarStateHolder(scope) { calls++; null }; h.activate(1)
        repeat(10) { check(h.read()==null) }; check(calls==1 && h.state.value.loaded)
    }
    case("Render boundary rejects wrong owner/unverified session") { scope ->
        val h=DriverAvatarStateHolder(scope) { byteArrayOf(1) }; h.activate(1); h.read()
        check(h.state.value.visibleFor(2,true).bytes==null && h.state.value.visibleFor(1,false).bytes==null)
        check(h.state.value.visibleFor(1,true).bytes!=null)
    }
    case("Same-owner logout/login creates new generation without old image") { scope ->
        var image=byteArrayOf(1); val h=DriverAvatarStateHolder(scope) { image }; h.activate(1); h.read()
        val gen=h.state.value.generation; h.endSession(); h.activate(1)
        check(h.state.value.generation>gen && h.state.value.bytes==null)
        image=byteArrayOf(2); check(h.read()!![0]==2.toByte())
    }
    suspend fun late(scope: CoroutineScope, transition: (DriverAvatarStateHolder)->Unit, fresh: ByteArray?) {
        val gate=CompletableDeferred<ByteArray?>(); var calls=0
        val h=DriverAvatarStateHolder(scope) { if(++calls==1) withContext(NonCancellable) { gate.await() } else fresh }
        h.activate(1); val old=scope.async { h.read() }; transition(h); h.read(); gate.complete(byteArrayOf(1)); old.join()
        check(old.isCancelled && h.state.value.loaded)
        check(if(fresh==null) h.state.value.bytes==null else h.state.value.bytes!!.contentEquals(fresh))
    }
    case("Late noncancellable response rejected after owner switch") { late(it,{h->h.activate(2)},byteArrayOf(2)) }
    case("Late response rejected after logout/login with SAME owner") { late(it,{h->h.endSession();h.activate(1)},byteArrayOf(8)) }
    case("Upload/replace beats earlier read") { late(it,{h->h.invalidateForMutation()},byteArrayOf(3)) }
    case("Delete beats earlier read, preserves null") { late(it,{h->h.invalidateForMutation()},null) }
    case("Resume verification keeps generation/cache without polling") { scope ->
        var calls=0; val h=DriverAvatarStateHolder(scope) { calls++; byteArrayOf(1) }; h.activate(1); h.read()
        val gen=h.state.value.generation; h.pauseVerification(); check(h.state.value.visibleFor(1,true).bytes==null)
        h.activate(1); h.read(); check(h.state.value.generation==gen && calls==1)
    }
    case("Pause cancels unfinished read; new verification reloads") { late(it,{h->h.pauseVerification();h.activate(1)},byteArrayOf(4)) }
    case("Bounded cache rejects oversized response, subsequent retry works") { scope ->
        var large=true; val h=DriverAvatarStateHolder(scope) { if(large) ByteArray(DriverAvatarStateHolder.MAX_AVATAR_BYTES+1) else byteArrayOf(5) }; h.activate(1)
        try { h.read(); error("accepted oversized") } catch (_: IllegalArgumentException) { }
        check(h.state.value.bytes==null && !h.state.value.loading && !h.state.value.loaded)
        large=false; check(h.read()!![0]==5.toByte())
    }
    case("Route cancellation does not cancel Activity-owned shared read") { scope ->
        val gate=CompletableDeferred<ByteArray?>(); var calls=0; val h=DriverAvatarStateHolder(scope) { calls++; gate.await() }; h.activate(1)
        val route=scope.async { h.read() }; route.cancel(); val home=scope.async { h.read() }
        gate.complete(byteArrayOf(7)); check(home.await()!![0]==7.toByte() && calls==1)
    }
    case("Failed image stream never populates cache; retry is possible") { scope ->
        var fail=true;val h=DriverAvatarStateHolder(scope) {if(fail)throw java.io.IOException("Fixture truncated image") else byteArrayOf(9)}
        h.activate(1);try {h.read();error("missing failure")} catch(_:java.io.IOException) { }
        check(!h.state.value.loaded&&!h.state.value.loading&&h.state.value.bytes==null)
        fail=false;check(h.read()!![0]==9.toByte())
    }
    println("RESULT $passed PASS / 0 FAIL (holder fixtures; no Backend/phone acceptance)")
}
