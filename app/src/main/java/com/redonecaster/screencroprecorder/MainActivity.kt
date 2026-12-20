package com.redonecaster.screencroprecorder

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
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
            setOnClickListener { startActivityForResult(projectionManager.createScreenCaptureIntent(), requestCode) }
        })
        root.addView(Button(this).apply {
            text = "إيقاف مؤقت"
            setOnClickListener { command(RecordingService.ACTION_PAUSE); status.text = "تم طلب الإيقاف المؤقت" }
        })
        root.addView(Button(this).apply {
            text = "استئناف التسجيل"
            setOnClickListener { command(RecordingService.ACTION_RESUME); status.text = "تم طلب الاستئناف" }
        })
        root.addView(Button(this).apply {
            text = "إيقاف وحفظ الفيديو"
            setOnClickListener { command(RecordingService.ACTION_STOP); status.text = "تم إرسال أمر الإيقاف" }
        })
        root.addView(Button(this).apply {
            text = "فتح الفيديوهات"
            setOnClickListener {
                val intent = Intent(Intent.ACTION_VIEW).apply { type = "video/*" }
                try { startActivity(intent) } catch (_: Exception) { Toast.makeText(this@MainActivity, "لا يوجد تطبيق لعرض الفيديوهات", Toast.LENGTH_SHORT).show() }
            }
        })
        root.addView(label("تنبيه: هذه النسخة تسجل الشاشة كاملة. القصّ المستطيل الحقيقي لم يكتمل بعد.", 14f, 0xFFFBBF24.toInt()))
        setContentView(root)
    }

    private fun command(action: String) {
        startService(Intent(this, RecordingService::class.java).setAction(action))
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
            status.text = "جاري التسجيل"
        } else if (requestCode == this.requestCode) status.text = "تم إلغاء الإذن"
    }
}
