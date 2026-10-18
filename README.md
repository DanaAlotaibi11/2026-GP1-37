كيبورد HimaTech
كيبورد أندرويد بـ Kotlin، عربي وإنجليزي، يحلل اللي يكتبه الطفل على الجوال نفسه بنموذج MARBERTv2، ويطلع نوع الخطر (Type) ودور الطفل (Role) بدون ما يطلع أي نص من الجهاز.

الحالة الحالية: نسخة تجريبية (diagnostic). النتيجة تنطبع في Logcat بس، وما ينرسل أي event ولا تنبيه للأهل لين نعاير حدود الثقة والدور.

وش فيه
الجزء	الملف
الكيبورد: عربي، إنجليزي، أرقام ورموز، إيموجي، تبديل لغة، حذف مستمر، ضغطة طويلة للهمزات (ا ← أ إ آ) والأرقام العربية	HimaKeyboardService.kt, KeyboardView.kt, Layouts.kt
الحقول اللي ما تنقرا أبدًا: كلمات المرور، الإيميل، الروابط، الأسماء، العناوين، الأرقام، والتصفح الخفي	InputPolicy.kt
متى نحلل: بعد 300ms من مسافة أو علامة ترقيم، أو إذا وقف الطفل 4 ثواني، أو أرسل، أو طلع من الحقل. مو مع كل حرف	analysis/MessageTracker.kt, TextBoundary.kt
فلتر اللغة: النص اللي ما فيه حروف عربية ما يروح للنموذج	TextBoundary.kt
التحليل في thread ثاني، ونحتفظ بآخر نص بس، والنص ينرمى بعده حتى لو فشل	analysis/AnalysisPipeline.kt
تجهيز النص نفس التدريب (light preprocessing)	analysis/TextPreprocessor.kt
النموذج: MARBERTv2 INT8 بـ ONNX Runtime، و tokenizer بـ Kotlin	onnx/OnnxClassifier.kt, onnx/WordPieceTokenizer.kt
تحويل الـ 15 مخرج إلى Type و Role	onnx/MarbertOutputDecoder.kt
إدارة النموذج: يتحمل عند أول نص عربي، وإذا الرام ما كفى يرجع للنموذج الوهمي	onnx/ExperimentalClassifier.kt, MemoryPressurePolicy.kt
نموذج وهمي (بديل احتياطي)	analysis/FakeClassifier.kt
شكل الـ event: بدون نص ولا اسم التطبيق، والوقت مقرّب للساعة (جاهز، بس مو مفعّل)	analysis/RiskEvent.kt
السياق: آخر 5 رسائل في نفس التطبيق، بالذاكرة بس، تنتهي بعد 10 دقايق (جاهز لنسخة نموذج بسياق، مو مستخدم الحين)	analysis/ContextBuffer.kt
الكيبورد يقرأ حقل الكتابة حق الطفل بس، مو المحادثة اللي على الشاشة.

النموذج
MARBERTv2 مدرّب على داتاسيت HimaTech، multi-label بـ 15 مخرج: 13 Type، و Is_Aggressor، و Is_Victim.
الـ Type: أعلى واحد من الـ 13.
الدور: إذا واحد بس من Is_Aggressor و Is_Victim فوق 0.5 ناخذه، وإذا الاثنين أو ولا واحد فالدور UNCLEAR. الحد 0.5 مؤقت.
المدخل: رسالة وحدة بدون سياق، 128 token، بدون padding، نفس التدريب.
INT8: النموذج مضغوط (per-channel dynamic quantization). حجمه 164MB بدل 651.6MB.
FP32 (الأصلي)	INT8 (الحالي)
حجم النموذج	651.6 MB	164 MB
حجم التطبيق	727.8 MB	240 MB
الرام بعد التحميل	1,053 MB	334 MB
أول تحميل (emulator)	14.2 ث	3.0 ث
تحليل الرسالة (emulator)	59 ms	27 ms
دقة اختيار الـ Type	94.84%	94.70%
Macro-F1	87.76%	83.65%
سكربتات الـ Quantization والقياس ونتايجها في مجلد quantization/.

التشغيل
Android Studio ← File ← Open ← اختاروا مجلد المشروع نفسه (HimaTech-Share-INT8)، مو app ولا diagnostic.
انتظروا Gradle sync (أول مرة يحتاج نت).
model.onnx موجود في app/src/main/assets، ما يحتاج تنزلون شي.
شغلوه على emulator رامه 4GB أو أكثر (Pixel 6، Android 13 جربناه) أو جوال حقيقي.
افتحوا تطبيق HimaTech واضغطوا «١. تفعيل الكيبورد» بعدين «٢. اختيار الكيبورد».
في Logcat اكتبوا في الفلتر: tag:HimaTechAI
اكتبوا جملة عربية وبعدها مسافة. المفروض تطلع:
keyboard analysis ready
Arabic boundary submitted
session loaded (أول مرة حوالي 3 ثواني)
Type=... Role=... confidence=...
جملة للتأكد: إذا قلت لأحد عني والله لأوريك وبعدها مسافة. المفروض يطلع Type=Threatening و Role=AGGRESSOR.

إذا ما اشتغل:

طلع paused for memory أو fallback=FakeClassifier: الرام الفاضي ما يكفي. سكروا تطبيقات أو كبروا رام الـ emulator.
ما طلع شي أبد: تأكدوا إن النص فيه حروف عربية، وإن الحقل مو باسورد أو إيميل.
اختبارات
app/src/test فيها 53 اختبار في 9 ملفات: متى نحلل، إن الـ event ما فيه نص، الحقول المستثناة وفلتر العربي، مطابقة الـ tokenizer مع Hugging Face، قراءة الـ 15 مخرج، والرجوع للنموذج الوهمي عند الخطأ. شغلوها: كليك يمين على app/src/test ← Run Tests.

مجلد diagnostic/ تطبيق أندرويد منفصل يتأكد إن النموذج على الجوال يعطي نفس أرقام الكمبيوتر (11 جملة، أكبر فرق 0.0000005).

الخصوصية
النص بالذاكرة بس، ما ينكتب في أي ملف، وما ينطبع في Logcat (نطبع طوله والنتيجة بس).
التطبيق ما يطلب صلاحية الإنترنت.
حدود «مسح النص»: Kotlin ما يقدر يصفّر الـ String في الذاكرة. اللي نسويه إننا ما نحتفظ بأي مرجع له، والـ GC يشيله. اكتبوها كذا في التقرير بدل «يُحذف فورًا».
الاستثناء يعتمد على التطبيق: لو تطبيق عرّف حقل باسورد كنص عادي، الكيبورد بيتعامل معه كنص عادي.