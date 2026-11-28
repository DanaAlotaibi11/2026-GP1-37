<div dir="rtl">

# حمايتك (HimaTech)

**حمايتك** تطبيق أندرويد ذكي يهدف إلى حماية الأطفال من المخاطر الرقمية، مثل التنمر الإلكتروني والاستدراج، باستخدام تقنيات الذكاء الاصطناعي وتحليل اللغة الطبيعية للكشف المبكر عن السلوكيات المشبوهة.

يتكوّن التطبيق من جزأين في تطبيق واحد:
- **لوحة مفاتيح حمايتك** على جهاز الطفل: تحلّل النص العربي محليًا على الجهاز باستخدام نموذج **MARBERTv2** عبر **ONNX Runtime**، دون إرسال النص أو حفظه.
- **واجهة ولي الأمر**: تعرض التنبيهات (نوع السلوك، دور الطفل، مستوى الخطورة، التطبيق، الوقت) دون عرض نصوص المحادثات.

## المزايا
- تصنيف الرسائل العربية إلى 13 نوعًا من السلوكيات (تنمر، تهديد، استدراج، طلب سرّية، ...) مع تحديد دور الطفل (ضحية / مُسيء).
- **درجة خطورة ديناميكية (DRS)** تراعي عمر الطفل، وتكرار الأحداث وتراكمها مع الوقت، ومراحل الاستدراج.
- تنبيه واحد لكل رسالة بعد إرسالها، عند ثقة ≥ 0.80.
- خصوصية: التحليل على الجهاز فقط، ولا يُحفظ نص الرسائل، ولا يُحلَّل ما يُكتب في حقول كلمات المرور أو داخل التطبيق نفسه.
- لوحة مفاتيح كاملة: عربي/إنجليزي، رموز، لوحة إيموجي بأقسام وبحث وألوان بشرة، اقتراح كلمات، وضع داكن، وإحساس عند الضغط.
- إدارة الأطفال: إضافة طفل، رمز ربط من 6 أرقام، وحذف الطفل مع تنبيهاته.

## هيكل المشروع
| المسار | المحتوى |
|---|---|
| `lib/` | واجهات Flutter (ولي الأمر ومسار جهاز الطفل) والجسر مع لوحة المفاتيح |
| `android/app/src/main/kotlin/com/himatech/keyboard/` | لوحة المفاتيح (Kotlin) |
| `android/app/src/main/kotlin/com/himatech/keyboard/analysis/` | سياسة التحليل والتنبيهات ودرجة الخطورة DRS |
| `android/app/src/main/kotlin/com/himatech/keyboard/onnx/` | تشغيل النموذج والـ Tokenizer |
| `android/app/src/main/kotlin/com/himatech/app/MainActivity.kt` | الربط بين Flutter ولوحة المفاتيح |
| `android/app/src/main/assets/` | ملفات النموذج والإعدادات وقوائم الكلمات |
| `test/` و `android/app/src/test/` | اختبارات Flutter و Kotlin |

## التشغيل
**المتطلبات:** Flutter SDK، Android Studio، ومحاكي أو جهاز أندرويد (8.0 أو أحدث) برام 4 جيجابايت أو أكثر.

1. **ملف النموذج:** حجم `model.onnx` يتجاوز حد GitHub، لذلك لا يوجد في المستودع. حمّلوه من صفحة **Releases** في هذا المستودع وضعوه في:
   `android/app/src/main/assets/model.onnx`
2. ثم:
   ```
   flutter pub get
   flutter run
   ```
3. بعد التثبيت، فعّلوا "لوحة مفاتيح حمايتك" من إعدادات الجهاز.

**نسخة release:**
```
flutter build apk --release --split-per-abi
```
لا تحذفوا `android/app/proguard-rules.pro`؛ فهو يحافظ على أسماء كلاسات ONNX Runtime، وبدونه تتوقف لوحة المفاتيح عند تحليل النص العربي.

## الاختبارات
```
flutter test
cd android && ./gradlew :app:testDebugUnitTest
```

## المصادر والتراخيص
- **MARBERTv2** (UBC-NLP) نموذجًا أساسيًا للتصنيف.
- **ONNX Runtime** (Microsoft) لتشغيل النموذج على الجهاز.
- **FrequencyWords** (Hermit Dave) قائمة كلمات اقتراحات لوحة المفاتيح — ترخيص CC BY-SA 4.0. أُزيلت منها الكلمات غير اللائقة.

</div>

---

# HimaTech

**HimaTech** is an Android app that helps protect children from online risks such as cyberbullying and grooming, using AI and natural language processing to detect suspicious behaviour early.

It ships as one app with two parts:
- **The HimaTech keyboard** on the child's device classifies Arabic text **on the device** with a **MARBERTv2** model running on **ONNX Runtime**. Text is never sent anywhere or stored.
- **The parent screens** show alerts (behaviour type, the child's role, risk level, app and time) without showing any conversation text.

## Features
- Classifies Arabic messages into 13 behaviour types (bullying, threats, grooming, secrecy requests, …) and the child's role (victim / aggressor).
- **Dynamic Risk Score (DRS)** that adapts to the child's age and accounts for repetition, accumulation over time and grooming stages.
- One alert per sent message, at confidence ≥ 0.80.
- Privacy: on-device analysis only; message text is never stored; password fields and the app's own screens are never analysed.
- A complete keyboard: Arabic/English, symbols, an emoji panel with categories, search and skin tones, word suggestions, dark mode and key-press feedback.
- Child management: add a child, 6-digit pairing code, delete a child together with their alerts.

## Project structure
| Path | Contents |
|---|---|
| `lib/` | Flutter screens (parent and child-device flow) and the keyboard bridge |
| `android/app/src/main/kotlin/com/himatech/keyboard/` | The keyboard (Kotlin) |
| `android/app/src/main/kotlin/com/himatech/keyboard/analysis/` | Analysis and alert policy, Dynamic Risk Score |
| `android/app/src/main/kotlin/com/himatech/keyboard/onnx/` | Model runtime and tokenizer |
| `android/app/src/main/kotlin/com/himatech/app/MainActivity.kt` | Bridge between Flutter and the keyboard |
| `android/app/src/main/assets/` | Model, configuration and word lists |
| `test/`, `android/app/src/test/` | Flutter and Kotlin tests |

## Running
**Requirements:** Flutter SDK, Android Studio, and an Android 8.0+ emulator or device with 4 GB RAM or more.

1. **Model file:** `model.onnx` is larger than GitHub's file limit, so it is not in the repository. Download it from this repository's **Releases** page and place it at
   `android/app/src/main/assets/model.onnx`
2. Then:
   ```
   flutter pub get
   flutter run
   ```
3. After installing, enable the "لوحة مفاتيح حمايتك" (HimaTech) keyboard in the device settings.

**Release build:**
```
flutter build apk --release --split-per-abi
```
Keep `android/app/proguard-rules.pro`: it preserves ONNX Runtime class names; without it the keyboard stops when analysing Arabic text.

## Tests
```
flutter test
cd android && ./gradlew :app:testDebugUnitTest
```

## Credits and licences
- **MARBERTv2** (UBC-NLP) as the base classification model.
- **ONNX Runtime** (Microsoft) for on-device inference.
- **FrequencyWords** (Hermit Dave) for the keyboard's suggestion word lists — CC BY-SA 4.0. Inappropriate words were removed.
