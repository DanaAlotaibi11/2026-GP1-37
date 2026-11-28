import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'dart:math' as math;
import 'alerts_repository.dart';
import 'child_flow.dart';
import 'children_repository.dart';
import 'keyboard_bridge.dart';
void main() => runApp(const HimaTechApp());

// ============================================================
// APP COLORS
// Shared colors used across the application.
// ============================================================
class C {
  static const navy = Color(0xFF1D4E89);
  static const deep = Color(0xFF173A69);
  static const teal = Color(0xFF0EA5A4);
  static const bg = Color(0xFFF5F7FB);
  static const border = Color(0xFFE2E8F0);
  static const muted = Color(0xFF64748B);
  static const ink = Color(0xFF111B31);
  static const red = Color(0xFFDC2626);
  static const orange = Color(0xFFEA580C);
}

// ============================================================
// APP SETUP
// MaterialApp theme, Arabic localization, and initial screen.
// ============================================================
class HimaTechApp extends StatelessWidget {
  const HimaTechApp({super.key});
  @override
  Widget build(BuildContext context) => MaterialApp(
    title: 'حمايتك', debugShowCheckedModeBanner: false,
    locale: const Locale('ar'), supportedLocales: const [Locale('ar')],
    localizationsDelegates: const [
      GlobalMaterialLocalizations.delegate, GlobalWidgetsLocalizations.delegate,
      GlobalCupertinoLocalizations.delegate,
    ],
    theme: ThemeData(useMaterial3: true, scaffoldBackgroundColor: C.bg,
      colorScheme: ColorScheme.fromSeed(seedColor: C.navy),
      appBarTheme: const AppBarTheme(backgroundColor: C.bg, surfaceTintColor: Colors.transparent, centerTitle: false),
      inputDecorationTheme: InputDecorationTheme(filled: true, fillColor: Colors.white,
        contentPadding: const EdgeInsets.symmetric(horizontal: 16, vertical: 15),
        border: OutlineInputBorder(borderRadius: BorderRadius.circular(13), borderSide: const BorderSide(color: C.border)),
        enabledBorder: OutlineInputBorder(borderRadius: BorderRadius.circular(13), borderSide: const BorderSide(color: C.border)),
      ),
    ),
    home: const SplashPage(),
  );
}

// ============================================================
// SHARED NAVIGATION
// Reusable animated navigation between screens.
// ============================================================
void go(BuildContext context, Widget page, {bool replace = false}) {
  final route = PageRouteBuilder<void>(pageBuilder: (_, animation, __) => page,
      transitionDuration: const Duration(milliseconds: 340),
      transitionsBuilder: (_, a, __, child) => FadeTransition(opacity: a,
          child: SlideTransition(position: Tween(begin: const Offset(.07, .03), end: Offset.zero)
              .animate(CurvedAnimation(parent: a, curve: Curves.easeOutCubic)), child: child)));
  if (replace) { Navigator.of(context).pushReplacement(route); } else { Navigator.of(context).push(route); }
}

// ============================================================
// SHARED UI COMPONENTS
// Reusable logo, text, cards, buttons, and snackbars.
// ============================================================
Widget logo({double size = 110, bool white = false}) => Container(
  width: size, height: size, padding: EdgeInsets.all(size * .055),
  decoration: BoxDecoration(color: white ? Colors.white : Colors.transparent,
      borderRadius: BorderRadius.circular(size * .24)),
  child: Image.asset('assets/images/logo.png', fit: BoxFit.contain),
);

Widget heading(String title, {double size = 21, Color color = C.ink}) =>
    Text(title, style: TextStyle(fontSize: size, fontWeight: FontWeight.w800, color: color));
Widget small(String text, {Color color = C.muted, double size = 12}) =>
    Text(text, style: TextStyle(fontSize: size, color: color, height: 1.6));
Widget panel({required Widget child, EdgeInsets? padding}) => Container(
    padding: padding ?? const EdgeInsets.all(15),
    decoration: BoxDecoration(color: Colors.white, borderRadius: BorderRadius.circular(16),
        border: Border.all(color: C.border)), child: child);
Widget primaryButton(String text, VoidCallback onPressed, {bool outlined = false}) => SizedBox(
    width: double.infinity, height: 50,
    child: outlined ? OutlinedButton(onPressed: onPressed,
        style: OutlinedButton.styleFrom(side: const BorderSide(color: C.border), backgroundColor: Colors.white),
        child: Text(text, style: const TextStyle(color: C.navy, fontWeight: FontWeight.w700))) :
    FilledButton(onPressed: onPressed,
        style: FilledButton.styleFrom(backgroundColor: C.navy, shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12))),
        child: Text(text, style: const TextStyle(fontWeight: FontWeight.w700))));
void notice(BuildContext context, String text) => ScaffoldMessenger.of(context)
    .showSnackBar(SnackBar(content: Text(text), behavior: SnackBarBehavior.floating));



// ============================================================
// PAGE 1: SPLASH SCREEN
// Animated HimaTech logo, text, and wave background.
// ============================================================
class SplashPage extends StatefulWidget {
  const SplashPage({super.key});

  @override
  State<SplashPage> createState() => _SplashPageState();
}

