import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:himatech_parent_app/alerts_repository.dart';
import 'package:himatech_parent_app/child_flow.dart';
import 'package:himatech_parent_app/children_repository.dart';
import 'package:himatech_parent_app/keyboard_bridge.dart';
import 'package:himatech_parent_app/main.dart';

KeyboardAlert alert({String type = 'Threatening', String role = 'aggressor', double? drs = 43.7,
    String? level = 'Medium', int severity = 2}) => KeyboardAlert(
  id: 'a1', type: type, category: 'cyberbullying', role: role, ageBand: '9-11', modelVersion: 'm',
  confidence: 0.97, typeWeight: 48.5, severity: severity, drs: drs, drsLevel: level,
  time: DateTime.now(), reviewed: false);

/// Stands in for the Kotlin side (ChildrenStore) during tests.
void fakeChildrenStore() {
  final children = <Map<String, Object>>[];
  TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger.setMockMethodCallHandler(
    const MethodChannel('himatech/keyboard'), (call) async {
      final args = (call.arguments as Map?) ?? const {};
      switch (call.method) {
        case 'getChildren': return children;
        case 'addChild':
          final c = {'id': 'c${children.length}', 'name': args['name'] as String, 'age': args['age'] as int,
            'code': '${123456 + children.length}'};
          children.add(c);
          return c;
        case 'findChildByCode':
          for (final c in children) { if (c['code'] == args['code']) return c; }
          return null;
      }
      return null;
    });
}

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();
  setUp(fakeChildrenStore);

  test('keyboard alert maps to the parent UI without any text', () {
    final item = toAlertItem(alert(), 'سارة');
    expect(item.title, 'تهديد');
    expect(item.level, 'متوسط');
    expect(item.role, 'قد يسيء إلى الآخرين');
    expect(item.score, 44);
    expect(item.day, 'اليوم');
    expect(item.id, 'a1');
    expect(item.at, isNotNull); // used by the home counters
  });

  test('High risk score is shown as critical; missing score falls back to the Type weight', () {
    expect(toAlertItem(alert(level: 'High', drs: 72), 'x').level, 'حرج');
    final noDrs = toAlertItem(alert(level: null, drs: null, severity: 3), 'x');
    expect(noDrs.level, 'حرج');
    expect(noDrs.score, 49); // type weight 48.5
  });

  test('labels with spaces are recognised', () {
    expect(alertTitle('Personal disclosure'), 'مشاركة معلومات شخصية');
    expect(alertTitle('meeting_escalation'), 'طلب لقاء');
  });

  testWidgets('pairing needs the full 6-digit code', (tester) async {
    await tester.pumpWidget(const MaterialApp(home: Directionality(
      textDirection: TextDirection.rtl, child: ChildPairPage())));
    await tester.tap(find.text('ربط'));
    await tester.pump();
    expect(find.text('رمز الربط مكوّن من 6 أرقام'), findsOneWidget);
    await tester.enterText(find.byType(TextField).first, '482719');
    await tester.pump();
    expect(find.text('4'), findsOneWidget); // digits show in the boxes
    expect(find.text('9'), findsOneWidget);
  });

  testWidgets('a wrong pairing code is refused', (tester) async {
    await tester.pumpWidget(const MaterialApp(home: Directionality(
      textDirection: TextDirection.rtl, child: ChildPairPage())));
    await tester.enterText(find.byType(TextField).first, '000000');
    await tester.enterText(find.byType(TextField).at(1), '1234');
    await tester.tap(find.text('ربط'));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));
    expect(find.text('رمز الربط غير صحيح'), findsOneWidget);
  });

  test('a child the parent adds gets a 6-digit code that the child phone finds', () async {
    final child = await ChildrenRepository.instance.add('نورة', 8);
    expect(child!.code, matches(RegExp(r'^\d{6}$')));
    expect(ChildrenRepository.instance.items.value.map((c) => c.name), contains('نورة'));
    final found = await KeyboardBridge.findChildByCode(child.code);
    expect(found?.name, 'نورة');
    expect(found?.age, 8);
    expect(ageLabel(8), '8 أعوام');
    expect(ageLabel(12), '12 عامًا');
  });

  testWidgets('parent screens show the saved child and its code, not fixed names', (tester) async {
    ChildrenRepository.instance.items.value = const [];
    tester.view.physicalSize = const Size(412, 915); tester.view.devicePixelRatio = 1; // phone size
    addTearDown(tester.view.reset);
    await tester.pumpWidget(const MaterialApp(home: Directionality(textDirection: TextDirection.rtl,
      child: Scaffold(body: ChildrenTab()))));
    expect(find.text('أضف ملف طفلك'), findsOneWidget);
    late ChildProfile child;
    await tester.runAsync(() async => child = (await ChildrenRepository.instance.add('ريم', 11))!);
    await tester.pump();
    expect(find.text('ريم · 11 عامًا'), findsOneWidget);
    expect(find.text('رمز الربط: ${child.code}'), findsOneWidget);
    expect(find.textContaining('سارة'), findsNothing);
    await tester.pumpWidget(MaterialApp(home: Directionality(textDirection: TextDirection.rtl,
      child: LinkDevicePage(child: child))));
    await tester.pump();
    expect(find.text('رمز ربط ريم'), findsOneWidget);
    expect(find.text(child.code[0]), findsWidgets);
    expect(tester.takeException(), isNull);
  });

  test('status card follows the selected child and the keyboard state', () {
    const sara = ChildProfile(id: 'c1', name: 'سارة', age: 10, code: '111111');
    expect(protectionText(null, const KeyboardStatus()).$1, 'الحماية غير مفعّلة');
    expect(protectionText(sara, const KeyboardStatus()).$2, 'لم يتم ربط جهاز سارة بعد.');
    const pairedOff = KeyboardStatus(paired: true, childId: 'c1', childName: 'سارة');
    expect(protectionText(sara, pairedOff).$2, 'فعّل لوحة مفاتيح حمايتك على جهاز الطفل.');
    const ready = KeyboardStatus(paired: true, childId: 'c1', keyboardEnabled: true, keyboardSelected: true);
    expect(protectionText(sara, ready), ('الحماية مفعّلة', 'جهاز سارة مربوط ولوحة المفاتيح مفعّلة.'));
    const other = KeyboardStatus(paired: true, childId: 'c2', keyboardEnabled: true, keyboardSelected: true);
    expect(protectionText(sara, other).$1, 'الحماية غير مفعّلة');
  });

  test('alert shows the app it was typed in and belongs to its child', () {
    final a = KeyboardAlert.fromMap({'id': 'x', 'type': 'Threatening', 'role': 'aggressor', 'child_id': 'c7',
      'app_name': 'WhatsApp', 'app_package': 'com.whatsapp', 'created_at_ms': 0});
    final item = toAlertItem(a, 'ريم');
    expect(item.app, 'WhatsApp');
    expect(item.childId, 'c7');
    expect(item.child, 'ريم');
    expect(toAlertItem(alert(), 'x').app, 'غير معروف');
  });

  test('home and alerts show only the selected child once alerts are real', () {
    final repo = ChildrenRepository.instance;
    repo.items.value = const [ChildProfile(id: 'c1', name: 'سارة', age: 10, code: '1'),
      ChildProfile(id: 'c2', name: 'فهد', age: 9, code: '2')];
    final items = [toAlertItem(alert(), 'سارة'), toAlertItem(alert(), 'فهد')];
    final real = [
      AlertItem('t', 't', 'سارة', 'a', '1', 'اليوم', 'حرج', 'r', 'd', 1, id: '1', childId: 'c1'),
      AlertItem('t', 't', 'فهد', 'a', '1', 'اليوم', 'حرج', 'r', 'd', 1, id: '2', childId: 'c2'),
    ];
    AlertsRepository.instance.live.value = false;
    expect(alertsOfSelectedChild(items).length, 2); // demo: unchanged
    AlertsRepository.instance.live.value = true;
    repo.selectedId.value = 'c2';
    expect(alertsOfSelectedChild(real).map((a) => a.child), ['فهد']);
    repo.selectedId.value = null; // first child
    expect(alertsOfSelectedChild(real).map((a) => a.child), ['سارة']);
    AlertsRepository.instance.live.value = false;
    repo.items.value = const [];
  });

  for (final page in const <Widget>[ChildPairPage(), EnableKeyboardPage(), ChildProtectedPage(),
      ChildConsentPage(childId: 'c1', childName: 'سارة', age: 10, parentPin: '1234')]) {
    testWidgets('${page.runtimeType} builds without layout errors', (tester) async {
      await tester.pumpWidget(MaterialApp(home: Directionality(textDirection: TextDirection.rtl, child: page)));
      await tester.pump(const Duration(milliseconds: 50));
      expect(tester.takeException(), isNull);
      await tester.pumpWidget(const SizedBox()); // dispose timers
    });
  }
}
