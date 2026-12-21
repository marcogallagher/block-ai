package com.blockai

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var projectionManager: MediaProjectionManager
    private val captureRequestCode = 7001

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        projectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        showHome()
    }

    private fun showHome() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 48, 28, 28)
        }

        val title = TextView(this).apply {
            text = "BLOCK AI"
            textSize = 28f
        }
        val description = TextView(this).apply {
            text = "Tahap 1 • Floating bubble dan screen capture"
            textSize = 14f
            setPadding(0, 12, 0, 28)
        }

        val bubbleButton = Button(this).apply {
            text = "AKTIFKAN FLOATING BUBBLE"
            setOnClickListener { enableBubble() }
        }
        val captureButton = Button(this).apply {
            text = "IZINKAN SCREEN CAPTURE"
            setOnClickListener {
                startActivityForResult(projectionManager.createScreenCaptureIntent(), captureRequestCode)
            }
        }
        val stopButton = Button(this).apply {
            text = "MATIKAN FLOATING BUBBLE"
            setOnClickListener { stopService(Intent(this@MainActivity, BubbleService::class.java)) }
        }

        root.addView(title, matchWidth())
        root.addView(description, matchWidth())
        root.addView(bubbleButton, matchWidth())
        root.addView(captureButton, matchWidth())
        root.addView(stopButton, matchWidth())
        setContentView(root)
    }

    private fun matchWidth() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { bottomMargin = 12 }

    private fun enableBubble() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Izinkan tampil di atas aplikasi lain, lalu kembali ke BLOCK AI.", Toast.LENGTH_LONG).show()
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
            return
        }
        startService(Intent(this, BubbleService::class.java))
        Toast.makeText(this, "Floating bubble aktif.", Toast.LENGTH_SHORT).show()
    }

    @Deprecated("Uses the Activity result API for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == captureRequestCode) {
            if (resultCode == RESULT_OK && data != null) {
                val serviceIntent = Intent(this, ScreenCaptureService::class.java).apply {
                    putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
                    putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, data)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(serviceIntent)
                } else {
                    startService(serviceIntent)
                }
                Toast.makeText(this, "Izin capture diterima. Tunggu screenshot tersimpan.", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(this, "Screen capture dibatalkan.", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