class _SplashPageState extends State<SplashPage>
    with SingleTickerProviderStateMixin {
  late final AnimationController _controller;
  late final Animation<double> _logoScale;
  late final Animation<double> _logoFade;
  late final Animation<double> _titleFade;

  @override
  void initState() {
    super.initState();

    _controller = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 4500),
    );

    _logoScale = Tween<double>(
      begin: 0.92,
      end: 1.0,
    ).animate(
      CurvedAnimation(
        parent: _controller,
        curve: const Interval(
          0.0,
          0.35,
          curve: Curves.easeOutCubic,
        ),
      ),
    );

    // Keep the logo visible from the first Flutter frame.
    _logoFade = const AlwaysStoppedAnimation<double>(1.0);

    // Avoid an empty navy screen while waiting for the title.
    _titleFade = const AlwaysStoppedAnimation<double>(1.0);

    _controller.addStatusListener((status) {
      if (status == AnimationStatus.completed && mounted) _openStart();
    });
  }

  bool _started = false;

  // Start the arc only after the logo is decoded, so the first slow frames
  // do not consume part of the 4.5 s animation.
  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    if (_started) return;
    _started = true;
    precacheImage(const AssetImage('assets/images/logo.png'), context)
        .whenComplete(() {
      if (!mounted) return;
      WidgetsBinding.instance.addPostFrameCallback((_) {
        if (mounted) _controller.forward(from: 0.0);
      });
    });
  }

  /// A paired child phone opens straight into child mode; everyone else sees the welcome screen.
  Future<void> _openStart() async {
    final paired = (await KeyboardBridge.status()).paired;
    if (!mounted) return;
    final Widget start = paired ? const ChildProtectedPage() : const WelcomePage();
    Navigator.of(context).pushReplacement(
      PageRouteBuilder(
        pageBuilder: (_, animation, secondaryAnimation) => start,
        transitionDuration: const Duration(milliseconds: 650),
        transitionsBuilder: (_, animation, secondaryAnimation, child) =>
            FadeTransition(opacity: animation, child: child),
      ),
    );
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: SizedBox.expand(
        child: Stack(
          fit: StackFit.expand,
          children: [
            Positioned.fill(
              child: HimaArcBackground(progress: _controller),
            ),
            SafeArea(
              child: SizedBox(
                width: double.infinity,
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.center,
                  children: [
                    const Spacer(flex: 3),

                    // The arc is drawn around the logo itself, with room between them,
                    // so it never crosses the "HimaTech" text of the logo.
                    SizedBox(
                      width: 330,
                      height: 330,
                      child: Stack(
                        alignment: Alignment.center,
                        children: [
                          Positioned.fill(
                            child: AnimatedBuilder(
                              animation: _controller,
                              builder: (context, _) => CustomPaint(painter: HimaRingPainter(_controller.value)),
                            ),
                          ),
                          FadeTransition(
                            opacity: _logoFade,
                            child: ScaleTransition(
                              scale: _logoScale,
                              child: Container(
                                width: 225,
                                height: 225,
                                decoration: BoxDecoration(
                                  shape: BoxShape.circle,
                                  boxShadow: [
                                    BoxShadow(
                                      color: const Color(0xFF26C3CE).withValues(alpha: 0.16),
                                      blurRadius: 65,
                                      spreadRadius: 8,
                                    ),
                                  ],
                                ),
                                child: Image.asset(
                                  'assets/images/logo.png',
                                  fit: BoxFit.contain,
                                ),
                              ),
                            ),
                          ),
                        ],
                      ),
                    ),

                    const SizedBox(height: 38),

                    // "حمايتك — أطمئن، أحمي وأكثر..." as one image (assets/images/text_intro.png).
                    FadeTransition(
                      opacity: _titleFade,
                      child: Padding(
                        padding: const EdgeInsets.symmetric(horizontal: 32),
                        child: Image.asset(
                          'assets/images/text_intro.png',
                          width: 320,
                          fit: BoxFit.contain,
                        ),
                      ),
                    ),

                    const Spacer(flex: 3),

                    const SizedBox(height: 42),
                  ],
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}


// Gentle brand-arc animation, inspired by the curved stroke in the HimaTech logo.
// The existing wave classes below are retained for compatibility with other screens.
// Share the splash controller so the arc and logo are synchronized.
class HimaArcBackground extends StatelessWidget {
  const HimaArcBackground({super.key, required this.progress});

  final Animation<double> progress;

  @override
  Widget build(BuildContext context) => AnimatedBuilder(
    animation: progress,
    builder: (context, _) => CustomPaint(
      painter: HimaArcPainter(progress.value),
      child: const SizedBox.expand(),
    ),
  );
}

class HimaArcPainter extends CustomPainter {
  const HimaArcPainter(this.progress);
  final double progress;

  @override
  void paint(Canvas canvas, Size size) {
    final rect = Offset.zero & size;
    canvas.drawRect(
      rect,
      Paint()
        ..shader = const LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [Color(0xFF08172C), Color(0xFF102B4B), Color(0xFF10253C)],
        ).createShader(rect),
    );

  }

  @override
  bool shouldRepaint(covariant HimaArcPainter oldDelegate) =>
      oldDelegate.progress != progress;
}

/// The brand arc around the splash logo; fills the box it is given.
class HimaRingPainter extends CustomPainter {
  const HimaRingPainter(this.progress);
  final double progress;

  @override
  void paint(Canvas canvas, Size size) {
    const stroke = 2.8;
    final center = Offset(size.width / 2, size.height / 2);
    final radius = math.min(size.width, size.height) / 2 - stroke;
    final arcRect = Rect.fromCircle(center: center, radius: radius);

    final eased = Curves.linear.transform(
      progress.clamp(0.0, 1.0),
    );

    final arc = Paint()
      ..style = PaintingStyle.stroke
      ..strokeWidth = stroke
      ..strokeCap = StrokeCap.round
      ..shader = const SweepGradient(
        colors: [
          Color(0xFF475C9A),
          Color(0xFF36B5D0),
          Color(0xFF66D8D5),
          Color(0xFF475C9A),
        ],
      ).createShader(arcRect);
    // A single gently drawn open arc, rather than animated water waves.
    canvas.drawArc(arcRect, -2.65, 2 * math.pi * eased, false, arc);
  }

  @override
  bool shouldRepaint(covariant HimaRingPainter oldDelegate) =>
      oldDelegate.progress != progress;
}

// ============================================================
// SPLASH ANIMATION: MOVING WAVES
// Continuously animates the decorative background.
// ============================================================
class AnimatedWaveBackground extends StatefulWidget {
  const AnimatedWaveBackground({super.key});

  @override
  State<AnimatedWaveBackground> createState() =>
      _AnimatedWaveBackgroundState();
}

class _AnimatedWaveBackgroundState extends State<AnimatedWaveBackground>
    with SingleTickerProviderStateMixin {
  late final AnimationController _waveController;

  @override
  void initState() {
    super.initState();
    _waveController = AnimationController(
      vsync: this,
      duration: const Duration(seconds: 7),
    )..repeat();
  }

  @override
  void dispose() {
    _waveController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return AnimatedBuilder(
      animation: _waveController,
      builder: (context, child) {
        return CustomPaint(
          painter: WavePainter(_waveController.value),
          child: const SizedBox.expand(),
        );
      },
    );
  }
}

// ============================================================
// SPLASH ANIMATION: WAVE DRAWING
// Draws the blue background and moving teal wave layers.
// ============================================================
class WavePainter extends CustomPainter {
  final double progress;

  WavePainter(this.progress);

  @override
  void paint(Canvas canvas, Size size) {
    final background = Paint()
      ..shader = const LinearGradient(
        begin: Alignment.topLeft,
        end: Alignment.bottomRight,
        colors: [
          Color(0xFF102C55),
          Color(0xFF18538B),
          Color(0xFF087E91),
        ],
      ).createShader(Offset.zero & size);

    canvas.drawRect(Offset.zero & size, background);

    final waves = [
      (
      color: const Color(0xFF29B8C1).withValues(alpha: 0.30),
      baseline: 0.68,
      amplitude: 38.0,
      phase: 0.0,
      ),
      (
      color: const Color(0xFF70E0DD).withValues(alpha: 0.22),
      baseline: 0.76,
      amplitude: 48.0,
      phase: 2.0,
      ),
      (
      color: const Color(0xFF0A426E).withValues(alpha: 0.40),
      baseline: 0.85,
      amplitude: 28.0,
      phase: 4.0,
      ),
    ];

    for (final wave in waves) {
      final path = Path();
      final phase = progress * 6.28318530718 + wave.phase;

      for (double x = 0; x <= size.width; x += 4) {
        final y = size.height * wave.baseline +
            wave.amplitude *
                _sin(x / size.width * 6.28318530718 + phase);

        if (x == 0) {
          path.moveTo(x, y);
        } else {
          path.lineTo(x, y);
        }
      }

      path
        ..lineTo(size.width, size.height)
        ..lineTo(0, size.height)
        ..close();

      canvas.drawPath(
        path,
        Paint()..color = wave.color,
      );
    }
  }

  double _sin(double value) {
    return math.sin(value);
  }

  @override
  bool shouldRepaint(covariant WavePainter oldDelegate) =>
      oldDelegate.progress != progress;
}






// ============================================================
// PAGE 2: WELCOME SCREEN
// Entry choices: log in, create parent account, or link child device.
// ============================================================
class WelcomePage extends StatelessWidget {
  const WelcomePage({super.key});
  @override Widget build(BuildContext context) => Scaffold(body: SafeArea(child: Padding(
      padding: const EdgeInsets.fromLTRB(20, 24, 20, 20),
      child: Column(children: [
        const Spacer(), logo(size: 135), const SizedBox(height: 7),

        const SizedBox(height: 48), heading('مرحبًا بك في حمايتك!', size: 21),
        const SizedBox(height: 7), small('كيف ترغب في البدء؟'), const SizedBox(height: 30),
        actionTile(context, 'تسجيل الدخول', 'لديك حساب بالفعل', Icons.person_outline,
                () => go(context, const LoginPage())),
        const SizedBox(height: 10),
        actionTile(context, 'إنشاء حساب ولي الأمر', 'لإنشاء حساب جديد', Icons.person_add_alt_1_outlined,
                () => go(context, const SignupPage()), iconColor: C.teal),
        const SizedBox(height: 10),
        actionTile(context, 'ربط جهاز الطفل', 'أدخل رمز الربط من تطبيق ولي الأمر', Icons.phone_android_outlined,
                () => go(context, const ChildPairPage()), iconColor: Colors.green),
        const Spacer(),
        Container(padding: const EdgeInsets.all(13), decoration: BoxDecoration(color: const Color(0xFFE7EFFB), borderRadius: BorderRadius.circular(12)),
            child: small('لربط جهاز الطفل، استخدم الرمز الذي يظهر في تطبيق ولي الأمر.', color: C.navy)),
      ],
      ))));
}
// ============================================================
// WELCOME UI HELPER
// Reusable navigation tile for the welcome and other screens.
// ============================================================
Widget actionTile(BuildContext context, String title, String subtitle, IconData icon,
    VoidCallback tap, {Color iconColor = C.navy}) => panel(child: InkWell(onTap: tap,
    child: Row(children: [
      Container(padding: const EdgeInsets.all(10), decoration: BoxDecoration(
          color: iconColor.withValues(alpha: .10), borderRadius: BorderRadius.circular(12)),
          child: Icon(icon, color: iconColor)), const SizedBox(width: 12),
      Expanded(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Text(title, style: const TextStyle(fontWeight: FontWeight.w700, color: C.ink)), small(subtitle, size: 11),
      ])), const Icon(Icons.chevron_left, color: C.muted),
    ])));




// ============================================================
// PAGE 3: LOGIN SCREEN
// Parent login form; checks the account saved on this phone at sign-up (Firebase next term).
// ============================================================
class LoginPage extends StatefulWidget {
  const LoginPage({super.key});
  @override State<LoginPage> createState() => _LoginPageState();
}
class _LoginPageState extends State<LoginPage> {
  final form = GlobalKey<FormState>();
  final email = TextEditingController(); final password = TextEditingController();
  bool hidden = true;
  @override void dispose() { email.dispose(); password.dispose(); super.dispose(); }
  @override Widget build(BuildContext context) => Scaffold(body: SafeArea(child: SingleChildScrollView(
    padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 38),
    child: Form(key: form, child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      const SizedBox(height: 30), Center(child: logo(size: 115)), const SizedBox(height: 8),
      Center(child: heading('حمايتك', size: 28)), const SizedBox(height: 5),
      Center(child: small('حماية أذكى، وخصوصية أكبر')), const SizedBox(height: 55),
      const Text('البريد الإلكتروني'), const SizedBox(height: 8),
      TextFormField(controller: email, keyboardType: TextInputType.emailAddress, textDirection: TextDirection.ltr,
          decoration: const InputDecoration(hintText: 'example@mail.com', prefixIcon: Icon(Icons.mail_outline)),
          validator: (v) => v == null || !v.contains('@') ? 'أدخل بريدًا إلكترونيًا صحيحًا' : null),
      const SizedBox(height: 22), const Text('كلمة المرور'), const SizedBox(height: 8),
      TextFormField(controller: password, obscureText: hidden,
          decoration: InputDecoration(hintText: '••••••••', prefixIcon: const Icon(Icons.lock_outline),
              suffixIcon: IconButton(onPressed: () => setState(() => hidden = !hidden),
                  icon: Icon(hidden ? Icons.visibility_outlined : Icons.visibility_off_outlined))),
          validator: (v) => (v?.length ?? 0) < 8 ? 'يجب أن تتكون كلمة المرور من 8 أحرف على الأقل' : null),
      Align(alignment: Alignment.centerLeft, child: TextButton(onPressed: () => notice(context, 'استعادة كلمة المرور تحتاج ربط خدمة المصادقة.'),
          child: const Text('نسيت كلمة المرور؟'))),
      const SizedBox(height: 16), primaryButton('تسجيل الدخول', () async {
        if (!form.currentState!.validate()) return;
        final ok = await KeyboardBridge.login(email.text, password.text);
        if (!context.mounted) return;
        if (!ok) { notice(context, 'البريد الإلكتروني أو كلمة المرور غير صحيحة'); return; }
        go(context, const MainShell(), replace: true);
      }), const SizedBox(height: 12), primaryButton('إنشاء حساب جديد', () => go(context, const SignupPage()), outlined: true),
      const SizedBox(height: 24), Center(child: small('الحساب محفوظ على هذا الجهاز فقط حاليًا.')),
    ])),
  )));
}




