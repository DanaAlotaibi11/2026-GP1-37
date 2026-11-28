// ============================================================
// CHILD DEVICE FLOW — follows the Figma page "مسار جوال الطفل" (frames 01–04).
// 01 pairing code -> 02 consent -> 03 enable keyboard -> 04 you're protected.
// After pairing, the phone opens straight into 04 (child mode); leaving it needs the parent PIN.
// Copy is taken from the Figma frames as written.
// Uses the shared helpers (heading, small, panel, primaryButton, go, notice, C) from main.dart.
// ============================================================
import 'dart:async';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'keyboard_bridge.dart';
import 'main.dart';

const _soft = Color(0xFFE7EFFB); // soft blue behind icons (Figma icon circles)

/// Big round icon + title + subtitle: the header used by all four Figma frames.
Widget _hero(IconData icon, String title, String subtitle, {double size = 104, double iconSize = 48}) =>
  Column(children: [
    const SizedBox(height: 20),
    Container(width: size, height: size, decoration: const BoxDecoration(color: _soft, shape: BoxShape.circle),
      child: Icon(icon, size: iconSize, color: C.navy)),
    const SizedBox(height: 8),
    SizedBox(height: 40, child: Center(child: heading(title, size: 24))),
    const SizedBox(height: 8),
    Text(subtitle, textAlign: TextAlign.center, style: const TextStyle(fontSize: 15, color: C.muted, height: 1.6)),
    const SizedBox(height: 8),
  ]);

/// White card with a title/subtitle and a 44px icon tile (Figma 02 and 04 cards).
Widget _infoCard(IconData icon, String title, String subtitle, {VoidCallback? onTap}) => panel(
  padding: const EdgeInsets.all(15),
  child: InkWell(onTap: onTap, child: Row(children: [
    Container(width: 44, height: 44, decoration: BoxDecoration(color: _soft, borderRadius: BorderRadius.circular(12)),
      child: Icon(icon, size: 22, color: C.navy)),
    const SizedBox(width: 12),
    Expanded(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
      Text(title, style: const TextStyle(fontSize: 15, fontWeight: FontWeight.w700, color: C.ink)),
      small(subtitle, size: 12),
    ])),
  ])));

// ------------------------------------------------------------
// 01 · ربط جهاز الطفل
// ------------------------------------------------------------
class ChildPairPage extends StatefulWidget {
  const ChildPairPage({super.key});
  @override State<ChildPairPage> createState() => _ChildPairPageState();
}
class _ChildPairPageState extends State<ChildPairPage> {
  final form = GlobalKey<FormState>();
  final code = TextEditingController(), pin = TextEditingController();
  final focus = FocusNode();
  bool checking = false;
  @override void initState() { super.initState(); code.addListener(() => setState(() {})); }
  @override void dispose() { code.dispose(); pin.dispose(); focus.dispose(); super.dispose(); }

  /// Six boxes like the Figma frame; one hidden field underneath does the typing.
  Widget _boxes() {
    final digits = code.text;
    return GestureDetector(onTap: () => focus.requestFocus(), child: Stack(children: [
      Opacity(opacity: 0, child: SizedBox(height: 54, child: TextField(controller: code, focusNode: focus, autofocus: true,
        keyboardType: TextInputType.number, maxLength: 6, inputFormatters: [FilteringTextInputFormatter.digitsOnly],
        decoration: const InputDecoration(counterText: '')))),
      // Codes read left to right even in Arabic, so the boxes are laid out LTR.
      Directionality(textDirection: TextDirection.ltr, child: Row(mainAxisAlignment: MainAxisAlignment.center,
        children: List.generate(6, (i) {
          final filled = i < digits.length, current = i == digits.length && focus.hasFocus;
          return Container(width: 44, height: 54, margin: const EdgeInsets.symmetric(horizontal: 4),
            alignment: Alignment.center,
            decoration: BoxDecoration(color: Colors.white, borderRadius: BorderRadius.circular(12),
              border: Border.all(color: current ? C.navy : C.border, width: current ? 2 : 1)),
            child: filled
              ? Text(digits[i], style: const TextStyle(fontSize: 24, fontWeight: FontWeight.bold, color: C.navy))
              : current ? Container(width: 2, height: 24, color: C.navy) : null);
        }))),
    ]));
  }

