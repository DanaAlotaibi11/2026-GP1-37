# كيبورد HimaTech: نسخة INT8 (بعد الـ Quantization)

كيبورد أندرويد بـ Kotlin، عربي وإنجليزي، يحلل اللي يكتبه الطفل **على الجوال نفسه** بموديل MARBERTv2 مكمّم **INT8 (per-channel)**، حجمه **164.0 MB**. النص ما يطلع من الجوال أبدًا.

هذي **النسخة اللي نعتمدها للتشغيل**. الكود نفسه حق نسخة FP32 بالضبط، والفرق الوحيد ملف `model.onnx`.
النسخة الثانية في `../Pre-Quantization`: النسخة الأصلية FP32 (651.6 MB)، وهي المرجع للمقارنة.

**الحالة الحالية: نسخة تجريبية (diagnostic).** الموديل يشتغل ويطلع النتيجة في Logcat بس، وما ينرسل أي event أو تنبيه لولي الأمر.

## وش فيه

| الجزء | الملف |
|---|---|
| الكيبورد: عربي، إنجليزي، أرقام ورموز، إيموجي، تبديل لغة، حذف مستمر، ضغطة طويلة للهمزات (ا ← أ إ آ) والأرقام العربية | `HimaKeyboardService.kt`, `KeyboardView.kt`, `Layouts.kt` |
| متى نحلل: بعد مسافة أو علامة ترقيم بـ 300ms، أو لما يوقف الطفل 4 ثواني، أو يرسل، أو يطلع من الحقل. مو مع كل حرف | `analysis/MessageTracker.kt`, `TextBoundary.kt` |
| نحلل **العربي بس**: النص اللي ما فيه حروف عربية ما يروح للموديل | `TextBoundary.kt` |
| التحليل في thread ثاني، والنص ينرمى بعده حتى لو فشل | `analysis/AnalysisPipeline.kt` |
| الموديل: 15 مخرج = 13 Type + دورين (`Is_Aggressor`, `Is_Victim`)، multi-label بـ sigmoid | `onnx/OnnxClassifier.kt`, `onnx/MarbertOutputDecoder.kt` |
| الـ tokenizer مكتوب بـ Kotlin ويطابق Hugging Face بالضبط | `onnx/WordPieceTokenizer.kt`, `analysis/TextPreprocessor.kt` |
| إدارة الموديل: يتحمّل عند أول جملة عربية، وينشال إذا الرام ضاق، ويرجع لـ `FakeClassifier` إذا صار خطأ (والكتابة ما تتأثر) | `onnx/ExperimentalClassifier.kt`, `MemoryPressurePolicy.kt` |
| الحقول اللي ما تنقرا أبدًا: كلمات المرور، الإيميل، الروابط، الأسماء، العناوين، الأرقام والجوال، والتصفح الخفي | `InputPolicy.kt` |
| شكل الـ event (بدون نص ولا اسم التطبيق، والوقت مقرّب للساعة). جاهز بس **ما ينرسل للحين** | `analysis/RiskEvent.kt` |
| السياق: آخر 5 رسائل في نفس التطبيق، بالذاكرة بس، 10 دقايق. **جاهز بس ما ينستخدم للحين** لأن الموديل تدرب على رسالة وحدة | `analysis/ContextBuffer.kt` |

الكيبورد يقرأ **حقل الكتابة حق الطفل بس**، مو المحادثة اللي على الشاشة.

## التشغيل

1. Android Studio ← **File ← Open** ← اختاروا هذا المجلد نفسه (اللي فيه `settings.gradle.kts`)، مو `app` ولا `diagnostic`.
2. انتظروا Gradle sync. أول مرة يحتاج نت، ولازم JDK 17 (حق Android Studio يكفي).
3. `model.onnx` موجود في `app/src/main/assets`، ما يحتاج تنزلون شي.
4. شغّلوا `app` على جوال حقيقي أو emulator رامه **4GB أو أكثر** (حجم التطبيق 240.2 MB).
5. افتحوا تطبيق HimaTech واضغطوا: "١. تفعيل الكيبورد"، بعدين "٢. اختيار الكيبورد".
6. في Logcat اكتبوا الفلتر `tag:HimaTechAI`، واكتبوا جملة عربية وبعدها مسافة. المفروض يطلع:
   - `keyboard analysis ready`
   - `Arabic boundary submitted`
   - `FP32 session initializing` ثم `FP32 session loaded` (أول مرة، حوالي 3.0 ثوانٍ على الـ emulator)
   - `model=... Type=... Role=... confidence=...`

   (كلمة `FP32` في السطور اسم داخلي في الكود، وتطلع في النسختين.)

