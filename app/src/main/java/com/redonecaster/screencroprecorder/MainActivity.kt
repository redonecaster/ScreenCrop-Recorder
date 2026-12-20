package com.redonecaster.screencroprecorder

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val requestCode = 901
    private lateinit var status: TextView
    private lateinit var projectionManager: MediaProjectionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        projectionManager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 32, 28, 32)
            setBackgroundColor(0xFF101827.toInt())
        }
        fun label(text: String, size: Float, color: Int = 0xFFFFFFFF.toInt()) =
            TextView(this).apply { this.text = text; textSize = size; setTextColor(color); gravity = Gravity.CENTER; textAlignment = TextView.TEXT_ALIGNMENT_CENTER }
        root.addView(label("مسجل الشاشة", 30f))
        root.addView(label("ScreenCrop Recorder", 16f, 0xFF9CA3AF.toInt()))
        status = label("جاهز للتسجيل", 17f, 0xFF34D399.toInt())
        root.addView(status)
        root.addView(Button(this).apply {
            text = "بدء تسجيل الشاشة"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    status.text = "فعّل الظهور فوق التطبيقات ثم ارجع واضغط بدء التسجيل"
                    val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                    startActivity(intent)
                } else {
                    startActivityForResult(projectionManager.createScreenCaptureIntent(), requestCode)
                }
            }
        })
        root.addView(Button(this).apply {
            text = "فتح الفيديوهات"
            setOnClickListener {
                val intent = Intent(Intent.ACTION_VIEW).apply { type = "video/*" }
                try { startActivity(intent) } catch (_: Exception) { Toast.makeText(this@MainActivity, "لا يوجد تطبيق لعرض الفيديوهات", Toast.LENGTH_SHORT).show() }
            }
        })
        root.addView(label("بعد منح الإذن، سيظهر زر عائم قابل للسحب والتحريك على أي جانب من الشاشة. ملاحظة: تحديد منطقة التسجيل قيد التطوير.", 14f, 0xFFFBBF24.toInt()))
        setContentView(root)
    }

    @Deprecated("Deprecated by Android; retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == this.requestCode && resultCode == RESULT_OK && data != null) {
            val service = Intent(this, RecordingService::class.java).apply {
                action = RecordingService.ACTION_START
                putExtra(RecordingService.EXTRA_RESULT_CODE, resultCode)
                putExtra(RecordingService.EXTRA_DATA, data)
            }
            startForegroundService(service)
            status.text = "جاري التسجيل — الزر العائم للتحكم"
        } else if (requestCode == this.requestCode) status.text = "تم إلغاء الإذن"
    }
}