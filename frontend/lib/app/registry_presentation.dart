// SPDX-License-Identifier: Apache-2.0
import 'package:flutter/material.dart';
import 'studio_theme.dart';
import '../l10n/app_localizations.dart';
import 'registry_models.dart';

String leaseLabel(AppLocalizations s, LeaseStatus value) => switch (value) {
  LeaseStatus.active => s.leaseActive,
  LeaseStatus.expiring => s.leaseExpiring,
  LeaseStatus.expired => s.leaseExpired,
  LeaseStatus.unknown => s.leaseUnknown,
};
Color leaseColor(LeaseStatus value) => switch (value) {
  LeaseStatus.active => Colors.green.shade700,
  LeaseStatus.expiring => Colors.orange.shade700,
  LeaseStatus.expired => Colors.red.shade700,
  LeaseStatus.unknown => Colors.grey.shade600,
};
String originLabel(AppLocalizations s, String value) => switch (value) {
  'NATIVE' => s.originNative,
  'OPENAPI' => s.originOpenApi,
  'MCP' => s.originMcp,
  'A2A' => s.originA2a,
  _ => value,
};
String domainLabel(AppLocalizations s, String value) => switch (value) {
  'BANKING' => s.domainBanking,
  'INSURANCE' => s.domainInsurance,
  'MANUFACTURING' => s.domainManufacturing,
  'RETAIL' => s.domainRetail,
  'HEALTHCARE' => s.domainHealthcare,
  'ENERGY' => s.domainEnergy,
  'IOT' => s.domainIoT,
  'SMART_BUILDINGS' => s.domainSmartBuildings,
  _ => value,
};

Widget registryBadge(String label) => Container(
  padding: const EdgeInsets.symmetric(
    horizontal: StudioLayout.gap,
    vertical: StudioLayout.small,
  ),
  decoration: BoxDecoration(
    color: const Color(0xFFE7F3F4),
    borderRadius: BorderRadius.circular(12),
  ),
  child: Text(label, style: const TextStyle(fontSize: 12)),
);

Widget leaseIndicator(AppLocalizations s, LeaseStatus value) => Row(
  mainAxisSize: MainAxisSize.min,
  children: [
    Icon(Icons.circle, size: 12, color: leaseColor(value)),
    const SizedBox(width: 8),
    Flexible(child: Text(leaseLabel(s, value))),
  ],
);
