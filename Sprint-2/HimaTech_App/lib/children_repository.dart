// ============================================================
// CHILDREN REPOSITORY
// The parent's children, saved on this phone (no database this term).
// Home, Children and Settings all read from here, so a child added once shows everywhere.
// Next term: the same repository reads Firestore instead.
// ============================================================
import 'package:flutter/foundation.dart';
import 'alerts_repository.dart';
import 'keyboard_bridge.dart';

class ChildrenRepository {
  ChildrenRepository._();
  static final instance = ChildrenRepository._();

  final items = ValueNotifier<List<ChildProfile>>(const []);

  /// The child picked on the home screen; null = the first one. Home and Alerts follow it.
  final selectedId = ValueNotifier<String?>(null);

  /// Keyboard state on this phone (paired child, keyboard enabled/selected) for the status card.
  final status = ValueNotifier<KeyboardStatus>(const KeyboardStatus());

  ChildProfile? get selected {
    final list = items.value;
    if (list.isEmpty) return null;
    return list.firstWhere((c) => c.id == selectedId.value, orElse: () => list.first);
  }

  Future<void> refresh() async {
    items.value = await KeyboardBridge.children();
    status.value = await KeyboardBridge.status();
  }

  Future<ChildProfile?> add(String name, int age) async {
    final child = await KeyboardBridge.addChild(name: name, age: age);
    await refresh();
    return child;
  }

  /// Deletes the child and its alerts from this phone, then reloads children and alerts.
  Future<void> remove(String id) async {
    await KeyboardBridge.removeChild(id);
    if (selectedId.value == id) selectedId.value = null;
    await refresh();
    await AlertsRepository.instance.refresh();
  }
}

/// "9 أعوام" / "12 عامًا"
String ageLabel(int age) => age <= 10 ? '$age أعوام' : '$age عامًا';