  Future<void> _next() async {
    if (code.text.length != 6) { notice(context, 'رمز الربط مكوّن من 6 أرقام'); return; }
    if (!form.currentState!.validate()) return;
    setState(() => checking = true);
    // The code brings the child's name and age from the children the parent added (saved on this phone).
    // Next term the same lookup goes to the database.
    final child = await KeyboardBridge.findChildByCode(code.text);
    if (!mounted) return;
    setState(() => checking = false);
    if (child == null) { notice(context, 'رمز الربط غير صحيح'); return; }
    go(context, ChildConsentPage(childId: child.id, childName: child.name, age: child.age, parentPin: pin.text));
  }

  @override Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(title: const Text('ربط جهاز الطفل', style: TextStyle(fontSize: 18, fontWeight: FontWeight.w700))),
    body: SafeArea(child: Padding(padding: const EdgeInsets.fromLTRB(16, 8, 16, 20), child: Column(children: [
      Expanded(child: SingleChildScrollView(child: Form(key: form, child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          _hero(Icons.smartphone_outlined, 'اكتب رمز الربط', 'ستجد رمز الربط في تطبيق ولي الأمر',
            size: 96, iconSize: 44),
          const SizedBox(height: 16),
          _boxes(),
          const SizedBox(height: 22),
          const Text('رمز ولي الأمر (4 أرقام)'), const SizedBox(height: 8),
          TextFormField(controller: pin, keyboardType: TextInputType.number, obscureText: true, maxLength: 4,
            inputFormatters: [FilteringTextInputFormatter.digitsOnly],
            decoration: const InputDecoration(hintText: '••••', counterText: ''),
            validator: (v) => (v?.length ?? 0) != 4 ? 'أدخل 4 أرقام' : null),
          small('يلزم هذا الرمز للخروج من وضع الطفل على هذا الجهاز.', size: 11),
        ])))),
      const SizedBox(height: 12),
      checking ? const SizedBox(height: 50, child: Center(child: CircularProgressIndicator())) : primaryButton('ربط', _next),
      const SizedBox(height: 16),
      primaryButton('امسح الكود', () => notice(context, 'مسح الكود يأتي مع ربط الخادم.'), outlined: true),
    ]))));
}

// ------------------------------------------------------------
// 02 · موافقة الطفل
// ------------------------------------------------------------
class ChildConsentPage extends StatefulWidget {
  final String childId, childName, parentPin;
  final int age;
  const ChildConsentPage({super.key, required this.childId, required this.childName, required this.age,
    required this.parentPin});
  @override State<ChildConsentPage> createState() => _ChildConsentPageState();
}
class _ChildConsentPageState extends State<ChildConsentPage> {
  bool saving = false;

  Future<void> _agree() async {
    setState(() => saving = true);
    await KeyboardBridge.pairChild(childId: widget.childId,
      childName: widget.childName, age: widget.age, parentPin: widget.parentPin);
    if (!mounted) return;
    go(context, const EnableKeyboardPage(), replace: true);
  }

