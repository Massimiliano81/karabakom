// SPDX-License-Identifier: Apache-2.0
List<String> exactResources(String text) {
  final entries = text.split(RegExp(r'[,;\s]+')).where((v) => v.isNotEmpty).toSet();
  if (entries.length > 10000 ||
      entries.any((v) => !RegExp(r'^urn:[A-Za-z0-9:_-]{1,508}$').hasMatch(v))) {
    throw const FormatException();
  }
  return entries.toList()..sort();
}

bool sameAssignment(Object? expected, Object? actual) =>
    expected is List && actual is List && expected.length == actual.length &&
    actual.every((e) => e is String) && actual.toSet().length == actual.length &&
    actual.toSet().containsAll(expected);
