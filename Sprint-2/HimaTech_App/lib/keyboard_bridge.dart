// ============================================================
// KEYBOARD BRIDGE
// Talks to the HimaTech keyboard (Kotlin) that ships inside this app.
// Native side: android/app/src/main/kotlin/com/himatech/app/MainActivity.kt
// Nothing here ever carries text the child typed: alerts are text-free events.
// ============================================================
import 'dart:async';
import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';

class KeyboardStatus {
  final bool keyboardEnabled, keyboardSelected, paired;
  final String childId, childName, ageBand;
  final int age;
  const KeyboardStatus({this.keyboardEnabled = false, this.keyboardSelected = false, this.paired = false,
    this.childId = '', this.childName = '', this.age = 10, this.ageBand = '9-11'});

  bool get ready => keyboardEnabled && keyboardSelected;

  factory KeyboardStatus.fromMap(Map<dynamic, dynamic> m) => KeyboardStatus(
    keyboardEnabled: m['keyboardEnabled'] == true, keyboardSelected: m['keyboardSelected'] == true,
    paired: m['paired'] == true, childId: '${m['childId'] ?? ''}', childName: '${m['childName'] ?? ''}',
    age: (m['age'] as num?)?.toInt() ?? 10, ageBand: '${m['ageBand'] ?? '9-11'}');
}

/// A child the parent added: name, age and the 6-digit pairing code.
class ChildProfile {
  final String id, name, code;
  final int age;
  const ChildProfile({required this.id, required this.name, required this.age, required this.code});

  factory ChildProfile.fromMap(Map<dynamic, dynamic> m) => ChildProfile(
    id: '${m['id'] ?? ''}', name: '${m['name'] ?? ''}', code: '${m['code'] ?? ''}',
    age: (m['age'] as num?)?.toInt() ?? 10);
}

/// One alert raised by the keyboard: type, role, level, score and the app it was typed in. Never the text.
class KeyboardAlert {
  final String id, type, category, role, ageBand, modelVersion;
  final String childId, appName, appPackage; // which child, and the app it was typed in (never the text)
  final double confidence, typeWeight;
  final int severity; // 1 low, 2 medium, 3 critical (from the Type weight)
  final double? drs; // Dynamic Risk Score of the child's track, 0-100
  final String? drsLevel; // Low / Medium / High
  final DateTime time; // rounded down to the hour on purpose
  final bool reviewed;
  const KeyboardAlert({required this.id, required this.type, required this.category, required this.role,
    required this.ageBand, required this.modelVersion, required this.confidence, required this.typeWeight,
    required this.severity, required this.drs, required this.drsLevel, required this.time, required this.reviewed,
    this.childId = '', this.appName = '', this.appPackage = ''});

  factory KeyboardAlert.fromMap(Map<dynamic, dynamic> m) => KeyboardAlert(
    id: '${m['id']}', type: '${m['type']}', category: '${m['category']}', role: '${m['role']}',
    ageBand: '${m['age_band']}', modelVersion: '${m['model_version']}',
    confidence: (m['confidence'] as num?)?.toDouble() ?? 0, typeWeight: (m['type_weight'] as num?)?.toDouble() ?? 0,
    severity: (m['severity'] as num?)?.toInt() ?? 1, drs: (m['drs'] as num?)?.toDouble(),
    drsLevel: m['drs_level'] as String?,
    time: DateTime.fromMillisecondsSinceEpoch((m['created_at_ms'] as num?)?.toInt() ?? 0),
    reviewed: m['reviewed'] == true, childId: '${m['child_id'] ?? ''}',
    appName: '${m['app_name'] ?? ''}', appPackage: '${m['app_package'] ?? ''}');
}

class KeyboardBridge {
  static const _methods = MethodChannel('himatech/keyboard');
  static const _alerts = EventChannel('himatech/alerts');

  /// False on web/iOS or in widget tests: screens then fall back to demo data.
  static bool get available => !kIsWeb && defaultTargetPlatform == TargetPlatform.android;

  static Future<KeyboardStatus> status() async {
    if (!available) return const KeyboardStatus();
    try {
      final m = await _methods.invokeMapMethod<dynamic, dynamic>('getStatus');
      return m == null ? const KeyboardStatus() : KeyboardStatus.fromMap(m);
    } on Exception {
      return const KeyboardStatus();
    }
  }

  static Future<void> openKeyboardSettings() => _call('openKeyboardSettings');
  static Future<void> showKeyboardPicker() => _call('showKeyboardPicker');
  static Future<void> openDialer(String number) => _call('openDialer', {'number': number});

