# ScreenCrop Recorder

تطبيق أندرويد أصلي بلغة Kotlin لتسجيل الشاشة على Android 11 (API 30) وما فوق.

## الحالة الحالية
- مشروع Android Gradle قابل للبناء.
- طلب إذن MediaProjection من النظام.
- خدمة foreground لتسجيل الشاشة وحفظ MP4 في Movies/ScreenCropRecorder.
- واجهة عربية RTL وزر بدء/إيقاف وفتح الفيديوهات.
- GitHub Actions يبني Debug APK ويرفعه كـ artifact.

**حدود النسخة الحالية:** هذه نسخة أولية تسجل الشاشة كاملة. اختيار مستطيل وقصّ حقيقي للفيديو، الإيقاف المؤقت/الاستئناف، إعدادات الجودة، ومعرض داخل التطبيق ليست منجزة بعد. لا تعتبر هذه النسخة تطبيق قصّ مناطق مكتملاً.

## البناء
افتح المشروع في Android Studio حديث، أو شغّل:
`gradle assembleDebug`

يتطلب JDK 17 وAndroid SDK 35.

## التثبيت
نزّل artifact باسم `ScreenCrop-Recorder-debug` من تبويب Actions بعد نجاح البناء، ثم ثبّت APK على جهاز Android 11+ واسمح بتسجيل الشاشة عند الطلب.
