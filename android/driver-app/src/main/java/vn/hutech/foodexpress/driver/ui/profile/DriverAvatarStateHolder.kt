package vn.hutech.foodexpress.driver.ui.profile

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.coroutines.coroutineContext

/** One Activity-owned cache. Neither a route nor a recomposition owns this read. */
data class DriverAvatarState(
    val ownerId: Long? = null,
    val generation: Long = 0,
    val sessionVerified: Boolean = false,
    val bytes: ByteArray? = null,
    val loaded: Boolean = false,
    val loading: Boolean = false,
) {
    fun visibleFor(owner: Long?, authenticated: Boolean): DriverAvatarState =
        if (authenticated && owner != null && ownerId == owner && sessionVerified) this
        else DriverAvatarState(generation = generation)
}

class DriverAvatarStateHolder(
    private val scope: CoroutineScope,
    private val loader: suspend () -> ByteArray?,
) {
    private val mutableState = MutableStateFlow(DriverAvatarState())
    val state = mutableState.asStateFlow()
    private var revision = 0L
    private var request: Deferred<ByteArray?>? = null

    fun activate(owner: Long) {
        require(owner > 0)
        if (state.value.ownerId != owner) {
            endSession()
            mutableState.value = DriverAvatarState(ownerId = owner, generation = state.value.generation,
                sessionVerified = true)
        } else mutableState.value = state.value.copy(sessionVerified = true)
    }

    // CHECKING on resume is not a new login. Hide the image until verification finishes.
    fun pauseVerification() {
        cancelRead()
        mutableState.value = state.value.copy(sessionVerified = false, loading = false)
    }

    // Called at the logout boundary, including logout followed by login as the same owner.
    fun endSession() {
        cancelRead()
        mutableState.value = DriverAvatarState(generation = state.value.generation + 1)
    }

    fun invalidateForMutation() {
        cancelRead()
        mutableState.value = state.value.copy(bytes = null, loaded = false, loading = false)
    }

    private fun cancelRead() {
        revision++
        request?.cancel()
        request = null
    }

    suspend fun read(): ByteArray? {
        val current = state.value
        if (current.ownerId == null || !current.sessionVerified) throw CancellationException("Avatar session unverified")
        if (current.loaded) return current.bytes
        request?.takeIf { it.isActive }?.let { return it.await() }
        val ticket = revision
        val generation = current.generation
        val owner = current.ownerId
        val task = scope.async(start = CoroutineStart.LAZY) {
            try {
                val value = loader()
                coroutineContext.ensureActive()
                if (ticket != revision || generation != state.value.generation || owner != state.value.ownerId ||
                    !state.value.sessionVerified) throw CancellationException("Stale avatar response")
                require(value == null || value.size <= MAX_AVATAR_BYTES) { "Avatar response exceeds cache limit" }
                mutableState.value = state.value.copy(bytes = value, loaded = true, loading = false)
                value
            } finally {
                // A cancelled old read must not clear a newer read's progress.
                if (ticket == revision && generation == state.value.generation && owner == state.value.ownerId)
                    mutableState.value = state.value.copy(loading = false)
            }
        }
        request = task
        mutableState.value = current.copy(loading = true)
        task.start()
        return task.await()
    }

    companion object { const val MAX_AVATAR_BYTES = 2 * 1024 * 1024 }
}
