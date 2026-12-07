# PDF Studio · بي دي إف ستوديو

تطبيق أندرويد عربي بيجمع أدوات PDF في مكان واحد، وبيشتغل بالكامل على جهازك: بدون إنترنت، وبدون رفع أي ملف، وبدون إعلانات، وبدون أي صلاحيات.

An offline Android PDF toolkit: photos to PDF, document scanner, merge, split, compress and lock PDFs. Everything runs on the device. No internet permission, no ads, no uploads.

| | |
|---|---|
| ![صور إلى PDF](screenshots/listing-1.png) | ![ماسح المستندات](screenshots/listing-2.png) |
| ![بطاقة الهوية](screenshots/listing-3.png) | ![ضغط الملف](screenshots/listing-4.png) |

الصور فوق نماذج توضيحية من تصميم التطبيق، مش لقطات من جهاز حقيقي (مكتوب عليها "نموذج توضيحي").
The images above are design mockups of the app screens, not device screenshots.

---

## المزايا

- **صور إلى PDF**: رتّب الصور بالسحب، دوّرها، واختر حجم الصفحة والاتجاه والهوامش والجودة.
- **ماسح مستندات**: قص منظور للحواف بشكل تلقائي، وتحسين الإضاءة (ألوان أو أبيض وأسود).
- **بطاقة الهوية**: الوجه والظهر على صفحة واحدة بالحجم الحقيقي.
- **ضغط لحجم محدد**: اختار حجم مستهدف زي "أقل من 1 ميجا" والتطبيق يدوّر على أفضل جودة تحققه.
- **قفل بكلمة مرور**: تشفير RC4-128 على مستوى ملف الـ PDF.
- **دمج وتقسيم وترتيب**: ادمج ملفات، استخرج صفحات، رتّبها، وحوّل صفحات PDF لصور.
- **توقيع محفوظ**: ارسم توقيعك مرة واستخدمه في أي ملف.
- **ترقيم صفحات وعلامة مائية اختيارية**.
- **مكتبة داخل التطبيق**: مجلدات وبحث، وضع ليلي، عربي أولًا مع إنجليزي، وشبكة مناسبة للتابلت.

## Features (English)

- Photos to PDF with drag reorder, rotation, page size, orientation, margins and quality.
- Document scanner with perspective crop and lighting filters.
- ID card page (front and back on one page, real size).
- Shrink a PDF to a target size, for upload limits like "under 1 MB".
- Password protection (RC4-128) and optional text watermark.
- Merge, split, reorder pages, PDF to images.
- Saved signature and page numbers.
- In-app library with folders and search, dark mode, Arabic first with English strings.
- No ads, no network code, no runtime permissions.

## التثبيت

1. نزّل ملف الـ APK من صفحة [Releases](https://github.com/nilebuilds/pdf-studio-android/releases/latest).
2. افتح الملف، ولو النظام سأل اسمح بالتثبيت من مصدر غير معروف.
3. يعمل على أندرويد 10 (API 29) وأحدث.

## Install

Download the APK from [Releases](https://github.com/nilebuilds/pdf-studio-android/releases/latest), open it, and allow installs from unknown sources if Android asks. Android 10 (API 29) or newer.

## البناء من المصدر · Build from source

Requirements: JDK 17, Android SDK platform 36 with build-tools 36, Gradle 8.11.1 (or add a Gradle wrapper).

```bash
gradle assembleDebug      # debug APK
gradle assembleRelease    # signed release APK (falls back to the debug key without keystore.properties)
gradle bundleRelease      # Play Store bundle (.aab)
```

Release signing: create `keystore.properties` in the project root with `storeFile`, `storePassword`, `keyAlias`, `keyPassword`. Never commit the keystore.

## بنية المشروع

```
app/src/main/java/com/hasuna/pdfstudio/
  PdfWriter.java      كاتب PDF مستقل (صور JPEG + تشفير RC4-128)، ومعه اختبار وحدة
  PdfEngine.java      المهام: صور، بطاقة هوية، دمج، صفحات، بحث الضغط
  Imaging.java        فك الترميز، دوران EXIF، فلاتر المسح، تصحيح المنظور، كشف الحواف
  *Activity.java      الشاشات
  OptionsPanel.java   لوحة الإعدادات المشتركة
  JobRunner.java      تشغيل المهمة في الخلفية وحوار النتيجة
  Storage.java        الحفظ في Downloads/PDF Studio عبر MediaStore بدون صلاحية تخزين
docs/                 سياسة الخصوصية، نص المتجر، قائمة الإصدار، بيانات السلامة
store-assets/         أيقونة 512 و صورة مميزة 1024×500
screenshots/          نماذج الشاشات
```

## حدود معروفة

- الدمج وإعادة الترتيب والتقسيم بيعيدوا رسم الصفحات كصور، فالنص مش هيفضل قابل للتحديد.
- مفيش OCR ولا تحويل من PDF إلى Word.
- الأيقونة والصور التعريفية جزء من التصميم، مش لقطات جهاز.

## الخصوصية

التطبيق مبيعملش أي اتصال بالشبكة ومبيطلبش أي صلاحية. كل الملفات بتتقرا وتتكتب على جهازك، وتوقيعك متخزن داخل التطبيق فقط. التفاصيل في [docs/PRIVACY_POLICY.md](docs/PRIVACY_POLICY.md).

## الترخيص

MIT. شوف [LICENSE](LICENSE).