**Self-check:** اكتبوا `إذا قلت لأحد عني والله لأوريك` وبعدها مسافة. لازم يطلع `Type=Threatening` و `Role=AGGRESSOR` والثقة حوالي **0.77**.

**جمل اختبار أكثر:** في `test_sentences.md`.

**رسائل Logcat:**

| الرسالة | معناها |
|---|---|
| `field opened: analyzing=false` | الحقل مستثنى (باسورد مثلًا) وما انقرا منه شي |
| `memory trim: level=20` | الكيبورد اختفى من الشاشة، عادي |
| `FP32 paused for memory` | الموديل انشال لأن الرام ضاق، ويرجع مع الجملة العربية الجاية |
| `fallback=FakeClassifier` | الموديل ما اشتغل، واستُخدم البديل |
| `FP32 disabled: stage=...` | الموديل توقف بعد خطأ لين يرجع الكيبورد يشتغل من جديد |

إذا وقف الموديل بعد خطأ، تقدرون ترجعونه بدون إعادة تشغيل:

```
adb shell am broadcast -a com.himatech.keyboard.DEBUG_FP32 --ez enabled true
```

## الاختبارات

`app/src/test` فيها **53 اختبار** في 9 ملفات (متى نحلل، استثناء الحقول، فلتر العربي، إن الـ event ما فيه نص، الفشل، مطابقة الـ tokenizer، قراءة الـ 15 مخرج). كلها نجحت في 14 أكتوبر 2026. شغّلوها: كلك يمين على `app/src/test` ← Run Tests.

مجلد `diagnostic/` تطبيق مستقل يفحص الموديل على الجوال ويقارنه بالكمبيوتر. ملفات الـ fixtures فيه مربوطة ببصمة موديل **FP32**، فما يشتغل على النسخة المكمّمة إلا إذا انعادت.

## الـ Quantization (مجلد `quantization/`)

| الملف | وش فيه |
|---|---|
| `quantize_int8.py` | يحوّل موديل FP32 إلى INT8: `quantize_dynamic(..., weight_type=QInt8, per_channel=True)` |
| `quant_eval.py` | يقيس الدقة على نفس الـ 2,792 جملة حقت الـ test (نفس تقسيمة الـ notebook) ويقارن FP32 مع INT8 |
| `measure_on_emulator.sh` | يكتب نفس الكلمات بالكيبورد على الـ emulator ويقيس وقت التحميل والتحليل والرام |
| `results/` | النتايج الخام (JSON و Logcat و meminfo)، ومنها نتيجة الإعداد الافتراضي per-tensor اللي جربناه ورفضناه (Macro-F1 نزل إلى 66.11%) |

**النتيجة (FP32 ← INT8):**

| | FP32 | INT8 |
|---|---|---|
| حجم الموديل | 651.6 MB | 164.0 MB |
| حجم التطبيق | 727.8 MB | 240.2 MB |
| الرام بعد التحميل | 1,053 MB | 334 MB |
| أول تحميل (emulator) | 14.2 ث | 3.0 ث |
| تحليل الرسالة (emulator) | 59 ms | 27 ms |
| دقة اختيار الـ Type | 94.84% | 94.70% |
| Macro-F1 (15 label) | 87.76% | 83.65% |

98.3% من جمل الـ test طلع لها نفس الـ Type في النسختين. التفاصيل في قسم 20.7 في ملف التوثيق.

لإعادة التكميم (Python مع `onnxruntime==1.20.1`):

```
python quantization/quantize_int8.py ../Pre-Quantization/app/src/main/assets/model.onnx app/src/main/assets/model.onnx
```

**تنبيه:** notebook التصدير `colab/HimaTech_Export_ONNX.ipynb` قديم: يكمّم بالإعداد الافتراضي (اللي رفضناه)، ويحسب بـ softmax لـ 13 Type. لا تستخدمونه للنسخة الحالية، استخدموا `quantize_int8.py`.

## الموديل

| | |
|---|---|
| الأساس | `UBC-NLP/MARBERTv2` |
| التدريب | `colab/Copy_of_HimaTech_MARBERTv2_Model.ipynb`، تقسيمة 80/20 ثابتة (11,166 / 2,792) |
| المخرجات | 13 Type + `Is_Aggressor` + `Is_Victim` |
| الـ Type | أعلى قيمة من الـ 13 (بدون حد أدنى للثقة حاليًا) |
| الـ Role | عتبة مؤقتة 0.5: إذا واحد بس فوقها ينعتمد، غير كذا `UNCLEAR` |
| المدخل | رسالة وحدة، light preprocessing، 128 token، بدون padding |

الثقة اللي تطلع في Logcat قيمة sigmoid **غير معايرة**، مو احتمال إن النتيجة صح.

