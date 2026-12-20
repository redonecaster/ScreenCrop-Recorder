package com.redonecaster.screencroprecorder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ContentValues
import android.content.Intent
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.provider.MediaStore
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class RecordingService : Service() {
    companion object {
        const val ACTION_START = "com.redonecaster.START"
        const val ACTION_STOP = "com.redonecaster.STOP"
        const val ACTION_PAUSE = "com.redonecaster.PAUSE"
        const val ACTION_RESUME = "com.redonecaster.RESUME"
        const val EXTRA_RESULT_CODE = "resultCode"
        const val EXTRA_DATA = "projectionData"
        private const val CHANNEL_ID = "screen_recording"
        private const val NOTIFICATION_ID = 41
    }

    private var recorder: MediaRecorder? = null
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var videoUri: android.net.Uri? = null
    private var projectionCallback: MediaProjection.Callback? = null
    private var isPaused = false
    private var windowManager: WindowManager? = null
    private var floatingView: LinearLayout? = null
    private var controls: LinearLayout? = null
    private var floatingParams: WindowManager.LayoutParams? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startCapture(intent)
            ACTION_PAUSE -> pauseCapture()
            ACTION_RESUME -> resumeCapture()
            ACTION_STOP -> stopCapture()
        }
        return START_NOT_STICKY
    }

    private fun startCapture(intent: Intent) {
        if (recorder != null) return
        createChannel()
        startForeground(NOTIFICATION_ID, notification("جاري تسجيل الشاشة"))
        try {
            val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
            val data = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(EXTRA_DATA, Intent::class.java)
                       else @Suppress("DEPRECATION") intent.getParcelableExtra(EXTRA_DATA)
            if (data == null) { stopSelf(); return }
            val wm = getSystemService(WINDOW_SERVICE) as WindowManager
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(metrics)
            val width = metrics.widthPixels and 1.inv()
            val height = metrics.heightPixels and 1.inv()
            val dpi = metrics.densityDpi
            val name = "ScreenCrop_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".mp4"
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/ScreenCropRecorder")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("تعذر إنشاء ملف الفيديو")
            videoUri = uri
            val descriptor = contentResolver.openFileDescriptor(uri, "w")
                ?: throw IllegalStateException("تعذر فتح ملف الفيديو")
            val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else @Suppress("DEPRECATION") MediaRecorder()
            recorder = r
            r.setVideoSource(MediaRecorder.VideoSource.SURFACE)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            r.setVideoSize(width.coerceAtLeast(2), height.coerceAtLeast(2))
            r.setVideoFrameRate(30)
            r.setVideoEncodingBitRate(8_000_000)
            r.setOutputFile(descriptor.fileDescriptor)
            r.prepare()
            projection = (getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager)
                .getMediaProjection(resultCode, data)
            val p = projection ?: throw IllegalStateException("تعذر بدء مشاركة الشاشة")
            projectionCallback = object : MediaProjection.Callback() {
                override fun onStop() { stopCapture() }
            }
            p.registerCallback(projectionCallback!!, android.os.Handler(mainLooper))
            display = p.createVirtualDisplay("ScreenCropRecorder", width, height, dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, null)
            r.start()
            descriptor.close()
            showFloatingControls()
        } catch (e: Exception) {
            android.util.Log.e("ScreenCropRecorder", "Recording failed", e)
            stopCapture()
        }
    }

    private fun showFloatingControls() {
        if (floatingView != null || Build.VERSION.SDK_INT < 26) return
        try {
            windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
            val root = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(7, 7, 7, 7)
                setBackgroundColor(0xE6222938.toInt())
            }
            val handle = TextView(this).apply {
                text = "● REC  ⋮"
                textSize = 15f
                setTextColor(0xFFFFFFFF.toInt())
                gravity = Gravity.CENTER
                setPadding(12, 10, 12, 10)
            }
            val panel = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                visibility = View.GONE
            }
            fun actionButton(caption: String, action: String) {
                panel.addView(Button(this).apply {
                    text = caption
                    setOnClickListener {
                        startService(Intent(this@RecordingService, RecordingService::class.java).setAction(action))
                        if (action == ACTION_STOP) hideFloatingControls()
                    }
                })
            }
            actionButton("إيقاف مؤقت", ACTION_PAUSE)
            actionButton("استئناف", ACTION_RESUME)
            actionButton("إيقاف وحفظ", ACTION_STOP)
            root.addView(handle)
            root.addView(panel)
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = 12
                y = 260
            }
            var downX = 0f
            var downY = 0f
            var startX = 0
            var startY = 0
            var moved = false
            handle.setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX; downY = event.rawY
                        startX = params.x; startY = params.y; moved = false
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - downX).toInt()
                        val dy = (event.rawY - downY).toInt()
                        if (abs(dx) > 5 || abs(dy) > 5) moved = true
                        params.x = (startX + dx).coerceAtLeast(0)
                        params.y = (startY + dy).coerceAtLeast(0)
                        windowManager?.updateViewLayout(root, params)
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!moved) panel.visibility = if (panel.visibility == View.VISIBLE) View.GONE else View.VISIBLE
                        true
                    }
                    else -> false
                }
            }
            windowManager?.addView(root, params)
            floatingView = root
            controls = panel
            floatingParams = params
        } catch (e: Exception) {
            android.util.Log.e("ScreenCropRecorder", "Floating controls failed", e)
        }
    }

    private fun hideFloatingControls() {
        try { floatingView?.let { windowManager?.removeView(it) } } catch (_: Exception) { }
        floatingView = null; controls = null; floatingParams = null
    }

    private fun pauseCapture() {
        if (Build.VERSION.SDK_INT >= 24 && recorder != null && !isPaused) {
            try { recorder?.pause(); isPaused = true; updateNotification("التسجيل متوقف مؤقتاً") }
            catch (e: Exception) { android.util.Log.e("ScreenCropRecorder", "Pause failed", e) }
        }
    }

    private fun resumeCapture() {
        if (Build.VERSION.SDK_INT >= 24 && recorder != null && isPaused) {
            try { recorder?.resume(); isPaused = false; updateNotification("جاري تسجيل الشاشة") }
            catch (e: Exception) { android.util.Log.e("ScreenCropRecorder", "Resume failed", e) }
        }
    }

    private fun stopCapture() {
        hideFloatingControls()
        try { recorder?.stop() } catch (_: Exception) { }
        try { display?.release() } catch (_: Exception) { }
        try { projectionCallback?.let { projection?.unregisterCallback(it) } } catch (_: Exception) { }
        try { projection?.stop() } catch (_: Exception) { }
        try { recorder?.reset(); recorder?.release() } catch (_: Exception) { }
        videoUri?.let { uri ->
            try {
                val values = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                contentResolver.update(uri, values, null, null)
            } catch (_: Exception) { }
        }
        recorder = null; display = null; projection = null; projectionCallback = null; videoUri = null; isPaused = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL_ID, "تسجيل الشاشة", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun updateNotification(message: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(message))
    }

    private fun notification(message: String): Notification {
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL_ID) else Notification.Builder(this)
        return builder.setContentTitle("ScreenCrop Recorder").setContentText(message)
            .setSmallIcon(android.R.drawable.presence_video_online).setOngoing(true).build()
    }

    override fun onDestroy() { if (recorder != null) stopCapture(); hideFloatingControls(); super.onDestroy() }
}