// ============================================================
// PAGE 4: SIGNUP SCREEN
// Parent registration form; saves the account on this phone (Firebase next term).
// ============================================================
class SignupPage extends StatefulWidget {
  const SignupPage({super.key});
  @override State<SignupPage> createState() => _SignupPageState();
}
class _SignupPageState extends State<SignupPage> {
  final form = GlobalKey<FormState>();
  final name = TextEditingController(), email = TextEditingController(), phone = TextEditingController();
  final pass = TextEditingController(), confirm = TextEditingController();
  bool agree = false;
  @override void dispose() { for (final c in [name,email,phone,pass,confirm]) { c.dispose(); } super.dispose(); }
  Widget field(String label, TextEditingController c, String hint, {bool secret = false, TextInputType? type}) =>
      Padding(padding: const EdgeInsets.only(bottom: 15), child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Text(label), const SizedBox(height: 7), TextFormField(controller: c, obscureText: secret,
            keyboardType: type, textDirection: type == TextInputType.emailAddress ? TextDirection.ltr : null,
            decoration: InputDecoration(hintText: hint),
            validator: (v) => v == null || v.trim().isEmpty ? 'هذا الحقل مطلوب' :
            secret && v.length < 8 ? '8 أحرف على الأقل' :
            type == TextInputType.emailAddress && !v.contains('@') ? 'بريد إلكتروني غير صحيح' : null),
      ]));
  @override Widget build(BuildContext context) => Scaffold(appBar: AppBar(title: const Text('إنشاء حساب ولي أمر')),
      body: SafeArea(child: SingleChildScrollView(padding: const EdgeInsets.all(22),
        child: Form(key: form, child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          small('أنشئ حسابك للبدء في إعداد حماية أطفالك'), const SizedBox(height: 24),
          field('الاسم', name, 'مثال: نورة محمد'),
          field('البريد الإلكتروني', email, 'example@mail.com', type: TextInputType.emailAddress),
          field('رقم الجوال', phone, '05xxxxxxxx', type: TextInputType.phone),
          field('كلمة المرور', pass, '8 أحرف أو أكثر', secret: true),
          field('تأكيد كلمة المرور', confirm, 'أعد كتابة كلمة المرور', secret: true),
          CheckboxListTile(value: agree, controlAffinity: ListTileControlAffinity.leading,
              contentPadding: EdgeInsets.zero, title: const Text('أوافق على الشروط وسياسة الخصوصية', style: TextStyle(fontSize: 13)),
              onChanged: (v) => setState(() => agree = v ?? false)),
          const SizedBox(height: 10), primaryButton('إنشاء الحساب', () async {
            if (!form.currentState!.validate()) return;
            if (pass.text != confirm.text) { notice(context, 'كلمتا المرور غير متطابقتين'); return; }
            if (!agree) { notice(context, 'يرجى الموافقة على الشروط أولًا'); return; }
            final ok = await KeyboardBridge.createAccount(name: name.text, email: email.text,
                phone: phone.text, password: pass.text);
            if (!context.mounted) return;
            if (!ok) { notice(context, 'تعذّر إنشاء الحساب، حاول مرة أخرى'); return; }
            notice(context, 'تم إنشاء الحساب');
            go(context, const LinkDevicePage());
          }), const SizedBox(height: 12), Center(child: TextButton(onPressed: () => go(context, const LoginPage()),
              child: const Text('لديك حساب بالفعل؟ سجّل الدخول'))),
        ])),
      )));
}