  @override Widget build(BuildContext context) => Scaffold(body: SafeArea(child: Padding(
    padding: const EdgeInsets.fromLTRB(16, 8, 16, 20),
    child: Column(children: [
      Expanded(child: ListView(children: [
        _hero(Icons.verified_user_outlined, 'أهلًا بك في حمايتك', 'لوحة مفاتيح ذكية تساعد على حماية طفلك أثناء الكتابة',
          size: 120, iconSize: 56),
        const SizedBox(height: 4),
        _infoCard(Icons.notifications_none, 'التنبيه عند رصد مؤشرات خطر مرتفعة', 'لمساعدتك على التدخل في الوقت المناسب'),
        const SizedBox(height: 12),
        _infoCard(Icons.visibility_off_outlined, 'خصوصية طفلك أولويتنا', 'نحلّل مؤشرات السلوك دون عرض المحادثات الكاملة'),
        const SizedBox(height: 12),
        _infoCard(Icons.lock_outline, 'تحليل النصوص على جهاز الطفل', 'دون إرسال النصوص للتحليل عبر الإنترنت'),
      ])),
      const SizedBox(height: 12),
      saving ? const SizedBox(height: 50, child: Center(child: CircularProgressIndicator())) : primaryButton('انطلق', _agree),
      const SizedBox(height: 12),
      small('بالمتابعة، فإنك تقرّ بالاطلاع على سياسة الخصوصية', size: 12),
    ]))));
}

// ------------------------------------------------------------
// 03 · تفعيل الكيبورد
// ------------------------------------------------------------
class EnableKeyboardPage extends StatefulWidget {
  const EnableKeyboardPage({super.key});
  @override State<EnableKeyboardPage> createState() => _EnableKeyboardPageState();
}
class _EnableKeyboardPageState extends State<EnableKeyboardPage> with WidgetsBindingObserver {
  KeyboardStatus status = const KeyboardStatus();
  bool openedSettings = false;
  Timer? poll;

  @override void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    _refresh();
    // The keyboard picker is a dialog, not a new screen, so poll while this page is open.
    poll = Timer.periodic(const Duration(seconds: 1), (_) => _refresh());
  }
  @override void dispose() { poll?.cancel(); WidgetsBinding.instance.removeObserver(this); super.dispose(); }
  @override void didChangeAppLifecycleState(AppLifecycleState s) { if (s == AppLifecycleState.resumed) _refresh(); }

  Future<void> _refresh() async {
    final s = await KeyboardBridge.status();
    if (mounted) setState(() => status = s);
  }

  void _openSettings() { setState(() => openedSettings = true); KeyboardBridge.openKeyboardSettings(); }

  Widget _step(int n, String text, bool done, VoidCallback? onTap) => Padding(
    padding: const EdgeInsets.only(bottom: 14),
    child: panel(padding: const EdgeInsets.symmetric(horizontal: 15, vertical: 13),
      child: InkWell(onTap: done ? null : onTap, child: Row(children: [
        Container(width: 28, height: 28, alignment: Alignment.center,
          decoration: BoxDecoration(color: done ? C.teal : _soft, shape: BoxShape.circle),
          child: done ? const Icon(Icons.check, size: 16, color: Colors.white)
            : Text('$n', style: const TextStyle(fontSize: 13, fontWeight: FontWeight.bold, color: C.navy))),
        const SizedBox(width: 12),
        Expanded(child: Text(text, style: TextStyle(fontSize: 15, color: done ? C.muted : C.ink,
          fontWeight: done ? FontWeight.w500 : FontWeight.w600))),
      ]))));

  @override Widget build(BuildContext context) {
    final step1 = openedSettings || status.keyboardEnabled;
    return Scaffold(body: SafeArea(child: Padding(padding: const EdgeInsets.fromLTRB(16, 8, 16, 20), child: Column(children: [
      // Step indicator "الخطوة 2 من 3": pairing, keyboard, done.
      Align(alignment: AlignmentDirectional.centerStart, child: small('الخطوة 2 من 3', size: 12)),
      const SizedBox(height: 6),
      Row(children: List.generate(3, (i) => Expanded(child: Container(height: 6,
        margin: EdgeInsetsDirectional.only(end: i < 2 ? 6 : 0),
        decoration: BoxDecoration(color: i < 2 ? C.navy : C.border, borderRadius: BorderRadius.circular(3)))))),
      Expanded(child: ListView(children: [
        _hero(Icons.keyboard_outlined, 'فعّل لوحة مفاتيح حمايتك', 'معك خطوة بخطوة'),
        const SizedBox(height: 6),
        _step(1, 'افتح إعدادات لوحة المفاتيح', step1, _openSettings),
        _step(2, 'فعّل «حمايتك» من القائمة', status.keyboardEnabled, _openSettings),
        _step(3, 'اختر «حمايتك» لوحةَ المفاتيح الافتراضية', status.keyboardSelected,
          status.keyboardEnabled ? KeyboardBridge.showKeyboardPicker : () => notice(context, 'فعّل "حمايتك" من القائمة أولًا')),
        Container(padding: const EdgeInsets.all(12), decoration: BoxDecoration(color: _soft, borderRadius: BorderRadius.circular(12)),
          child: Row(children: [
            const Icon(Icons.info_outline, size: 18, color: C.navy), const SizedBox(width: 10),
            Expanded(child: small('يمكنك استخدام حمايتك للكتابة في التطبيقات الأخرى', color: C.navy, size: 13)),
          ])),
      ])),
      const SizedBox(height: 12),
      primaryButton('افتح الإعدادات', () {
        if (!status.ready) { notice(context, 'أكمل الخطوات الثلاث أولًا'); return; }
        Navigator.of(context).pushAndRemoveUntil(
          MaterialPageRoute<void>(builder: (_) => const ChildProtectedPage()), (_) => false);
      }),
    ]))));
  }
}

