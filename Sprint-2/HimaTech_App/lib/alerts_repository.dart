// ============================================================
// ALERTS REPOSITORY
// Real alerts from the keyboard when there are any, otherwise the demo list.
// Phase 1: alerts come from the keyboard on this same phone.
// Phase 2: the same repository will read them from Firestore instead.
// ============================================================
import 'dart:async';
import 'package:flutter/foundation.dart';
import 'children_repository.dart';
import 'keyboard_bridge.dart';
import 'main.dart';

class AlertsRepository {
  AlertsRepository._();
  static final instance = AlertsRepository._();

  /// What the parent screens show.
  final items = ValueNotifier<List<AlertItem>>([]);

  /// True once real keyboard alerts exist; screens hide the "demo data" notes then.
  final live = ValueNotifier<bool>(false);

  StreamSubscription<KeyboardAlert>? _sub;

  Future<void> start() async {
    await refresh();
    _sub ??= KeyboardBridge.newAlerts().listen((_) => refresh());
  }

  Future<void> refresh() async {
    final status = await KeyboardBridge.status();
    // Each alert carries the id of the child paired when it was raised; show that child's name.
    final names = {for (final c in await KeyboardBridge.children()) c.id: c.name};
    if (status.paired && status.childId.isNotEmpty) names.putIfAbsent(status.childId, () => status.childName);
    // Only alerts of children that still exist on this phone (no children = no alerts).
    final alerts = (await KeyboardBridge.alerts()).where((a) => names.containsKey(a.childId)).toList();
    if (alerts.isEmpty) {
      live.value = false;
      items.value = <AlertItem>[];
      return;
    }
    live.value = true;
    items.value = alerts.map((a) => toAlertItem(a, names[a.childId] ?? 'الطفل')).toList();
  }

  Future<void> markReviewed(AlertItem item) async {
    if (item.id == null) return;
    await KeyboardBridge.markReviewed(item.id!);
    await refresh();
  }

  void dispose() { _sub?.cancel(); _sub = null; }
}

// ---------- Mapping a keyboard alert to the existing AlertItem UI model ----------

const _titles = {
  'insulting_flaming': 'إساءة لفظية',
  'harassment': 'تحرش ومضايقة',
  'threatening': 'تهديد',
  'denigration_humiliation': 'كلمات مسيئة',
  'impersonation': 'انتحال شخصية',
  'exclusion': 'استبعاد الطفل',
  'trust_building': 'محاولة كسب ثقة الطفل',
  'secrecy': 'طلب إخفاء المحادثة',
  'emotional_dependency': 'تعلق عاطفي',
  'personal_disclosure': 'مشاركة معلومات شخصية',
  'sexualization': 'محتوى ذو طابع جنسي',
  'meeting_escalation': 'طلب لقاء',
};

String _norm(String type) => type.trim().toLowerCase().replaceAll(' ', '_');

String alertTitle(String type) => _titles[_norm(type)] ?? type;

String _roleLabel(String role) => switch (role) {
  'victim' => 'قد يتعرض للإساءة',
  'aggressor' => 'قد يسيء إلى الآخرين',
  _ => 'لم يتضح',
};

/// DRS level first (Dynamic Risk Score, age-adjusted); Type-weight severity if the score is missing.
String _level(KeyboardAlert a) => switch (a.drsLevel) {
  'High' => 'حرج',
  'Medium' => 'متوسط',
  'Low' => 'منخفض',
  _ => a.severity >= 3 ? 'حرج' : a.severity == 2 ? 'متوسط' : 'منخفض',
};

String _description(KeyboardAlert a) {
  final title = alertTitle(a.type);
  final role = switch (a.role) {
    'victim' => 'وقد يكون الطفل الطرف المتضرر من هذا السلوك.',
    'aggressor' => 'وقد يكون الطفل مصدر هذا السلوك.',
    _ => '',
  };
  return 'لاحظ حمايتك كلمات قد تشير إلى $title. $role يُفضّل مراجعة التنبيه والتحدث مع الطفل بهدوء.';
}

String _day(DateTime t) {
  final now = DateTime.now();
  final today = DateTime(now.year, now.month, now.day);
  final d = DateTime(t.year, t.month, t.day);
  final diff = today.difference(d).inDays;
  if (diff == 0) return 'اليوم';
  if (diff == 1) return 'أمس';
  return '${t.day}/${t.month}';
}

/// Show the exact saved hour and minute for each alert.
String _hour(DateTime t) {
  final h = t.hour % 12 == 0 ? 12 : t.hour % 12;
  return '$h:${t.minute.toString().padLeft(2, '0')} ${t.hour < 12 ? 'ص' : 'م'}';
}

@visibleForTesting
AlertItem toAlertItem(KeyboardAlert a, String childName) => AlertItem(
  alertTitle(a.type), a.type.replaceAll('_', ' '), childName,
  a.appName.isNotEmpty ? a.appName : a.appPackage.isNotEmpty ? a.appPackage : 'غير معروف', _hour(a.time), _day(a.time), _level(a), _roleLabel(a.role), _description(a),
  (a.drs ?? a.typeWeight).round().clamp(0, 100),
  id: a.id, reviewed: a.reviewed, confidence: a.confidence, at: a.time, childId: a.childId);

/// Real alerts of the child picked on the home screen. Demo data (no child id) is shown as is.
List<AlertItem> alertsOfSelectedChild(List<AlertItem> items) {
  if (!AlertsRepository.instance.live.value) return items; // demo data as is
  final child = ChildrenRepository.instance.selected;
  if (child == null) return const []; // live mode: no child selected, no alerts
  return items.where((a) => a.childId == null || a.childId == child.id).toList();
}