// ============================================================
// PAGE 5: LINK CHILD DEVICE
// Displays a demo pairing code and QR placeholder.
// ============================================================
class LinkDevicePage extends StatefulWidget {
  final ChildProfile? child; // null: pick from the saved children
  const LinkDevicePage({super.key, this.child});
  @override State<LinkDevicePage> createState() => _LinkDevicePageState();
}
class _LinkDevicePageState extends State<LinkDevicePage> {
  bool copied = false;
  String? selectedId;
  @override void initState() { super.initState(); selectedId = widget.child?.id; ChildrenRepository.instance.refresh(); }
  @override Widget build(BuildContext context) => Scaffold(appBar: AppBar(title: const Text('ربط جهاز الطفل')),
      body: SafeArea(child: ValueListenableBuilder<List<ChildProfile>>(valueListenable: ChildrenRepository.instance.items,
          builder: (context, children, _) {
            final list = children.isEmpty && widget.child != null ? [widget.child!] : children;
            if (list.isEmpty) {
              return Padding(padding: const EdgeInsets.all(20), child: Column(children: [
                const SizedBox(height: 40), small('أضف طفلًا أولًا ليظهر رمز الربط الخاص به.'), const SizedBox(height: 20),
                primaryButton('إضافة طفل', () => go(context, const ChildFormPage())),
              ]));
            }
            final child = list.firstWhere((c) => c.id == selectedId, orElse: () => list.last);
            return Padding(padding: const EdgeInsets.all(20), child: Column(children: [
              small('افتح تطبيق حمايتك على جهاز الطفل، وأدخل رمز الربط التالي.'), const SizedBox(height: 24),
              if (list.length > 1) ...[Wrap(spacing: 7, children: [for (final c in list) ChoiceChip(label: Text(c.name),
                  selected: c.id == child.id, onSelected: (_) => setState(() { selectedId = c.id; copied = false; }))]),
                const SizedBox(height: 12)],
              panel(child: Column(children: [const Text('رمز الربط', style: TextStyle(fontWeight: FontWeight.bold)),
                const SizedBox(height: 20), Directionality(textDirection: TextDirection.ltr, child: Row(mainAxisAlignment: MainAxisAlignment.spaceEvenly,
                    children: child.code.split('').map((e) => Container(width: 42, height: 52,
                        alignment: Alignment.center, decoration: BoxDecoration(border: Border.all(color: C.border),
                            borderRadius: BorderRadius.circular(10)),
                        child: Text(e, style: const TextStyle(color: C.navy, fontSize: 23, fontWeight: FontWeight.bold)))).toList())),
                const SizedBox(height: 16), small('رمز ربط ${child.name}'),
              ])), const SizedBox(height: 22), small('أو امسح رمز QR من جهاز الطفل'),
              const SizedBox(height: 12), panel(child: const SizedBox(width: 150, height: 150,
                  child: Center(child: Icon(Icons.qr_code_2, size: 130, color: C.ink)))),
              const SizedBox(height: 16), primaryButton(copied ? 'تم نسخ الرمز' : 'نسخ الرمز', () async {
                await Clipboard.setData(ClipboardData(text: child.code));
                if (mounted) setState(() => copied = true);
              }), const SizedBox(height: 15), small('بانتظار ربط جهاز الطفل...', color: C.teal),
              const Spacer(), primaryButton('الانتقال إلى الرئيسية', () => go(context, const MainShell(), replace: true)),
              if (widget.child != null) ...[const SizedBox(height: 12), SizedBox(width: double.infinity, height: 50,
                  child: OutlinedButton(onPressed: () => _confirmRemove(child),
                      style: OutlinedButton.styleFrom(side: const BorderSide(color: C.red), backgroundColor: Colors.white),
                      child: const Text('إلغاء الربط وحذف الطفل', style: TextStyle(color: C.red, fontWeight: FontWeight.w700))))],
            ]));
          })));

  /// Asks first, then deletes the child and all its alerts from this phone.
  Future<void> _confirmRemove(ChildProfile child) async {
    final ok = await showDialog<bool>(context: context, builder: (dialog) => AlertDialog(
      title: const Text('حذف الطفل'),
      content: Text('سيتم حذف ${child.name} وجميع تنبيهاته من هذا الجهاز، ولا يمكن التراجع.'),
      actions: [
        TextButton(onPressed: () => Navigator.pop(dialog, false), child: const Text('إلغاء')),
        TextButton(onPressed: () => Navigator.pop(dialog, true),
            child: const Text('حذف', style: TextStyle(color: C.red, fontWeight: FontWeight.w700))),
      ]));
    if (ok != true || !mounted) return;
    final status = ChildrenRepository.instance.status.value;
    final wasPairedHere = status.paired && status.childId == child.id;
    await ChildrenRepository.instance.remove(child.id);
    if (!mounted) return;
    if (wasPairedHere) {
      Navigator.of(context).pushAndRemoveUntil(
          MaterialPageRoute<void>(builder: (_) => const WelcomePage()), (_) => false);
    } else {
      final messenger = ScaffoldMessenger.of(context);
      Navigator.of(context).pop();
      messenger.showSnackBar(const SnackBar(content: Text('تم حذف الطفل'), behavior: SnackBarBehavior.floating));
    }
  }
}

