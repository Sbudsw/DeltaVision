package com.fish.deltavision

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.view.WindowManager

class CaptureService : Service() {
    private lateinit var projection: MediaProjection
    private lateinit var imageReader: ImageReader
    private var virtualDisplay: VirtualDisplay? = null
    private lateinit var overlay: OverlayView
    private lateinit var bgThread: HandlerThread
    private lateinit var bgHandler: Handler
    private var isProcessing = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val code = intent!!.getIntExtra("code", 0)
        val data = intent.getParcelableExtra<Intent>("data")!!
        val mgr = getSystemService(MediaProjectionManager::class.java)
        projection = mgr.getMediaProjection(code, data)

        val chan = NotificationChannel("cap", "截屏", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(chan)
        val notif = Notification.Builder(this, "cap").setContentTitle("鲸萝识别运行中").setSmallIcon(android.R.drawable.ic_menu_camera).build()
        startForeground(1, notif)

        val wm = getSystemService(WindowManager::class.java)
        val metrics = if (android.os.Build.VERSION.SDK_INT >= 30) wm.currentWindowMetrics else null
        val bounds = metrics?.bounds
        val w = bounds?.width() ?: resources.displayMetrics.widthPixels
        val h = bounds?.height() ?: resources.displayMetrics.heightPixels

        overlay = OverlayView(this)
        val params = WindowManager.LayoutParams(
            w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        wm.addView(overlay, params)

        bgThread = HandlerThread("DetectorThread").also { it.start() }
        bgHandler = Handler(bgThread.looper)

        imageReader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        virtualDisplay = projection.createVirtualDisplay("Cap", w, h, resources.displayMetrics.densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, imageReader.surface, null, null)

        imageReader.setOnImageAvailableListener({ reader ->
            val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
            if (isProcessing) {
                image.close()
                return@setOnImageAvailableListener
            }
            isProcessing = true

            val planes = image.planes
            val buffer = planes[0].buffer
            val pixelStride = planes[0].pixelStride
            val rowStride = planes[0].rowStride
            val rowPadding = rowStride - pixelStride * w
            val bmp = Bitmap.createBitmap(w + rowPadding / pixelStride, h, Bitmap.Config.ARGB_8888)
            bmp.copyPixelsFromBuffer(buffer)
            val finalBmp = Bitmap.createBitmap(bmp, 0, 0, w, h)
            bmp.recycle()
            image.close()

            bgHandler.post {
                val results = Detector.detect(finalBmp)
                finalBmp.recycle()
                overlay.updateBoxes(results, w.toFloat(), h.toFloat())
                isProcessing = false
            }
        }, bgHandler)

        return START_STICKY
    }

    override fun onDestroy() {
        virtualDisplay?.release()
        imageReader.close()
        projection.stop()
        bgThread.quitSafely()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
