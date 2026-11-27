package xcj.app.starter.android.util

import android.os.Handler
import android.os.Looper
import android.os.Message
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import java.util.Collections
import java.util.IdentityHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Process-local message delivery used by [LocalMessenger].
 *
 * Messages may be posted from any thread, but delivery is always marshalled to
 * the main thread because observers are lifecycle-aware UI/ViewModel callbacks.
 */
class DesignMessageDeliver : Handler.Callback {

    companion object {
        private const val TAG = "DesignMessageDeliver"
    }

    private val mainHandler: Handler by lazy {
        Handler(Looper.getMainLooper(), this)
    }

    // Copy-on-write so re-entrant observe/remove calls during dispatch cannot
    // invalidate the iterator or throw ConcurrentModificationException.
    private val keyedObservers = CopyOnWriteArrayList<KeyedObserver<Any, Any>>()

    // Identity keyed by lifecycle owner. Comparing by hashCode alone can remove
    // or suppress the wrong owner's observers when hash codes collide.
    private val lifecycleObservers = Collections.synchronizedMap(
        IdentityHashMap<LifecycleOwner, LifecycleObserver>()
    )

    override fun handleMessage(message: Message): Boolean {
        val messageWrapper = message.obj as? MessageWrapper<*, *> ?: return true
        val content = messageWrapper.content ?: return true

        keyedObservers.forEach { keyedObserver ->
            if (keyedObserver.key != messageWrapper.key) {
                return@forEach
            }
            if (keyedObserver.lifecycleOwner.lifecycle.currentState == Lifecycle.State.DESTROYED) {
                return@forEach
            }
            try {
                keyedObserver.observer.onChanged(content)
            } catch (throwable: Throwable) {
                // One bad observer must not stop delivery to the remaining
                // observers for the same key.
                PurpleLogger.current.e(
                    TAG,
                    "observer dispatch failed, key:${messageWrapper.key}, " +
                            "owner:${keyedObserver.lifecycleOwner.javaClass.simpleName}",
                    throwable
                )
            }
        }
        return true
    }

    fun <K, V> post(key: K, value: V?, delayed: Long = 0L) {
        val message = Message.obtain().apply {
            obj = MessageWrapper(key, value)
        }
        mainHandler.sendMessageDelayed(message, delayed.coerceAtLeast(0L))
    }

    fun <K, V> observe(
        lifecycleOwner: LifecycleOwner,
        key: K,
        observer: Observer<V>,
    ) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            // Lifecycle registration must happen on the main thread. Marshal
            // instead of silently dropping the observer.
            PurpleLogger.current.w(
                TAG,
                "observe from ${Thread.currentThread().name}, post registration to main"
            )
            mainHandler.post {
                storeKeyedObserver(lifecycleOwner, key, observer)
            }
            return
        }
        storeKeyedObserver(lifecycleOwner, key, observer)
    }

    @Suppress("UNCHECKED_CAST")
    private fun <K, V> storeKeyedObserver(
        lifecycleOwner: LifecycleOwner,
        key: K,
        observer: Observer<V>,
    ) {
        if (lifecycleOwner.lifecycle.currentState == Lifecycle.State.DESTROYED) {
            PurpleLogger.current.w(
                TAG,
                "ignore observe for destroyed owner:${lifecycleOwner.javaClass.simpleName}, key:$key"
            )
            return
        }

        val keyedObserver = KeyedObserver(key, observer, lifecycleOwner)
        keyedObservers.add(keyedObserver as KeyedObserver<Any, Any>)

        if (!lifecycleObservers.containsKey(lifecycleOwner)) {
            createLifecycleObserver(lifecycleOwner)
        }
    }

    private fun createLifecycleObserver(lifecycleOwner: LifecycleOwner) {
        val lifecycleObserver = object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                PurpleLogger.current.d(
                    TAG,
                    "owner destroyed, remove observers for:${owner.javaClass.simpleName}"
                )
                removeKeyedObserver(owner)
                owner.lifecycle.removeObserver(this)
                lifecycleObservers.remove(owner)
            }
        }
        lifecycleObservers[lifecycleOwner] = lifecycleObserver
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
    }

    private fun removeKeyedObserver(source: LifecycleOwner) {
        keyedObservers.removeAll { it.lifecycleOwner === source }
    }
}

data class MessageWrapper<K, V>(
    val key: K,
    val content: V,
    var used: Boolean = false,
)

data class KeyedObserver<K, V>(
    val key: K,
    val observer: Observer<V>,
    val lifecycleOwner: LifecycleOwner,
)