// ============================================================
// DEMO ALERT DATA
// Alert data model and sample notifications for the UI.
// ============================================================
class AlertItem {
  final String title, type, child, app, time, day, level, role, description;
  final int score;
  /// Set for real keyboard alerts (null for demo data).
  final String? id;
  final bool reviewed;
  /// Calibrated model confidence (0-1) for real alerts.
  final double? confidence;
  /// When a real alert happened (null for demo data).
  final DateTime? at;
  /// Which child the real alert belongs to (null for demo data).
  final String? childId;
  const AlertItem(this.title, this.type, this.child, this.app, this.time, this.day,
      this.level, this.role, this.description, this.score,
      {this.id, this.reviewed = false, this.confidence, this.at, this.childId});
}
const demoAlerts = [
  AlertItem('محاولة كسب ثقة الطفل', 'Trust Building', 'سارة', 'سناب شات', '10:12 ص', 'اليوم', 'حرج', 'قد يتعرض للإساءة',
      'لاحظ حمايتك كلمات قد تشير إلى محاولة كسب ثقة الطفل. تحدث مع طفلك بهدوء لمعرفة ما حدث.', 85),
  AlertItem('طلب إخفاء المحادثة', 'Secrecy', 'سارة', 'ديسكورد', '4:30 م', 'اليوم', 'متوسط', 'قد يتعرض للإساءة',
      'قد يكون هناك طلب لإخفاء المحادثة. تحدث مع طفلك عن أهمية إخبارك بما يزعجه.', 62),
  AlertItem('كلمات مسيئة', 'Denigration / Humiliation', 'سارة', 'واتساب', '8:40 م', 'أمس', 'متوسط', 'لم يتضح',
      'لاحظ حمايتك كلمات قد تكون مسيئة لشخص آخر.', 60),
  AlertItem('مشاركة معلومات شخصية', 'Personal Disclosure', 'سارة', 'إنستغرام', '6:05 م', 'أمس', 'منخفض', 'لم يتضح',
      'قد يكون الطفل شارك معلومات شخصية. ذكّره بعدم مشاركة بياناته مع الغرباء.', 34),
  AlertItem('إساءة لفظية', 'Insulting / Flaming', 'سارة', 'واتساب', '3:15 م', 'الأحد', 'منخفض', 'لم يتضح',
      'لاحظ حمايتك كلمات قد تكون جارحة. راجع التنبيه قبل اتخاذ أي خطوة.', 28),
];

Color severityColor(String level) => level == 'حرج' ? C.red : level == 'متوسط' ? C.orange : const Color(0xFFB45309);
Color severityBg(String level) => level == 'حرج' ? const Color(0xFFFEE2E2) : level == 'متوسط' ? const Color(0xFFFFEDD5) : const Color(0xFFFEF3C7);
Widget severity(String level) => Container(padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 5),
    decoration: BoxDecoration(color: severityBg(level), borderRadius: BorderRadius.circular(25)),
    child: Row(mainAxisSize: MainAxisSize.min, children: [
      CircleAvatar(radius: 4, backgroundColor: severityColor(level)), const SizedBox(width: 5),
      Text(level, style: TextStyle(color: severityColor(level), fontSize: 12, fontWeight: FontWeight.w700)),
    ]));
Widget alertCard(BuildContext context, AlertItem item) => Padding(padding: const EdgeInsets.only(bottom: 10),
    child: panel(child: InkWell(onTap: () => go(context, AlertDetailPage(item: item)),
        child: Row(children: [
          Container(width: 43, height: 43, decoration: BoxDecoration(color: severityBg(item.level),
              borderRadius: BorderRadius.circular(13)), child: Icon(Icons.warning_amber_rounded, color: severityColor(item.level))),
          const SizedBox(width: 10),
          Expanded(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text(item.title, maxLines: 2, overflow: TextOverflow.ellipsis,
                style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 15, color: C.ink)),
            small('${item.child} · ${item.app} · ${item.time}', size: 11),
          ])), const SizedBox(width: 7), severity(item.level), const SizedBox(width: 6),
          const Icon(Icons.chevron_left, color: C.muted, size: 18),
        ]))));

// ============================================================
// MAIN APP NAVIGATION
// Bottom navigation between Home, Alerts, Children, and Settings.
// ============================================================
class MainShell extends StatefulWidget {
  const MainShell({super.key});
  @override State<MainShell> createState() => _MainShellState();
}
class _MainShellState extends State<MainShell> with WidgetsBindingObserver {
  int index = 0;
  @override void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    AlertsRepository.instance.start();
    ChildrenRepository.instance.refresh();
  }
  @override void dispose() { WidgetsBinding.instance.removeObserver(this); super.dispose(); }
  // Back from the keyboard settings or another app: the keyboard state and alerts may have changed.
  @override void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed) {
      ChildrenRepository.instance.refresh();
      AlertsRepository.instance.refresh();
    }
  }
  @override Widget build(BuildContext context) => Scaffold(
    body: SafeArea(child: IndexedStack(index: index, children: [
      HomeTab(onAlerts: () => setState(() => index = 1)),
      const AlertsTab(), const ChildrenTab(), const SettingsTab(),
    ])),
    bottomNavigationBar: NavigationBar(height: 70, selectedIndex: index,
        backgroundColor: Colors.white, indicatorColor: const Color(0xFFE5EFFD),
        onDestinationSelected: (v) => setState(() => index = v), destinations: const [
          NavigationDestination(icon: Icon(Icons.home_outlined), selectedIcon: Icon(Icons.home), label: 'الرئيسية'),
          NavigationDestination(icon: Icon(Icons.notifications_none), selectedIcon: Icon(Icons.notifications), label: 'التنبيهات'),
          NavigationDestination(icon: Icon(Icons.people_outline), selectedIcon: Icon(Icons.people), label: 'الأطفال'),
          NavigationDestination(icon: Icon(Icons.settings_outlined), selectedIcon: Icon(Icons.settings), label: 'الإعدادات'),
        ]),
  );
}




