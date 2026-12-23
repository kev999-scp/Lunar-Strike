package com.lunar.strikeassist

import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    private lateinit var statusTv: TextView
    private lateinit var sensLabel: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
        }

        statusTv = TextView(this).apply { text = "Lunar Strike Assist" }
        root.addView(statusTv)

        root.addView(Button(this).apply {
            text = "1. Izin Overlay"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")))
            }
        })
        root.addView(Button(this).apply {
            text = "2. Aktifkan Accessibility (aim gesture)"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })
        root.addView(Button(this).apply {
            text = "3. Mulai Screen Capture + ESP"
            setOnClickListener { requestCapture() }
        })
        root.addView(Button(this).apply {
            text = "4. Stop"
            setOnClickListener {
                stopService(Intent(this@MainActivity, ScreenCaptureService::class.java))
                stopService(Intent(this@MainActivity, OverlayService::class.java))
                statusTv.text = "Stopped"
            }
        })

        sensLabel = TextView(this).apply { text = "Aim sensitivity: 1.0" }
        root.addView(sensLabel)

        val sensBar = SeekBar(this).apply {
            max = 25
            progress = (State.aimSensitivity * 10f).toInt().coerceIn(0, 25)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val v = (p + 3) / 10f
                    State.aimSensitivity = v
                    sensLabel.text = "Aim sensitivity: %.1f".format(v)
                    prefs().edit().putFloat("sens", v).apply()
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        root.addView(sensBar)

        root.addView(Button(this).apply {
            text = "5. Toggle ESP on/off"
            setOnClickListener {
                State.espOn = !State.espOn
                statusTv.text = "ESP: " + if (State.espOn) "ON" else "OFF"
            }
        })

        setContentView(root)
        State.aimSensitivity = prefs().getFloat("sens", 1.0f)
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun refreshStatus() {
        val overlay = Settings.canDrawOverlays(this)
        val access = isAccessibilityEnabled()
        statusTv.text = "Overlay=$overlay | Access=$access | ${State.captureW}x${State.captureH}"
    }

    private fun requestCapture() {
        val mgr = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(mgr.createScreenCaptureIntent(), REQ_SCREEN)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_SCREEN && resultCode == RESULT_OK && data != null) {
            val i = Intent(this, ScreenCaptureService::class.java).apply {
                putExtra("resultCode", resultCode)
                putExtra("data", data)
            }
            startForegroundService(i)
            statusTv.text = "Screen capture aktif"
        }
    }

    private fun isAccessibilityEnabled(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return enabled.contains(packageName + "/")
    }

    private fun prefs() = getSharedPreferences("lunar", MODE_PRIVATE)

    companion object { const val REQ_SCREEN = 1001 }
}