// ------------------------------------------------------------
// 04 · أنت محمي (home of the child's phone)
// ------------------------------------------------------------
class ChildProtectedPage extends StatefulWidget {
  const ChildProtectedPage({super.key});
  @override State<ChildProtectedPage> createState() => _ChildProtectedPageState();
}
class _ChildProtectedPageState extends State<ChildProtectedPage> with WidgetsBindingObserver {
  KeyboardStatus status = const KeyboardStatus(keyboardEnabled: true, keyboardSelected: true, paired: true);
  DateTime checkedAt = DateTime.now();
  Timer? tick;

  @override void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    _refresh();
    tick = Timer.periodic(const Duration(seconds: 30), (_) => _refresh());
  }
  @override void dispose() { tick?.cancel(); WidgetsBinding.instance.removeObserver(this); super.dispose(); }
  @override void didChangeAppLifecycleState(AppLifecycleState s) { if (s == AppLifecycleState.resumed) _refresh(); }

  Future<void> _refresh() async {
    final s = await KeyboardBridge.status();
    if (mounted) setState(() { status = s; checkedAt = DateTime.now(); });
  }

  String get _lastCheck {
    final m = DateTime.now().difference(checkedAt).inMinutes;
    return m < 1 ? 'قبل دقيقة' : 'قبل $m دقائق';
  }

  Future<void> _parentArea() async {
    final ok = await askParentPin(context);
    if (!ok || !mounted) return;
    FocusManager.instance.primaryFocus?.unfocus();
    await Future<void>.delayed(const Duration(milliseconds: 300)); // let the dialog finish closing
    if (!mounted) return;
    showModalBottomSheet<void>(context: context, showDragHandle: true, builder: (sheet) => SafeArea(child: Padding(
      padding: const EdgeInsets.fromLTRB(20, 0, 20, 20), child: Column(mainAxisSize: MainAxisSize.min, children: [
        heading('خيارات ولي الأمر', size: 18), const SizedBox(height: 16),
        primaryButton('عرض التنبيهات على هذا الجهاز ', () {
          Navigator.pop(sheet); go(context, const MainShell());
        }),
        const SizedBox(height: 10),
        primaryButton('إلغاء ربط الجهاز', () async {
          Navigator.pop(sheet);
          await KeyboardBridge.unpairChild();
          if (!mounted) return;
          Navigator.of(context).pushAndRemoveUntil(
            MaterialPageRoute<void>(builder: (_) => const WelcomePage()), (_) => false);
        }, outlined: true),
      ]))));
  }

  Widget _row(String label, String value, {Color valueColor = C.ink}) => Padding(
    padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 12),
    child: Row(children: [
      Text(label, style: const TextStyle(fontSize: 15, color: C.muted)),
      const Spacer(),
      Text(value, style: TextStyle(fontSize: 15, fontWeight: FontWeight.w700, color: valueColor)),
    ]));

  @override Widget build(BuildContext context) {
    final ok = status.ready;
    return PopScope(canPop: false, child: Scaffold(body: SafeArea(child: Padding(
      padding: const EdgeInsets.fromLTRB(16, 8, 16, 20), child: Column(children: [
        Expanded(child: ListView(children: [
          ok
            ? _hero(Icons.verified_user_outlined, 'حمايتك مفعّل',
                '', size: 124, iconSize: 60)
            : _hero(Icons.gpp_maybe_outlined, 'الحماية متوقفة', 'لوحة مفاتيح حمايتك غير مفعّلة. فعّلها لبدء التحليل.',
                size: 124, iconSize: 60),
          const SizedBox(height: 6),
          Container(decoration: BoxDecoration(color: Colors.white, borderRadius: BorderRadius.circular(16),
            border: Border.all(color: C.border)), child: Column(children: [
              _row('لوحة المفاتيح', ok ? 'مفعّلة' : 'غير مفعّلة', valueColor: ok ? C.teal : C.red),
              const Divider(height: 1, color: C.border),
              _row('مرتبط مع', status.paired ? 'جهاز ولي الأمر' : 'غير مرتبط'),
              const Divider(height: 1, color: C.border),
              _row('آخر فحص', _lastCheck),
            ])),
          const SizedBox(height: 14),
          _infoCard(Icons.phone_outlined, 'هل تحتاج إلى مساعدة؟', 'يمكنك التواصل مع خط مساندة الطفل على الرقم 116111',
            onTap: () => KeyboardBridge.openDialer('116111')),
        ])),
        const SizedBox(height: 12),
        ok
          ? primaryButton('خيارات ولي الأمر', _parentArea, outlined: true)
          : primaryButton('إعادة تفعيل الكيبورد', () => go(context, const EnableKeyboardPage())),
      ])))));
  }
}

