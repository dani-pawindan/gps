package com.origin.gpstracker

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import org.osmdroid.config.Configuration
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

class MainActivity : AppCompatActivity() {
    private lateinit var map: MapView
    private lateinit var status: TextView
    private lateinit var emailInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var authPanel: LinearLayout
    private lateinit var appPanel: LinearLayout
    private var devicesListener: ValueEventListener? = null
    private var devicesRef: DatabaseReference? = null
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseDatabase.getInstance().reference }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Configuration.getInstance().userAgentValue = packageName
        buildUi()
        showAuthState()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(16,16,16,16) }
        status = TextView(this).apply { text = "ORIGIN GPS TRACKER"; textSize = 16f }
        authPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        emailInput = EditText(this).apply { hint = "Email"; inputType = 33 }
        passwordInput = EditText(this).apply { hint = "Password (minimal 6 karakter)"; inputType = 129 }
        val login = Button(this).apply { text = "Masuk" }
        val register = Button(this).apply { text = "Buat akun" }
        authPanel.addView(emailInput); authPanel.addView(passwordInput); authPanel.addView(login); authPanel.addView(register)

        appPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val start = Button(this).apply { text = "Aktifkan berbagi lokasi HP ini" }
        val stop = Button(this).apply { text = "Hentikan berbagi lokasi" }
        val refresh = Button(this).apply { text = "Muat ulang perangkat" }
        val logout = Button(this).apply { text = "Keluar akun" }
        map = MapView(this).apply { setMultiTouchControls(true); controller.setZoom(14.0); controller.setCenter(GeoPoint(-6.2,106.816666)) }
        appPanel.addView(start); appPanel.addView(stop); appPanel.addView(refresh); appPanel.addView(logout)
        root.addView(status); root.addView(authPanel); root.addView(appPanel, LinearLayout.LayoutParams(-1,0,1f))
        appPanel.addView(map, LinearLayout.LayoutParams(-1,0,1f))
        setContentView(root)

        login.setOnClickListener { signIn() }
        register.setOnClickListener { createAccount() }
        start.setOnClickListener { startSharing() }
        stop.setOnClickListener {
            stopService(Intent(this, LocationShareService::class.java))
            status.text = "Berbagi lokasi dihentikan pada HP ini."
        }
        refresh.setOnClickListener { attachDevicesListener() }
        logout.setOnClickListener {
            stopService(Intent(this, LocationShareService::class.java))
            detachDevicesListener()
            auth.signOut()
            showAuthState()
        }
    }

    private fun signIn() {
        val email = emailInput.text.toString().trim()
        val password = passwordInput.text.toString()
        if (email.isBlank() || password.isBlank()) { status.text = "Isi email dan password."; return }
        auth.signInWithEmailAndPassword(email,password).addOnSuccessListener {
            showAuthState()
        }.addOnFailureListener { status.text = "Login gagal: ${it.localizedMessage}" }
    }

    private fun createAccount() {
        val email = emailInput.text.toString().trim()
        val password = passwordInput.text.toString()
        if (email.isBlank() || password.length < 6) { status.text = "Isi email dan password minimal 6 karakter."; return }
        auth.createUserWithEmailAndPassword(email,password).addOnSuccessListener {
            showAuthState()
        }.addOnFailureListener { status.text = "Pendaftaran gagal: ${it.localizedMessage}" }
    }

    private fun showAuthState() {
        val signedIn = auth.currentUser != null
        authPanel.visibility = if (signedIn) android.view.View.GONE else android.view.View.VISIBLE
        appPanel.visibility = if (signedIn) android.view.View.VISIBLE else android.view.View.GONE
        status.text = if (signedIn) "Login: ${auth.currentUser?.email}" else "Masuk atau buat akun ORIGIN."
        if (signedIn) attachDevicesListener() else detachDevicesListener()
    }

    private fun startSharing() {
        if (auth.currentUser == null) { status.text = "Login terlebih dahulu."; return }
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) {
            val permissions = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= 33) permissions.add(Manifest.permission.POST_NOTIFICATIONS)
            ActivityCompat.requestPermissions(this, permissions.toTypedArray(), 41)
            status.text = "Berikan izin lokasi, lalu tekan tombol lagi."
            return
        }
        val i = Intent(this, LocationShareService::class.java)
        ContextCompat.startForegroundService(this,i)
        status.text = "Berbagi lokasi aktif untuk akun ini."
    }

    private fun attachDevicesListener() {
        val uid = auth.currentUser?.uid ?: return
        detachDevicesListener()
        devicesRef = db.child("users").child(uid).child("devices")
        devicesListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                map.overlays.clear()
                var first: GeoPoint? = null
                snapshot.children.forEach { item ->
                    val lat = item.child("latitude").getValue(Double::class.java)
                    val lon = item.child("longitude").getValue(Double::class.java)
                    val name = item.child("deviceName").getValue(String::class.java) ?: "Perangkat"
                    val updated = item.child("lastSeen").getValue(Long::class.java) ?: 0L
                    if (lat != null && lon != null) {
                        val p = GeoPoint(lat,lon); if (first == null) first = p
                        map.overlays.add(Marker(map).apply {
                            position = p; title = "$name\nTerakhir update: ${if (updated > 0) java.text.DateFormat.getDateTimeInstance().format(java.util.Date(updated)) else "Tidak diketahui"}"
                            setAnchor(Marker.ANCHOR_CENTER,Marker.ANCHOR_BOTTOM)
                        })
                    }
                }
                first?.let { map.controller.animateTo(it) }
                map.invalidate()
                status.text = "Perangkat terdaftar: ${snapshot.childrenCount} • Sinkronisasi realtime"
            }
            override fun onCancelled(error: DatabaseError) { status.text = "Gagal membaca perangkat: ${error.message}" }
        }
        devicesRef?.addValueEventListener(devicesListener!!)
    }

    private fun detachDevicesListener() {
        if (devicesListener != null) devicesRef?.removeEventListener(devicesListener!!)
        devicesListener = null; devicesRef = null
    }

    override fun onResume() { super.onResume(); if (::map.isInitialized) map.onResume() }
    override fun onPause() { if (::map.isInitialized) map.onPause(); super.onPause() }
    override fun onDestroy() { detachDevicesListener(); super.onDestroy() }
}
