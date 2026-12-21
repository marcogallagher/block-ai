
package com.blockai

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicBoolean

class ScreenCaptureService : Service() {

    companion object {
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"

        private const val TAG = "BLOCK_AI_CAPTURE"
        private const val CHANNEL_ID = "block_ai_capture"
        private const val NOTIFICATION_ID = 41
    }

    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var workerThread: HandlerThread? = null
    private var projectionCallback: MediaProjection.Callback? = null

    private val captureCompleted = AtomicBoolean(false)

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        if (intent == null) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        try {
            createNotificationChannel()

            val notification = Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("BLOCK AI")
                .setContentText("Mengambil screenshot layar")
                .setSmallIcon(android.R.drawable.ic_menu_camera)
                .setOngoing(true)
                .build()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    android.content.pm.ServiceInfo
                        .FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }

            val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)

            @Suppress("DEPRECATION")
            val resultData = if (Build.VERSION.SDK_INT >= 33) {
                intent.getParcelableExtra(
                    EXTRA_RESULT_DATA,
                    Intent::class.java
                )
            } else {
                intent.getParcelableExtra(EXTRA_RESULT_DATA)
            }

            if (resultData == null) {
                throw IllegalArgumentException("Data izin layar kosong")
            }

            val manager = getSystemService(
                Context.MEDIA_PROJECTION_SERVICE
            ) as MediaProjectionManager

            projection = manager.getMediaProjection(resultCode, resultData)
                ?: throw IllegalStateException("MediaProjection gagal dibuat")

            captureOneFrame()

        } catch (error: Exception) {
            Log.e(TAG, "Gagal memulai screen capture", error)
            stopSelf(startId)
        }

        return START_NOT_STICKY
    }

    private fun captureOneFrame() {
        val metrics = DisplayMetrics()

        @Suppress("DEPRECATION")
        val display = (getSystemService(WINDOW_SERVICE) as WindowManager)
            .defaultDisplay

        @Suppress("DEPRECATION")
        display.getRealMetrics(metrics)

        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val density = metrics.densityDpi

        workerThread = HandlerThread("BlockAiCapture").also {
            it.start()
        }

        val handler = Handler(workerThread!!.looper)

        imageReader = ImageReader.newInstance(
            width,
            height,
            PixelFormat.RGBA_8888,
            2
        )

        imageReader!!.setOnImageAvailableListener({ reader ->

            if (!captureCompleted.compareAndSet(false, true)) {
                return@setOnImageAvailableListener
            }

            var bitmap: Bitmap? = null
            var cropped: Bitmap? = null

            try {
                val image = reader.acquireLatestImage()
                    ?: throw IllegalStateException("Gambar layar kosong")

                image.use {
                    val plane = it.planes[0]
                    val buffer = plane.buffer
                    val pixelStride = plane.pixelStride
                    val rowStride = plane.rowStride
                    val rowPadding = rowStride - pixelStride * width

                    bitmap = Bitmap.createBitmap(
                        width + rowPadding / pixelStride,
                        height,
                        Bitmap.Config.ARGB_8888
                    )

                    bitmap!!.copyPixelsFromBuffer(buffer)

                    cropped = Bitmap.createBitmap(
                        bitmap!!,
                        0,
                        0,
                        width,
                        height
                    )

                    val outputDir = getExternalFilesDir("captures")
                        ?: filesDir

                    if (!outputDir.exists()) {
                        outputDir.mkdirs()
                    }

                    val output = File(
                        outputDir,
                        "block-ai-latest.png"
                    )

                    FileOutputStream(output).use { stream ->
                        cropped!!.compress(
                            Bitmap.CompressFormat.PNG,
                            100,
                            stream
                        )
                    }

                    Log.i(TAG, "Screenshot tersimpan: ${output.absolutePath}")
                }

            } catch (error: Exception) {
                Log.e(TAG, "Gagal mengambil screenshot", error)

            } finally {
                bitmap?.recycle()
                cropped?.recycle()
                stopSelf()
            }

        }, handler)

        val callback = object : MediaProjection.Callback() {
            override fun onStop() {
                Log.i(TAG, "MediaProjection dihentikan")
                stopSelf()
            }
        }

        projectionCallback = callback
        projection?.registerCallback(callback, handler)

        virtualDisplay = projection?.createVirtualDisplay(
            "BLOCK_AI_CAPTURE",
            width,
            height,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader!!.surface,
            null,
            handler
        ) ?: throw IllegalStateException("VirtualDisplay gagal dibuat")
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "BLOCK AI screen capture",
                NotificationManager.IMPORTANCE_LOW
            )

            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        try {
            imageReader?.setOnImageAvailableListener(null, null)
            virtualDisplay?.release()

            projectionCallback?.let {
                projection?.unregisterCallback(it)
            }

            projection?.stop()
            imageReader?.close()
            workerThread?.quitSafely()

            stopForeground(STOP_FOREGROUND_REMOVE)

        } catch (error: Exception) {
            Log.e(TAG, "Error saat membersihkan service", error)
        }

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
