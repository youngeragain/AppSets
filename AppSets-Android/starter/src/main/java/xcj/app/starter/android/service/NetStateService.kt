package xcj.app.starter.android.service

import android.app.Service
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.TrafficStats
import android.os.Binder
import android.os.IBinder
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.CopyOnWriteArrayList

class NetStateService : Service() {
    companion object {
        private const val CHECK_INTERVAL_MS = 1000L
        private const val IDLE_INTERVAL_MS = 500L
    }

    private lateinit var netStateBinder: NetStateBinder
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var checkJob: Job? = null

    @Volatile
    private var paused: Boolean = false

    override fun onBind(intent: Intent?): IBinder {
        return netStateBinder
    }

    override fun onCreate() {
        super.onCreate()
        netStateBinder = NetStateBinder()
    }

    override fun onDestroy() {
        checkJob?.cancel()
        checkJob = null
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return super.onStartCommand(intent, flags, startId)
    }

    fun start() {
        paused = false
        if (checkJob?.isActive == true) {
            return
        }
        checkJob = serviceScope.launch {
            var lastBytes = readTotalBytes() ?: 0L
            while (isActive) {
                if (paused || netStateBinder.isListenersEmpty()) {
                    lastBytes = readTotalBytes() ?: lastBytes
                    delay(IDLE_INTERVAL_MS)
                    continue
                }
                val currentBytes = readTotalBytes()
                if (currentBytes == null) {
                    netStateBinder.onNetSpeed(
                        mapOf(application.applicationInfo to "0KB/s")
                    )
                    delay(CHECK_INTERVAL_MS)
                    continue
                }
                val deltaBytes = (currentBytes - lastBytes).coerceAtLeast(0L)
                val speedKBPerSecond =
                    deltaBytes.toDouble() / (CHECK_INTERVAL_MS / 1000.0) / 1024.0
                netStateBinder.onNetSpeed(
                    mapOf(
                        application.applicationInfo to
                                String.format("%.1fKB/s", speedKBPerSecond)
                    )
                )
                lastBytes = currentBytes
                delay(CHECK_INTERVAL_MS)
            }
        }
    }

    fun pause() {
        paused = true
    }

    private fun readTotalBytes(): Long? {
        val uid = applicationInfo.uid
        val txBytes = TrafficStats.getUidTxBytes(uid)
        val rxBytes = TrafficStats.getUidRxBytes(uid)
        if (txBytes == TrafficStats.UNSUPPORTED.toLong() ||
            rxBytes == TrafficStats.UNSUPPORTED.toLong()
        ) {
            return null
        }
        return txBytes + rxBytes
    }
}

sealed class NetState(val isAvailable: Boolean) {
    class WIFI(available: Boolean) : NetState(available)
    class FourGen(available: Boolean) : NetState(available)
    class ForthGenPlus(available: Boolean) : NetState(available)
    class FifthGen(available: Boolean) : NetState(available)
}

interface OnNetStateCallback{
    fun onStateChanged():NetState
    fun onSpeedCalculated(netSpeedMap:Map<ApplicationInfo,String>)
    fun getLifecycleOwner():LifecycleOwner
}

class NetStateBinder : Binder() {
    private val netStateListeners: MutableList<OnNetStateCallback> = CopyOnWriteArrayList()
    fun isListenersEmpty(): Boolean = netStateListeners.isEmpty()
    fun addNetStateCallback(onNetStateCallback: OnNetStateCallback){
        netStateListeners.add(onNetStateCallback)
    }
    fun removeNetStateCallback(netStateCallback: OnNetStateCallback){
        netStateListeners.remove(netStateCallback)
    }
    fun onNetSpeed(netSpeedMap:Map<ApplicationInfo, String>){
        netStateListeners.forEach {
            val lifecycleOwner = it.getLifecycleOwner()
            if(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)&&
                    lifecycleOwner.lifecycle.currentState!=Lifecycle.State.DESTROYED){
                it.onSpeedCalculated(netSpeedMap)
            }
        }
    }
}