package xcj.app.appsets.service

import android.annotation.SuppressLint
import android.app.Service
import android.content.Intent
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Binder
import android.os.IBinder
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.ExecutorService

class LocationService : Service() {
    private var binder: LocationBinder? = null

    private var locationManager: LocationManager? = null


    private var executors: ExecutorService? = null

    private var locationUpdateListener: LocationListener? = null

    @SuppressLint("MissingPermission")
    fun getLastLocation() {
        val locationManager = locationManager ?: return
        val location = locationManager.getProviders(true)
            .mapNotNull { provider ->
                runCatching {
                    locationManager.getLastKnownLocation(provider)
                }.getOrNull()
            }
            .maxByOrNull { it.time }
        if (location == null) {
            val locationUpdateListener = LocationListener {
                binder?.geoLocation?.value = it
            }
            this.locationUpdateListener = locationUpdateListener
            locationManager.requestLocationUpdates(
                LocationManager.NETWORK_PROVIDER,
                1000L,
                0.5F,
                locationUpdateListener
            )
        } else {
            binder?.geoLocation?.value = location
        }
    }

    override fun onBind(intent: Intent?): IBinder? {
        val locationManager = locationManager
        if (locationManager != null) {
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                executors?.execute(::getLastLocation)
            }
        }
        return binder
    }

    override fun onUnbind(intent: Intent?): Boolean {
        return super.onUnbind(intent)
    }

    override fun onRebind(intent: Intent?) {
        super.onRebind(intent)
    }

    @SuppressLint("MissingPermission")
    override fun onCreate() {
        super.onCreate()
        binder = LocationBinder(this)
        initLocationManager()
    }

    fun removeLocationUpdateListener() {
        val locationUpdateListener = locationUpdateListener ?: return
        runCatching {
            locationManager?.removeUpdates(locationUpdateListener)
        }
        this.locationUpdateListener = null
    }

    @SuppressLint("MissingPermission")
    fun initLocationManager() {
        locationManager = getSystemService(LOCATION_SERVICE) as? LocationManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onDestroy() {
        // The LocationManager is a system service: it keeps the listener (and through
        // it this Service) alive until the update is removed.
        removeLocationUpdateListener()
        executors?.shutdown()
        executors = null
        binder = null
        super.onDestroy()
    }

    class LocationBinder(
        private val locationService: LocationService
    ) : Binder() {
        val geoLocation: MutableStateFlow<Location?> = MutableStateFlow(null)
    }
}