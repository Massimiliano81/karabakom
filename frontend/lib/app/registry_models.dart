// SPDX-License-Identifier: Apache-2.0
import 'dart:convert';

enum PublicationVisibility { current, withdrawn }

enum LeaseStatus { active, expiring, expired, unknown }

Map<String, Map<String, String>> _providerProvenance(
  Map<String, dynamic> json,
) {
  final raw = json['provenance'] as Map<String, dynamic>?;
  if (raw == null) return const {};
  return {
    for (final entry in raw.entries)
      entry.key: Map<String, String>.from(entry.value as Map),
  };
}

class InstallationComposition {
  const InstallationComposition(this.installedSectors);
  final List<String> installedSectors;
  factory InstallationComposition.parse(Map<String, dynamic> json) =>
      InstallationComposition(
        List<String>.from(json['installedSectors'] as List),
      );
  bool get showsDomains => installedSectors.length > 1;
}

class ProviderSummary {
  const ProviderSummary(
    this.providerId,
    this.displayName,
    this.publicationState,
    this.origins,
    this.domains,
    this.leaseStatus,
    this.lastUpdated, {
    this.lightweight = false,
    this.description,
    this.provenance = const {},
  });
  final String providerId, displayName;
  final PublicationVisibility publicationState;
  final List<String> origins, domains;
  final LeaseStatus leaseStatus;
  final DateTime? lastUpdated;
  final bool lightweight;
  final String? description;
  final Map<String, Map<String, String>> provenance;
  ProviderSummary withLease(LeaseStatus value) => ProviderSummary(
    providerId,
    displayName,
    publicationState,
    origins,
    domains,
    value,
    lastUpdated,
    lightweight: lightweight,
    description: description,
    provenance: provenance,
  );
  factory ProviderSummary.light(
    String id, {
    PublicationVisibility visibility = PublicationVisibility.current,
    String? displayName,
    String? description,
    List<String> origins = const [],
    LeaseStatus leaseStatus = LeaseStatus.unknown,
    DateTime? lastUpdated,
    Map<String, Map<String, String>> provenance = const {},
  }) => ProviderSummary(
    id,
    displayName == null || displayName.trim().isEmpty ? id : displayName,
    visibility,
    origins,
    const [],
    leaseStatus,
    lastUpdated,
    lightweight: true,
    description: description,
    provenance: provenance,
  );
  factory ProviderSummary.parse(Map<String, dynamic> json) => ProviderSummary(
    json['providerId'] as String,
    json['displayName'] as String,
    PublicationVisibility.values.byName(
      (json['publicationState'] as String).toLowerCase(),
    ),
    List<String>.from(json['origins'] as List),
    List<String>.from(json['domains'] as List),
    LeaseStatus.values.byName((json['leaseStatus'] as String).toLowerCase()),
    json['lastUpdated'] == null
        ? null
        : DateTime.parse(json['lastUpdated'] as String),
    description: json['description'] as String?,
    provenance: _providerProvenance(json),
  );
}

class ProviderPage {
  const ProviderPage(
    this.composition,
    this.items,
    this.nextCursor,
    this.leaseRefreshToken,
  );
  final InstallationComposition composition;
  final List<ProviderSummary> items;
  final String? nextCursor, leaseRefreshToken;
  factory ProviderPage.parse(String body) {
    final json = jsonDecode(body) as Map<String, dynamic>;
    return ProviderPage(
      InstallationComposition.parse(
        json['composition'] as Map<String, dynamic>,
      ),
      (json['items'] as List)
          .map((e) => ProviderSummary.parse(e as Map<String, dynamic>))
          .toList(),
      json['nextCursor'] as String?,
      json['leaseRefreshToken'] as String?,
    );
  }

  factory ProviderPage.parseLight(String body) {
    final json = jsonDecode(body) as Map<String, dynamic>;
    return ProviderPage(
      InstallationComposition.parse(
        json['composition'] as Map<String, dynamic>,
      ),
      (json['items'] as List)
          .map(
            (item) => ProviderSummary.light(
              (item as Map<String, dynamic>)['providerId'] as String,
              visibility: PublicationVisibility.values.byName(
                ((item['publicationState'] as String?) ?? 'CURRENT')
                    .toLowerCase(),
              ),
              displayName: item['displayName'] as String?,
              description: item['description'] as String?,
              provenance: _providerProvenance(item),
              origins: List<String>.from(item['origins'] as List? ?? const []),
              leaseStatus: LeaseStatus.values.byName(
                ((item['leaseStatus'] as String?) ?? 'UNKNOWN').toLowerCase(),
              ),
              lastUpdated: item['lastUpdated'] == null
                  ? null
                  : DateTime.parse(item['lastUpdated'] as String),
            ),
          )
          .toList(),
      json['nextCursor'] as String?,
      null,
    );
  }
}

class ProviderSearchCriteria {
  const ProviderSearchCriteria({
    this.query = '',
    this.origin,
    this.domain,
    this.leaseStatus,
    this.visibility = PublicationVisibility.current,
    this.pageSize = 16,
    this.cursor,
  });
  final String query;
  final String? origin, domain, leaseStatus, cursor;
  final PublicationVisibility visibility;
  final int pageSize;
  Map<String, dynamic> toJson() => {
    if (query.isNotEmpty) 'query': query,
    if (origin != null) 'origin': origin,
    if (domain != null) 'domain': domain,
    if (leaseStatus != null) 'leaseStatus': leaseStatus,
    'visibility': visibility.name.toUpperCase(),
    'pageSize': pageSize,
    if (cursor != null) 'cursor': cursor,
  };
}

class LeaseRefreshResponse {
  const LeaseRefreshResponse(this.observedAt, this.statuses);
  final DateTime observedAt;
  final Map<String, LeaseStatus> statuses;
  factory LeaseRefreshResponse.parse(String body) {
    final json = jsonDecode(body) as Map<String, dynamic>;
    return LeaseRefreshResponse(DateTime.parse(json['observedAt'] as String), {
      for (final item in json['items'] as List)
        (item as Map<String, dynamic>)['providerId'] as String: LeaseStatus
            .values
            .byName((item['leaseStatus'] as String).toLowerCase()),
    });
  }
}
