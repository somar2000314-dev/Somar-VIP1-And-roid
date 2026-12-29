# Somar VIP - Android

تطبيق ولاء محلي لصالون Somar Gents Salon.

## البناء
- Android Studio Ladybug أو أحدث.
- JDK 17.
- Android SDK 35.
- افتح المجلد في Android Studio ثم اختر Sync Project with Gradle Files.
- نفّذ Build > Build APK(s).

## GitHub Actions
ارفع محتويات هذا المجلد إلى جذر المستودع `Somar-VIP1-Android` على الفرع `main`.
من تبويب Actions شغّل `Build Somar VIP APK` أو ادفع commit جديداً.
نزّل الملف من Artifacts باسم `Somar-VIP-debug-APK`.

## ملاحظات
- البيانات محفوظة محلياً في قاعدة SQLite على الهاتف.
- ماسح QR يستخدم Google Code Scanner من Google Play services.
- أول تشغيل للماسح قد يتطلب تنزيل وحدة المسح من خدمات Google.
- هذه نسخة أولية عملية (MVP)؛ اختبرها على هاتفك قبل اعتمادها للاستخدام التجاري اليومي.
