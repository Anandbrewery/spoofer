package com.example.mockloc

import android.location.Location
import android.location.LocationManager
import android.location.provider.ProviderProperties
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.InputType
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var lm: LocationManager
    private lateinit var latInput: EditText
    private lateinit var lngInput: EditText
    private lateinit var status: TextView

    private val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var lat = 0.0
    private var lng = 0.0

    // Re-pushes the location every second so apps keep receiving updates
    private val ticker = object : Runnable {
        override fun run() {
            if (!running) return
            try {
                providers.forEach { pushLocation(it) }
                status.text = "Mocking: $lat, $lng"
                handler.postDelayed(this, 1000)
            } catch (e: SecurityException) {
                running = false
                status.text = "Not allowed. Set this app under Developer options > Select mock location app."
            } catch (e: Exception) {
                running = false
                status.text = "Error: ${e.message}"
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lm = getSystemService(LOCATION_SERVICE) as LocationManager

        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }

        latInput = EditText(this).apply {
            hint = "Latitude (e.g. 13.0827)"
            setText("13.0827")
            inputType = InputType.TYPE_CLASS_NUMBER or
                InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
        }
        lngInput = EditText(this).apply {
            hint = "Longitude (e.g. 80.2707)"
            setText("80.2707")
            inputType = InputType.TYPE_CLASS_NUMBER or
                InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
        }
        val start = Button(this).apply { text = "Start mocking"; setOnClickListener { start() } }
        val stop = Button(this).apply { text = "Stop"; setOnClickListener { stop() } }
        status = TextView(this).apply { text = "Idle"; setPadding(0, pad, 0, 0) }

        listOf(latInput, lngInput, start, stop, status).forEach {
            root.addView(it, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        setContentView(root)
    }

    private fun start() {
        val la = latInput.text.toString().toDoubleOrNull()
        val lo = lngInput.text.toString().toDoubleOrNull()
        if (la == null || lo == null || la !in -90.0..90.0 || lo !in -180.0..180.0) {
            status.text = "Invalid coordinates"
            return
        }
        lat = la
        lng = lo
        try {
            providers.forEach { setupProvider(it) }
        } catch (e: SecurityException) {
            status.text = "Not allowed. Set this app under Developer options > Select mock location app."
            return
        }
        running = true
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    private fun stop() {
        running = false
        handler.removeCallbacks(ticker)
        try {
            providers.forEach { lm.removeTestProvider(it) }
        } catch (_: Exception) {}
        status.text = "Stopped (real location restored)"
    }

    @Suppress("DEPRECATION")
    private fun setupProvider(name: String) {
        try { lm.removeTestProvider(name) } catch (_: Exception) {}
        if (Build.VERSION.SDK_INT >= 31) {
            lm.addTestProvider(
                name, false, false, false, false, true, true, true,
                ProviderProperties.POWER_USAGE_LOW, ProviderProperties.ACCURACY_FINE
            )
        } else {
            lm.addTestProvider(name, false, false, false, false, true, true, true, 1, 1)
        }
        lm.setTestProviderEnabled(name, true)
    }

    private fun pushLocation(name: String) {
        val loc = Location(name).apply {
            latitude = lat
            longitude = lng
            altitude = 10.0
            accuracy = 3f
            speed = 0f
            time = System.currentTimeMillis()
            elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
        }
        lm.setTestProviderLocation(name, loc)
    }

    override fun onDestroy() {
        super.onDestroy()
        stop()
    }
}
