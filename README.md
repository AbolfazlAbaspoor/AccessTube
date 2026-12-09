# AccessTube

یک کلاینت دسترس‌پذیر و متن‌باز برای سایت‌های ویدیویی (شروع با یوتیوب، بعداً آپارات و غیره) برای اندروید.

## مرحله‌ی ۰ (این بسته)
اسکلت پروژه، بیلد خودکار با GitHub Actions، امضای ثابت برای آپدیت روی نسخه‌ی قبلی، و صفحه‌ی تنظیمات.

## راه‌اندازی یک‌باره‌ی امضا (بسیار مهم)

همه‌ی نسخه‌ها باید با **یک** keystore امضا شوند، وگرنه آپدیت نصب نمی‌شود («App not installed»).

۱. فایل `tools\make_keys.cmd` را اجرا کن (از JDK داخل `D:\Android Tools` استفاده می‌کند). این‌ها در `D:\Android Tools\output\signing-keys` ساخته می‌شود:

- `KEYSTORE_BASE64.txt`، `KEYSTORE_PASSWORD.txt`، `KEY_ALIAS.txt`، `KEY_PASSWORD.txt` : محتوای هر کدام یک Secret است
- `accesstube-release.keystore` : خود کلید

**از کل این پوشه چند نسخه‌ی پشتیبان بگیر.** اگر گم شود دیگر نمی‌شود آپدیت داد. کلید را به هیچ‌کس نده و در مخزن نگذار.

۲. در GitHub: Settings → Secrets and variables → Actions → New repository secret. چهار Secret با **همین نام‌ها** بساز و محتوای کامل فایل هم‌نامش را بچسبان.

## انتشار نسخه‌ی جدید و به‌روزرسانی داخل برنامه
۱. در `Config.kt` مقدارهای `GITHUB_OWNER` و `GITHUB_REPO` را پر کن (مخزن باید public باشد).
۲. برای انتشار، یک تگ بزن، مثلاً `v0.2.0`. بیلد خودکار یک Release با APK می‌سازد و `versionName` از روی تگ تنظیم می‌شود.
۳. برنامه‌های نصب‌شده آخرین Release را چک می‌کنند و پیشنهاد نصب می‌دهند. ماژول `updater` مستقل است و در برنامه‌های دیگر هم قابل استفاده است.

## بیلد
با هر push به شاخه‌ی `main` یا از تب Actions با «Run workflow». APK امضاشده در بخش Artifacts می‌آید.

## نسخه‌ها
- `versionCode` خودکار است (دقیقه‌های گذشته از ۲۰۲۶-۰۱-۰۱)، پس همیشه بالا می‌رود.
- `versionName` را در `gradle.properties` (`appVersionName`) عوض کن.
- `applicationId` (`com.abolfazl.accesstube`) را بعد از اولین انتشار هرگز تغییر نده.

## لینک کانال
فقط در `app/src/main/java/com/abolfazl/accesstube/Config.kt` است.