// ============================================================
// PAGE 6: HOME DASHBOARD
// Overview of children, protection status, and recent demo alerts.
// ============================================================
class HomeTab extends StatefulWidget {
  final VoidCallback onAlerts;
  const HomeTab({super.key, required this.onAlerts});
  @override State<HomeTab> createState() => _HomeTabState();
}
class _HomeTabState extends State<HomeTab> {
  @override Widget build(BuildContext context) => ListView(padding: const EdgeInsets.all(20), children: [
    Row(children: [Expanded(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
      heading('مساء الخير'), small('ملخص نشاط الحماية'),
    ])), IconButton(onPressed: widget.onAlerts, icon: const Icon(Icons.notifications_active_outlined, color: C.navy))]),
    const SizedBox(height: 16), ValueListenableBuilder<List<ChildProfile>>(
        valueListenable: ChildrenRepository.instance.items, builder: (context, children, _) => Wrap(spacing: 7,
        crossAxisAlignment: WrapCrossAlignment.center, children: [
          if (children.isEmpty) small('أضف ملف طفلك'),
          for (final c in children) ValueListenableBuilder<String?>(valueListenable: ChildrenRepository.instance.selectedId,
              builder: (context, selected, _) => ChoiceChip(label: Text('${c.name} · ${ageLabel(c.age)}'),
                  selected: (selected ?? children.first.id) == c.id,
                  onSelected: (_) => ChildrenRepository.instance.selectedId.value = c.id)),
          ActionChip(label: const Text('+ إضافة'), onPressed: () => go(context, const ChildFormPage())),
        ])), const SizedBox(height: 15),
    ListenableBuilder(listenable: Listenable.merge([ChildrenRepository.instance.items,
      ChildrenRepository.instance.selectedId, ChildrenRepository.instance.status]), builder: (context, _) {
      final (title, subtitle) = protectionText(ChildrenRepository.instance.selected, ChildrenRepository.instance.status.value);
      return Container(padding: const EdgeInsets.all(19), decoration: BoxDecoration(color: C.navy,
          borderRadius: BorderRadius.circular(18)), child: Row(children: [
        const Icon(Icons.verified_user_outlined, color: Colors.white, size: 36), const SizedBox(width: 15),
        Expanded(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Text(title, style: const TextStyle(color: Colors.white, fontWeight: FontWeight.bold, fontSize: 17)),
          const SizedBox(height: 5), Text(subtitle,
              style: const TextStyle(color: Colors.white70, fontSize: 12)),
        ])),
      ]));
    }), const SizedBox(height: 15),
    ListenableBuilder(listenable: Listenable.merge([AlertsRepository.instance.items, ChildrenRepository.instance.selectedId]),
        builder: (context, _) {
          // Real alerts of the selected child. Demo data: the same numbers as before.
          final items = alertsOfSelectedChild(AlertsRepository.instance.items.value);
          final live = AlertsRepository.instance.live.value;
          final weekAgo = DateTime.now().subtract(const Duration(days: 7));
          final week = '${items.where((a) =>
          a.at != null && a.at!.isAfter(weekAgo)).length}';

          final critical = '${items.where((a) =>
          a.level == 'حرج').length}';

          final toReview = '${items.where((a) =>
          !a.reviewed).length}';
          return Row(children: [
            Expanded(child: metric(week, 'هذا الأسبوع')), const SizedBox(width: 7),
            Expanded(child: metric(critical, 'حرج', color: C.red)), const SizedBox(width: 7),
            Expanded(child: metric(toReview, 'للمراجعة', color: C.orange)),
          ]);
        }), const SizedBox(height: 20),
    Row(children: [Expanded(child: heading('آخر التنبيهات', size: 17)),
      TextButton(onPressed: widget.onAlerts, child: const Text('عرض الكل'))]),
    ListenableBuilder(listenable: Listenable.merge([AlertsRepository.instance.items, ChildrenRepository.instance.selectedId]),
        builder: (context, _) => Column(children: [
          for (final a in alertsOfSelectedChild(AlertsRepository.instance.items.value).take(2)) alertCard(context, a)])),
  ]);
  Widget metric(String n, String label, {Color color = C.ink}) => panel(child: Column(children: [
    Text(n, style: TextStyle(fontSize: 22, fontWeight: FontWeight.bold, color: color)), small(label),
  ]), padding: const EdgeInsets.symmetric(vertical: 12));
}

/// Status card text for the selected child, from the keyboard on this phone (one-phone demo).
(String, String) protectionText(ChildProfile? child, KeyboardStatus status) {
  if (child == null) return ('الحماية غير مفعّلة', 'أضف ملف طفلك واربط جهازه.');
  if (!status.paired || status.childId != child.id) return ('الحماية غير مفعّلة', 'لم يتم ربط جهاز ${child.name} بعد.');
  if (!status.ready) return ('الحماية غير مفعّلة', 'فعّل لوحة مفاتيح حمايتك على جهاز الطفل.');
  return ('الحماية مفعّلة', 'جهاز ${child.name} مربوط ولوحة المفاتيح مفعّلة.');
}

// ============================================================
// PAGE 7: ALERTS LIST
// Shows and filters demo alerts by severity.
// ============================================================
class AlertsTab extends StatefulWidget {
  const AlertsTab({super.key});
  @override State<AlertsTab> createState() => _AlertsTabState();
}
class _AlertsTabState extends State<AlertsTab> {
  String filter = 'الكل';
  @override Widget build(BuildContext context) => ListenableBuilder(
      listenable: Listenable.merge([AlertsRepository.instance.items, ChildrenRepository.instance.selectedId,
        ChildrenRepository.instance.items]),
      builder: (context, _) => _list(context, alertsOfSelectedChild(AlertsRepository.instance.items.value)));

  Widget _list(BuildContext context, List<AlertItem> items) {
    final filtered = items.where((a) => filter == 'الكل' || a.level == filter).toList();
    final days = {for (final a in items) a.day}.toList(); // newest first, as listed
    final live = AlertsRepository.instance.live.value;
    return RefreshIndicator(onRefresh: AlertsRepository.instance.refresh, child: ListView(
        physics: const AlwaysScrollableScrollPhysics(), padding: const EdgeInsets.all(20), children: [
      heading('التنبيهات'), small(live ? '${ChildrenRepository.instance.selected?.name ?? (items.isNotEmpty ? items.first.child : 'الطفل')} · كل التنبيهات' : 'سارة · آخر 7 أيام'),
      const SizedBox(height: 14),
      Wrap(spacing: 8, children: ['الكل', 'حرج', 'متوسط', 'منخفض'].map((e) => ChoiceChip(
          label: Text(e), selected: filter == e, onSelected: (_) => setState(() => filter = e),
          selectedColor: C.navy, labelStyle: TextStyle(color: filter == e ? Colors.white : C.muted))).toList()),
      const SizedBox(height: 14),
      for (final day in days) ...[
        if (filtered.any((a) => a.day == day)) ...[
          Padding(padding: const EdgeInsets.symmetric(vertical: 10), child: small(day)),
          for (final a in filtered.where((a) => a.day == day)) alertCard(context, a),
        ],
      ],
      if (filtered.isEmpty) Center(child: Padding(padding: const EdgeInsets.all(40), child: small('لا توجد تنبيهات في هذا التصنيف.'))),
      const SizedBox(height: 10), Center(child: small(live ? 'تنبيهات لوحة المفاتيح على هذا الجهاز.'
          : 'لا توجد تنبيهات حتى الآن.')),
    ]));
  }
}




