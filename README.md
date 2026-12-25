# VerTube Android

نسخه اندرویدی ورتیوب با Kotlin و Android WebView.

- وب‌سایت: https://dl-360.s3-website.ir-central1.arvanstorage.ir/
- پکیج: `com.aghabanafshi.vertube`
- خروجی فعلی: Debug APK
- سازنده: AghaBanafshi

## ساخت خودکار APK

با هر Push به شاخه `main` یا اجرای دستی workflow با نام **Build VerTube Android (Debug)**، پروژه با JDK 17 و Android Gradle Plugin ساخته می‌شود. فایل `app-debug.apk` به‌عنوان Artifact با نام `VerTube-Android-debug` در همان اجرای GitHub Actions قرار می‌گیرد.

## ساخت محلی

Android Studio را باز کنید، این مخزن را Import کنید و از بخش Build گزینه **Build APK(s)** را بزنید. خروجی در `app/build/outputs/apk/debug/app-debug.apk` قرار می‌گیرد.

## تنظیم آدرس سایت

آدرس اصلی در `app/build.gradle.kts` و مقدار `VER_TUBE_URL` قرار دارد.
