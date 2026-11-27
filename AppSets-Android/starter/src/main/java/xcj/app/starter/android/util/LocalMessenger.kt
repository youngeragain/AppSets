package xcj.app.starter.android.util

import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer

object LocalMessenger {
    private const val TAG = "LocalMessenger"

    val designMessageDeliver by lazy {
        DesignMessageDeliver()
    }

    inline fun <K, V> observe(
        lifecycleOwner: LifecycleOwner,
        key: K,
        crossinline observer: (V) -> Unit
    ) {
        designMessageDeliver.observe(lifecycleOwner, key, Observer<V> {
            observer(it)
        })
    }

    fun <K, V> post(key: K, any: V? = null, delayed: Long = 0L) {
        designMessageDeliver.post(key, any, delayed)
    }

}