// ============================================================
// PAGE 8: ALERT DETAILS
// Shows risk details, explanations, and suggested actions.
// ============================================================
class AlertDetailPage extends StatefulWidget {
  final AlertItem item;
  const AlertDetailPage({super.key, required this.item});
  @override State<AlertDetailPage> createState() => _AlertDetailPageState();
}
class _AlertDetailPageState extends State<AlertDetailPage> {
  late bool reviewed = widget.item.reviewed;
  @override Widget build(BuildContext context) {
    final a = widget.item;
    return Scaffold(appBar: AppBar(title: const Text('تفاصيل التنبيه')),
        body: SafeArea(child: ListView(padding: const EdgeInsets.all(20), children: [
          Container(padding: const EdgeInsets.all(18), decoration: BoxDecoration(
              color: severityBg(a.level), borderRadius: BorderRadius.circular(17)),
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                severity(a.level), const SizedBox(height: 10), heading(a.title, size: 21),
                small(a.type), const SizedBox(height: 12), small('درجة الخطورة'),
                LinearProgressIndicator(value: a.score / 100, minHeight: 7,
                    color: severityColor(a.level), backgroundColor: Colors.white),
                const SizedBox(height: 5), Text('${a.score} / 100', style: TextStyle(color: severityColor(a.level))),
              ])), const SizedBox(height: 12),
          panel(child: Column(children: [
            detailRow('الطفل', a.id == null ? '${a.child} · 12 عامًا' : a.child), detailRow('دور الطفل', a.role),
            detailRow('التطبيق', a.id == null ? a.app : a.app),
            detailRow('الوقت', '${a.day} · ${a.time}'),
          ])), const SizedBox(height: 12),
          panel(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            heading('ماذا يعني هذا؟', size: 17), const SizedBox(height: 10),
            Text(a.description, style: const TextStyle(height: 1.8, fontSize: 13)),
          ])), const SizedBox(height: 12),
          panel(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            heading('ما الذي يمكنك فعله؟', size: 17), const SizedBox(height: 12),
            advice('ابدأ حوارًا هادئًا مع طفلك دون لوم أو تخويف.'),
            advice('ذكّر طفلك بأهمية حماية معلوماته الشخصية.'),
            advice('شجّعه على إخبارك بأي تواصل يزعجه أو يقلقه.'),
          ])),
          const SizedBox(height: 18), primaryButton(reviewed ? 'تمت المراجعة ✓' : 'تم الاطلاع', () {
            setState(() => reviewed = true);
            if (a.id != null) { AlertsRepository.instance.markReviewed(a); notice(context, 'تم تسجيل الاطلاع على التنبيه.'); }
            else { notice(context, 'تم الاطلاع على التنبيه.'); }
          }), const SizedBox(height: 10), primaryButton('تواصل مع مختص', () => notice(context,
              'خدمة التواصل مع مختص غير متاحة حاليًا.'), outlined: true),
        ])));
  }
  Widget detailRow(String k, String v) => Padding(padding: const EdgeInsets.symmetric(vertical: 9), child: Row(children: [
    SizedBox(width: 115, child: small(k)), Expanded(child: Text(v, style: const TextStyle(fontSize: 12, fontWeight: FontWeight.w600))),
  ]));
  Widget advice(String s) => Padding(padding: const EdgeInsets.only(bottom: 10), child: Row(children: [
    const Icon(Icons.check_circle_outline, size: 20, color: C.navy), const SizedBox(width: 9),
    Expanded(child: Text(s, style: const TextStyle(fontSize: 13, height: 1.6))),
  ]));
}

// ============================================================
// PAGE 9: CHILDREN
// Child profiles and links to add or connect a device.
// ============================================================
class ChildrenTab extends StatelessWidget {
  const ChildrenTab({super.key});
  @override Widget build(BuildContext context) => ListView(padding: const EdgeInsets.all(20), children: [
    heading('الأطفال'), const SizedBox(height: 6), small('إدارة ملفات الأطفال والأجهزة المرتبطة'),
    const SizedBox(height: 20), ValueListenableBuilder<List<ChildProfile>>(
        valueListenable: ChildrenRepository.instance.items, builder: (context, children, _) => Column(children: [
      if (children.isEmpty) small('أضف ملف طفلك'),
      for (final c in children) Padding(padding: const EdgeInsets.only(bottom: 12), child: actionTile(context,
          '${c.name} · ${ageLabel(c.age)}', 'رمز الربط: ${c.code}',
          Icons.child_care_outlined, () => go(context, LinkDevicePage(child: c)))),
    ])), const SizedBox(height: 6),
    primaryButton('إضافة طفل', () => go(context, const ChildFormPage())),
    const SizedBox(height: 12), primaryButton('ربط جهاز طفل', () => go(context, const LinkDevicePage()), outlined: true),
  ]);
}
// ============================================================
// PAGE 10: ADD CHILD
// Enter a child name and age; data is not saved to a backend.
// ============================================================
class ChildFormPage extends StatefulWidget {
  const ChildFormPage({super.key});
  @override State<ChildFormPage> createState() => _ChildFormPageState();
}
class _ChildFormPageState extends State<ChildFormPage> {
  final name = TextEditingController(); double age = 12;
  @override void dispose() { name.dispose(); super.dispose(); }
  @override Widget build(BuildContext context) => Scaffold(appBar: AppBar(title: const Text('إضافة طفل')),
      body: Padding(padding: const EdgeInsets.all(20), child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        const Text('اسم الطفل'), const SizedBox(height: 8), TextField(controller: name,
            decoration: const InputDecoration(hintText: 'اسم الطفل')), const SizedBox(height: 22),
        Text('العمر: ${age.toInt()} عامًا'), Slider(value: age, min: 5, max: 15, divisions: 10,
            label: '${age.toInt()}', onChanged: (v) => setState(() => age = v)),
        const SizedBox(height: 15), primaryButton('متابعة إلى ربط الجهاز', () async {
          if (name.text.trim().isEmpty) { notice(context, 'أدخل اسم الطفل أولًا'); return; }
          final child = await ChildrenRepository.instance.add(name.text.trim(), age.toInt());
          if (!context.mounted) return;
          if (child == null) { notice(context, 'تعذّر حفظ الطفل، حاول مرة أخرى'); return; }
          go(context, LinkDevicePage(child: child), replace: true);
        }), const SizedBox(height: 12), small('يُحفظ اسم الطفل وعمره على هذا الجهاز.'),
      ])));
}