/// Asks for the 4-digit parent PIN set at pairing. Returns true if it matches.
Future<bool> askParentPin(BuildContext context) async {
  final entered = await showDialog<String>(context: context, builder: (_) => const _ParentPinDialog());
  if (entered == null) return false;
  final ok = await KeyboardBridge.checkParentPin(entered);
  if (!ok && context.mounted) notice(context, 'الرمز غير صحيح');
  return ok;
}

/// Owns its own controller, so it is disposed only after the dialog has fully closed.
/// (Disposing it right after showDialog returned crashed while the close animation was still running.)
class _ParentPinDialog extends StatefulWidget {
  const _ParentPinDialog();
  @override State<_ParentPinDialog> createState() => _ParentPinDialogState();
}
class _ParentPinDialogState extends State<_ParentPinDialog> {
  final controller = TextEditingController();
  @override void dispose() { controller.dispose(); super.dispose(); }
  @override Widget build(BuildContext context) => AlertDialog(
    title: const Text('رمز ولي الأمر'),
    content: TextField(controller: controller, autofocus: true, obscureText: true, maxLength: 4,
      keyboardType: TextInputType.number, inputFormatters: [FilteringTextInputFormatter.digitsOnly],
      decoration: const InputDecoration(hintText: '••••', counterText: '')),
    actions: [
      TextButton(onPressed: () => Navigator.pop(context), child: const Text('إلغاء')),
      FilledButton(onPressed: () => Navigator.pop(context, controller.text), child: const Text('تأكيد')),
    ]);
}