  /// Phase 1: saved on this phone only. Phase 2: the pairing code is checked in Firestore first.
  static Future<void> pairChild({required String childId, required String childName, required int age,
      required String parentPin}) =>
    _call('pairChild', {'childId': childId, 'childName': childName, 'age': age, 'parentPin': parentPin});

  /// Unlocks the parent area on the child's phone.
  static Future<bool> checkParentPin(String pin) async {
    if (!available) return true; // demo outside Android
    try { return await _methods.invokeMethod<bool>('checkParentPin', {'pin': pin}) ?? false; } on Exception { return false; }
  }
  static Future<void> unpairChild() => _call('unpairChild');

  /// Erases the single words the keyboard learned on this phone for suggestions.
  static Future<void> clearLearnedWords() => _call('clearLearnedWords');

  // ---- Parent account (saved on this phone only; Firebase Auth next term) ----
  /// Saves the parent account on this phone. A new sign-up replaces the old one.
  static Future<bool> createAccount({required String name, required String email, required String phone,
      required String password}) async {
    if (!available) return true; // demo outside Android (tests/web)
    try {
      return await _methods.invokeMethod<bool>('createAccount',
          {'name': name, 'email': email, 'phone': phone, 'password': password}) ?? false;
    } on Exception { return false; }
  }

  /// True only for the email and password saved at sign-up on this phone.
  static Future<bool> login(String email, String password) async {
    if (!available) return true; // demo outside Android (tests/web)
    try {
      return await _methods.invokeMethod<bool>('login', {'email': email, 'password': password}) ?? false;
    } on Exception { return false; }
  }

  // ---- The parent's children (saved on this phone; database next term) ----
  static final List<ChildProfile> _demoChildren = []; // outside Android (tests/web)

  static Future<List<ChildProfile>> children() async {
    if (!available) return List.of(_demoChildren);
    try {
      final list = await _methods.invokeListMethod<dynamic>('getChildren') ?? const [];
      return list.whereType<Map<dynamic, dynamic>>().map(ChildProfile.fromMap).toList();
    } on Exception {
      return const [];
    }
  }

  /// Saves the child and returns it with its new 6-digit pairing code.
  static Future<ChildProfile?> addChild({required String name, required int age}) async {
    if (!available) {
      final used = _demoChildren.map((c) => c.code).toSet();
      var n = 100000 + _demoChildren.length * 7919;
      while (used.contains('$n')) { n++; }
      final c = ChildProfile(id: 'c_demo${_demoChildren.length}', name: name, age: age.clamp(5, 15), code: '$n');
      _demoChildren.add(c);
      return c;
    }
    try {
      final m = await _methods.invokeMapMethod<dynamic, dynamic>('addChild', {'name': name, 'age': age});
      return m == null ? null : ChildProfile.fromMap(m);
    } on Exception {
      return null;
    }
  }

  /// The saved child with this pairing code, or null if the code is wrong.
  static Future<ChildProfile?> findChildByCode(String code) async {
    if (!available) {
      for (final c in _demoChildren) { if (c.code == code) return c; }
      return null;
    }
    try {
      final m = await _methods.invokeMapMethod<dynamic, dynamic>('findChildByCode', {'code': code});
      return m == null ? null : ChildProfile.fromMap(m);
    } on Exception {
      return null;
    }
  }

  /// Deletes the child and its alerts from this phone (unpairs it too if this phone was paired to that child).
  static Future<void> removeChild(String id) async {
    if (!available) { _demoChildren.removeWhere((c) => c.id == id); return; }
    await _call('removeChild', {'id': id});
  }

  static Future<List<KeyboardAlert>> alerts() async {
    if (!available) return const [];
    try {
      final list = await _methods.invokeListMethod<dynamic>('getAlerts') ?? const [];
      final alerts = list.whereType<Map<dynamic, dynamic>>().map(KeyboardAlert.fromMap).toList()
        ..sort((a, b) => b.time.compareTo(a.time));
      return alerts;
    } on Exception {
      return const [];
    }
  }

  static Future<void> markReviewed(String id) => _call('markAlertReviewed', {'id': id});
  static Future<void> clearAlerts() => _call('clearAlerts');

  /// New alerts while the app is open.
  static Stream<KeyboardAlert> newAlerts() => available
    ? _alerts.receiveBroadcastStream().where((e) => e is Map).map((e) => KeyboardAlert.fromMap(e as Map))
    : const Stream.empty();

  static Future<void> _call(String method, [Map<String, Object?>? args]) async {
    if (!available) return;
    try { await _methods.invokeMethod<void>(method, args); } on Exception { /* keyboard not reachable */ }
  }
}