// ============================================================
// PAGE 11: SETTINGS
// Demo notification preferences, account links, and logout.
// ============================================================
class SettingsTab extends StatefulWidget {
  const SettingsTab({super.key});
  @override State<SettingsTab> createState() => _SettingsTabState();
}
class _SettingsTabState extends State<SettingsTab> {
  bool critical = true, other = true;
  @override Widget build(BuildContext context) => ListView(padding: const EdgeInsets.all(20), children: [
    heading('الإعدادات'), const SizedBox(height: 20),
    ValueListenableBuilder<List<ChildProfile>>(valueListenable: ChildrenRepository.instance.items,
        builder: (context, children, _) => Column(children: [
          if (children.isEmpty) actionTile(context, 'أضف ملف طفلك', 'لا يوجد أطفال بعد', Icons.person_outline,
                  () => go(context, const ChildFormPage())),
          for (final c in children) Padding(padding: const EdgeInsets.only(bottom: 8), child: actionTile(context,
              c.name, '${ageLabel(c.age)} · رمز الربط ${c.code}', Icons.person_outline,
                  () => go(context, LinkDevicePage(child: c)))),
        ])), const SizedBox(height: 20),
    small('التنبيهات'), const SizedBox(height: 8), panel(child: Column(children: [
      SwitchListTile(contentPadding: EdgeInsets.zero, value: critical,
          title: const Text('تنبيهات للخطورة العالية', style: TextStyle(fontSize: 14)),
          subtitle: small('إشعارات الهاتف لم يتم تفعيلها بعد'),
          onChanged: (v) => setState(() => critical = v)),
      const Divider(height: 1),
      SwitchListTile(contentPadding: EdgeInsets.zero, value: other,
          title: const Text('تنبيهات على كل الأحوال', style: TextStyle(fontSize: 14)),
          subtitle: small('إشعارات الهاتف لم يتم تفعيلها بعد'), onChanged: (v) => setState(() => other = v)),
    ])), const SizedBox(height: 20), small('الحساب'), const SizedBox(height: 8),
    panel(child: Column(children: [
      settingsTile(context, 'أطفالي', 'إضافة أو إدارة جهاز', Icons.people_outline,
              () => go(context, const LinkDevicePage())),
      const Divider(height: 1), settingsTile(context, 'الخصوصية والأمان', 'تعرف على سياسة الخصوصية والأمان',
          Icons.lock_outline, () => go(context, const PrivacyPage())),
      const Divider(height: 1), settingsTile(context, 'عن حمايتك', 'الإصدار 1.0',
          Icons.info_outline, () => go(context, const AboutPage())),
      const Divider(height: 1), ListTile(contentPadding: EdgeInsets.zero,
          leading: const Icon(Icons.logout, color: C.red), title: const Text('تسجيل الخروج',
              style: TextStyle(color: C.red)), onTap: () => go(context, const WelcomePage(), replace: true)),
    ])),
  ]);
}
Widget settingsTile(BuildContext context, String title, String subtitle, IconData icon, VoidCallback tap) =>
    ListTile(contentPadding: EdgeInsets.zero, leading: Icon(icon, color: C.navy),
        title: Text(title, style: const TextStyle(fontSize: 14, fontWeight: FontWeight.w600)),
        subtitle: small(subtitle), trailing: const Icon(Icons.chevron_left), onTap: tap);
// ============================================================
// PAGE 12: PRIVACY & SECURITY
// Explains privacy goals and current prototype limitations.
// ============================================================
class PrivacyPage extends StatelessWidget {
  const PrivacyPage({super.key});
  @override Widget build(BuildContext context) => Scaffold(appBar: AppBar(title: const Text('الخصوصية والأمان')),
      body: ListView(padding: const EdgeInsets.all(20), children: [
        heading('سياسة الخصوصية والأمان – حمايتك', size: 18), const SizedBox(height: 12),
        panel(child: const Text('في تطبيق حمايتك، نضع خصوصية الطفل وأمانه في مقدمة أولوياتنا. صُمم التطبيق ليقدم الحماية الرقمية مع الحفاظ على خصوصية المستخدم، من خلال معالجة البيانات وتحليلها محليًا على الجهاز دون إرسال محتوى المحادثات إلى خوادمنا أو إتاحته لفريق التطبيق.',
            style: TextStyle(height: 1.9))),
        for (final (title, body) in _privacySections) ...[
          const SizedBox(height: 12),
          panel(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text(title, style: const TextStyle(fontWeight: FontWeight.w700, color: C.navy, fontSize: 15)),
            const SizedBox(height: 6),
            Text(body, style: const TextStyle(height: 1.9)),
          ])),
        ],
      ]));
}

/// Privacy policy sections (title, text). Bullet points start with "• ".
const _privacySections = [
  ('1. خصوصية البيانات',
    '• لا يقوم تطبيق حمايتك بجمع أو تخزين محتوى المحادثات الشخصية على خوادمنا.\n'
    '• تتم معالجة وتحليل النصوص محليًا على جهاز المستخدم.\n'
    '• لا نطلع على محادثات الطفل أو الرسائل الخاصة به.\n'
    '• لا يتم إرسال محتوى المحادثات إلى فريق حمايتك أو مشاركته معه.'),
  ('2. آلية تحليل المحتوى',
    'يستخدم التطبيق تقنيات الذكاء الاصطناعي وتحليل اللغة للكشف عن مؤشرات التنمر الإلكتروني والاستدراج والسلوكيات الرقمية غير الآمنة.\n'
    'تتم عملية التحليل بالكامل داخل الجهاز، بهدف اكتشاف المخاطر وتحديد مستوى الخطورة دون الحاجة إلى نقل محتوى المحادثات إلى خوادم خارجية.'),
  ('3. حماية الطفل',
    '• يهدف التطبيق إلى تعزيز سلامة الأطفال في البيئة الرقمية.\n'
    '• يساعد ولي الأمر على التعرف على مؤشرات المخاطر والسلوكيات غير الآمنة.\n'
    '• يركز على تقديم تنبيهات توعوية تساعد على التدخل المبكر.\n'
    '• يراعي خصوصية الطفل أثناء توفير أدوات الحماية.'),
  ('4. أمان المعلومات',
    '• لا نحتفظ بنسخ من المحادثات على خوادمنا.\n'
    '• لا نتيح محتوى المحادثات لأي طرف خارجي.\n'
    '• تتم معالجة المعلومات محليًا وفق آلية عمل التطبيق.\n'
    '• نحرص على تطوير إجراءات الأمان بما يتناسب مع تحديثات التطبيق.'),
  ('5. مشاركة البيانات',
    'لا يقوم التطبيق بإرسال محتوى المحادثات أو مشاركته مع أطراف خارجية، حيث تتم معالجته محليًا على الجهاز.'),
  ('6. حقوق المستخدم',
    'يحتفظ المستخدم وولي الأمر بحق التحكم في البيانات التي تتم معالجتها محليًا، وفق إمكانيات التطبيق وإعداداته.'),
  ('7. تحديث سياسة الخصوصية',
    'قد يتم تحديث هذه السياسة عند تطوير التطبيق أو إضافة خصائص جديدة، وسيتم توضيح أي تغييرات جوهرية للمستخدمين.'),
];
// ============================================================
// PAGE 13: ABOUT HIMATECH
// Application branding and prototype information.
// ============================================================
class AboutPage extends StatelessWidget {
  const AboutPage({super.key});
  @override Widget build(BuildContext context) => Scaffold(appBar: AppBar(title: const Text('عن حمايتك')),
      body: Center(child: Column(mainAxisSize: MainAxisSize.min, children: [
        logo(size: 140), const SizedBox(height: 12), heading('حمايتك'),
        const SizedBox(height: 16),
        Padding(padding: const EdgeInsets.symmetric(horizontal: 28),
          child: Text('حمايتك هو تطبيق ذكي يهدف إلى حماية الأطفال من المخاطر الرقمية، مثل التنمر الإلكتروني والاستدراج، باستخدام تقنيات الذكاء الاصطناعي وتحليل اللغة الطبيعية للكشف المبكر عن السلوكيات المشبوهة.',
              textAlign: TextAlign.center, style: const TextStyle(fontSize: 14, color: C.muted, height: 1.9))),
      ])));
}
