package com.origin.gpstracker

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

class LocationShareService : Service() {
    private val fused by lazy { LocationServices.getFusedLocationProviderClient(this) }
    private var callback: LocationCallback? = null

    override fun onCreate() {
        super.onCreate()
        val channel = "origin_location"
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(channel,"Berbagi lokasi",NotificationManager.IMPORTANCE_LOW)
            )
        }
        val notification: Notification = if (Build.VERSION.SDK_INT >= 26)
            Notification.Builder(this,channel).setContentTitle("ORIGIN GPS TRACKER").setContentText("Lokasi perangkat sedang dibagikan").setSmallIcon(android.R.drawable.ic_menu_mylocation).build()
        else Notification.Builder(this).setContentTitle("ORIGIN GPS TRACKER").setContentText("Lokasi perangkat sedang dibagikan").setSmallIcon(android.R.drawable.ic_menu_mylocation).build()
        startForeground(1001,notification)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) { stopSelf(); return START_NOT_STICKY }
        val uid = user.uid
        val deviceId = Settings.Secure.getString(contentResolver,Settings.Secure.ANDROID_ID) ?: "device-${Build.MODEL.hashCode()}"
        val deviceRef = FirebaseDatabase.getInstance().reference.child("users").child(uid).child("devices").child(deviceId)
        val request = LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY,15_000L)
            .setMinUpdateIntervalMillis(10_000L).build()
        callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                val payload = mapOf(
                    "deviceId" to deviceId,
                    "deviceName" to (Build.MANUFACTURER + " " + Build.MODEL),
                    "latitude" to loc.latitude,
                    "longitude" to loc.longitude,
                    "accuracy" to loc.accuracy.toDouble(),
                    "battery" to batteryPercent(),
                    "lastSeen" to System.currentTimeMillis(),
                    "lostMode" to false
                )
                deviceRef.setValue(payload)
            }
        }
        try { fused.requestLocationUpdates(request,callback!!,mainLooper) }
        catch (_: SecurityException) { stopSelf() }
        return START_STICKY
    }

    private fun batteryPercent(): Int {
        val battery = registerReceiver(null,android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra("level",-1) ?: -1
        val scale = battery?.getIntExtra("scale",-1) ?: -1
        return if (level >= 0 && scale > 0) (level * 100 / scale) else -1
    }

    override fun onDestroy() { callback?.let { fused.removeLocationUpdates(it) }; super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null
}
