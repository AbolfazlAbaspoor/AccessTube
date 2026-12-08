# AccessTube

یک کلاینت دسترس‌پذیر و متن‌باز برای سایت‌های ویدیویی (شروع با یوتیوب، بعداً آپارات و غیره) برای اندروید.

## مرحله‌ی ۰ (این بسته)
اسکلت پروژه، بیلد خودکار با GitHub Actions، امضای ثابت برای آپدیت روی نسخه‌ی قبلی، و صفحه‌ی تنظیمات.

## راه‌اندازی یک‌باره‌ی امضا (بسیار مهم)

همه‌ی نسخه‌ها باید با **یک** keystore امضا شوند، وگرنه آپدیت نصب نمی‌شود («App not installed»).

۱. ساخت keystore با keytool خودِ JDK (در cmd؛ مسیر را با JDK خودت عوض کن):

    "D:\Android Tools\jdk\bin\keytool.exe" -genkeypair -v -keystore accesstube-release.keystore -alias accesstube -keyalg RSA -keysize 2048 -validity 10000

رمزها را خودت وارد می‌کنی. **از فایل و رمزها چند نسخه‌ی پشتیبان بگیر.** اگر گم شوند دیگر نمی‌شود آپدیت داد.

۲. تبدیل فایل به base64 (در PowerShell):

    [Convert]::ToBase64String([IO.File]::ReadAllBytes("accesstube-release.keystore")) | Set-Clipboard

۳. در GitHub: Settings → Secrets and variables → Actions → New repository secret. چهار Secret بساز:

- `KEYSTORE_BASE64` : همان متن کپی‌شده
- `KEYSTORE_PASSWORD` : رمز keystore
- `KEY_ALIAS` : `accesstube` (یا هر aliasی که دادی)
- `KEY_PASSWORD` : رمز کلید

۴. فایل keystore را هرگز در مخزن نگذار (در `.gitignore` هست).

## بیلد
با هر push به شاخه‌ی `main` یا از تب Actions با «Run workflow». APK امضاشده در بخش Artifacts می‌آید.

## نسخه‌ها
- `versionCode` خودکار است (دقیقه‌های گذشته از ۲۰۲۶-۰۱-۰۱)، پس همیشه بالا می‌رود.
- `versionName` را در `gradle.properties` (`appVersionName`) عوض کن.
- `applicationId` (`com.abolfazl.accesstube`) را بعد از اولین انتشار هرگز تغییر نده.

## لینک کانال
فقط در `app/src/main/java/com/abolfazl/accesstube/Config.kt` است.
