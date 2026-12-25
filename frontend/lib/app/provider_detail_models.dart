// SPDX-License-Identifier: Apache-2.0
import 'dart:convert';

import 'registry_models.dart';

enum ProviderSection {
  capabilities('capabilities'),
  contracts('contracts'),
  mapping('semantic-mapping'),
  instances('instances'),
  history('history');

  const ProviderSection(this.route);
  final String route;
}

class ProviderDetail {
  const ProviderDetail(this.provider, this.sections);

  final ProviderSummary provider;
  final List<ProviderSection> sections;

  factory ProviderDetail.parse(
    String body,
    String providerId,
    PublicationVisibility visibility,
  ) {
    final json = jsonDecode(body) as Map<String, dynamic>;
    final provider = ProviderSummary.parse(
      json['provider'] as Map<String, dynamic>,
    );
    if (provider.providerId != providerId ||
        provider.publicationState != visibility) {
      throw const FormatException('Unexpected provider view');
    }
    final available = List<String>.from(json['availableSections'] as List);
    return ProviderDetail(provider, [
      for (final section in ProviderSection.values)
        if (available.contains(section.route) &&
            (visibility == PublicationVisibility.current ||
                section == ProviderSection.history))
          section,
    ]);
  }

  factory ProviderDetail.parseLight(String body, String providerId) {
    final json = jsonDecode(body) as Map<String, dynamic>;
    if (json['providerId'] != providerId) {
      throw const FormatException('Unexpected provider view');
    }
    final visibility = PublicationVisibility.values.byName(
      ((json['publicationState'] as String?) ?? 'CURRENT').toLowerCase(),
    );
    return ProviderDetail(
      ProviderSummary.light(
        providerId,
        visibility: visibility,
        displayName: json['displayName'] as String?,
        description: json['description'] as String?,
        provenance: {
          for (final entry
              in (json['provenance'] as Map<String, dynamic>? ?? const {})
                  .entries)
            entry.key: Map<String, String>.from(entry.value as Map),
        },
        origins: List<String>.from(json['origins'] as List? ?? const []),
        leaseStatus: LeaseStatus.values.byName(
          ((json['leaseStatus'] as String?) ?? 'UNKNOWN').toLowerCase(),
        ),
        lastUpdated: json['lastUpdated'] == null
            ? null
            : DateTime.parse(json['lastUpdated'] as String),
      ),
      visibility == PublicationVisibility.current
          ? ProviderSection.values
          : const [ProviderSection.history],
    );
  }
}

enum DetailField {
  providerId,
  capability,
  canonicalDefinition,
  meaning,
  description,
  providerDescription,
  version,
  capabilityRevision,
  offering,
  offeringRevision,
  assetRevision,
  contract,
  agent,
  technicalName,
  contractRevision,
  origin,
  sourceId,
  sourceRevision,
  bindingRevision,
  target,
  providerField,
  businessSource,
  ontology,
  edition,
  category,
  evidence,
  selector,
  instance,
  lease,
  authorizedCapabilities,
  lastHeartbeat,
  expiration,
  event,
  time,
  eventId,
  affectedResource,
  affectedRevision,
  registrationId,
  approvalMode,
  publicationId,
  successorPublication,
}

List<DetailField> sectionColumns(ProviderSection section) {
  return switch (section) {
    ProviderSection.capabilities => [
      DetailField.capability,
      DetailField.canonicalDefinition,
      DetailField.offering,
      DetailField.providerDescription,
    ],
    ProviderSection.contracts => [
      DetailField.contract,
      DetailField.description,
      DetailField.origin,
      DetailField.version,
    ],
    ProviderSection.mapping => [
      DetailField.providerField,
      DetailField.target,
      DetailField.meaning,
      DetailField.category,
      DetailField.businessSource,
    ],
    ProviderSection.instances => [
      DetailField.instance,
      DetailField.lease,
      DetailField.authorizedCapabilities,
      DetailField.lastHeartbeat,
      DetailField.expiration,
    ],
    ProviderSection.history => [
      DetailField.event,
      DetailField.time,
      DetailField.affectedResource,
    ],
  };
}

class DetailRow {
  const DetailRow(
    this.cells,
    this.references, {
    this.secondary = const [],
    this.metadata = const {},
    this.matchSource,
    this.humanConfirmed = false,
    this.meaningIsDefinition = false,
    this.selectionKey,
    this.assetOnly,
  });

  final List<String?> cells;
  final List<(DetailField, String)> references;
  final List<String?> secondary;
  final Map<String, Map<String, String>> metadata;
  final String? matchSource;
  final bool humanConfirmed;
  final bool meaningIsDefinition;
  final String? selectionKey;
  final bool? assetOnly;

  DetailRow describedBy(DetailRow detail) => DetailRow(
    detail.cells,
    {...detail.references, ...references}.toList(),
    secondary: detail.secondary,
    metadata: detail.metadata,
    matchSource: detail.matchSource,
    humanConfirmed: detail.humanConfirmed,
    meaningIsDefinition: detail.meaningIsDefinition,
    selectionKey: selectionKey,
    assetOnly: assetOnly,
  );

  String? referenceFor(DetailField field) {
    for (final reference in references) {
      if (reference.$1 == field) return reference.$2;
    }
    return null;
  }

  factory DetailRow.light(ProviderSection section, Map<String, dynamic> json) {
    String? value(String key) => json[key] as String?;
    return switch (section) {
      ProviderSection.capabilities => DetailRow(
        [null, null, value('name'), value('description')],
        [
          (DetailField.capability, value('capabilityIri')!),
          (DetailField.offering, value('offeringIri')!),
          (DetailField.offeringRevision, value('offeringRevisionIri')!),
          if (value('assetRevisionIri') != null)
            (DetailField.assetRevision, value('assetRevisionIri')!),
          if (value('publicationId') != null)
            (DetailField.publicationId, value('publicationId')!),
          if (value('registrationRevision') != null)
            (DetailField.sourceRevision, value('registrationRevision')!),
        ],
      ),
      ProviderSection.contracts => DetailRow(
        [
          value('name'),
          value('description'),
          value('origin'),
          value('version'),
        ],
        [
          (DetailField.contract, value('contractIri')!),
          (DetailField.contractRevision, value('contractRevisionIri')!),
          if (value('bindingRevisionIri') != null)
            (DetailField.bindingRevision, value('bindingRevisionIri')!),
        ],
        selectionKey: value('selectionKey'),
      ),
      ProviderSection.mapping => DetailRow.parse(section, json),
      ProviderSection.instances => DetailRow(
        [
          value('instanceId'),
          LeaseStatus.values.byName(value('leaseStatus')!.toLowerCase()).name,
          null,
          value('lastHeartbeatAt'),
          value('expiresAt'),
        ],
        [(DetailField.instance, value('instanceId')!)],
        assetOnly: json['assetOnly'] as bool?,
      ),
      ProviderSection.history => DetailRow(
        [value('type'), value('at'), value('affectedReference')],
        [
          (DetailField.eventId, value('eventId')!),
          if (value('registrationId') != null)
            (DetailField.registrationId, value('registrationId')!),
          if (value('registrationRevision') != null)
            (DetailField.sourceRevision, value('registrationRevision')!),
          if (value('successorPublicationId') != null)
            (
              DetailField.successorPublication,
              value('successorPublicationId')!,
            ),
          if (value('affectedReference') != null)
            (DetailField.affectedResource, value('affectedReference')!),
        ],
      ),
    };
  }

  factory DetailRow.parse(
    ProviderSection section,
    Map<String, dynamic> json, {
    String? selectionKey,
  }) {
    String required(String key) => json[key] as String;
    String? optional(String key) => json[key] as String?;
    String? display(String key) =>
        (json[key] as Map<String, dynamic>?)?['value'] as String?;
    String readable(String exact) =>
        'Reference: ${exact.length < 48 ? exact : '${exact.substring(0, 40)}…'}';
    Iterable<String> values(String key) => List<String>.from(json[key] as List);
    final references = <(DetailField, String)>[];
    final metadata = <String, Map<String, String>>{};
    void provenance(String key) {
      final value = json[key];
      if (value is! Map<String, dynamic>) return;
      final facts = <String, String>{};
      for (final field in [
        'role',
        'source',
        'sourceRevision',
        'language',
        'predicate',
        'graphIri',
        'ontologyIri',
        'edition',
      ]) {
        if (value[field] is String) facts[field] = value[field] as String;
      }
      metadata[key] = facts;
    }

    String reference(DetailField field, String key) {
      final value = required(key);
      references.add((field, value));
      return value;
    }

    void add(DetailField field, String? value) {
      if (value != null) references.add((field, value));
    }

    final List<String?> cells;
    List<String?> secondary = const [];
    var meaningIsDefinition = false;
    switch (section) {
      case ProviderSection.capabilities:
        final capability = reference(DetailField.capability, 'capabilityIri');
        final offering = reference(DetailField.offering, 'offeringIri');
        cells = [
          display('canonicalLabel') ?? readable(capability),
          display('canonicalDescription'),
          display('offeringName') ?? readable(offering),
          display('offeringDescription'),
        ];
        reference(DetailField.offeringRevision, 'offeringRevisionIri');
        add(DetailField.capabilityRevision, optional('capabilityRevisionIri'));
        reference(DetailField.assetRevision, 'assetRevisionIri');
        add(DetailField.technicalName, display('technicalName'));
        for (final key in [
          'canonicalLabel',
          'canonicalDescription',
          'offeringName',
          'offeringDescription',
          'technicalName',
        ]) {
          provenance(key);
        }
      case ProviderSection.contracts:
        reference(DetailField.contract, 'contractIri');
        cells = [
          display('title'),
          display('description'),
          optional('origin'),
          display('version'),
        ];
        add(DetailField.agent, display('agentName'));
        add(DetailField.agent, display('agentDescription'));
        reference(DetailField.contractRevision, 'contractRevisionIri');
        add(DetailField.sourceId, optional('sourceId'));
        add(DetailField.sourceRevision, optional('sourceRevision'));
        add(DetailField.bindingRevision, optional('bindingRevisionIri'));
        for (final key in [
          'title',
          'description',
          'version',
          'agentName',
          'agentDescription',
        ]) {
          provenance(key);
        }
      case ProviderSection.mapping:
        final target = reference(DetailField.target, 'targetIri');
        final selector = values('targetSelector').toList();
        // In a normalized OpenAPI parameter the trailing schema is structural.
        final sourceField = switch (selector) {
          ['operations', _, 'parameters', final name, 'schema']
              when required('category') == 'PARAMETER' ||
                  required('category') == 'INPUT' =>
            name,
          ['operations', _, 'requestBody', 'content', _, 'schema'] ||
          ['operations', _, 'responses', _, 'content', _, 'schema'] => null,
          [] => null,
          _ => selector.last,
        };
        final edition = required('edition');
        meaningIsDefinition = display('definition') != null;
        cells = [
          required('category') == 'CAPABILITY'
              ? 'CAPABILITY'
              : sourceField == null ||
                    Uri.tryParse(sourceField)?.hasScheme == true
              ? null
              : sourceField,
          display('conceptLabel') ?? readable(target),
          display('definition') ?? display('conceptDescription'),
          reference(DetailField.category, 'category'),
          edition.startsWith('urn:karabakom:enterprise:vocabulary:v-')
              ? 'ENTERPRISE'
              : optional('ontologyIri')?.startsWith(
                      'https://karabakom.org/karabakom/ontology/native/',
                    ) ==
                    true
              ? 'NATIVE'
              : null,
        ];
        add(DetailField.ontology, optional('ontologyIri'));
        reference(DetailField.edition, 'edition');
        reference(DetailField.offeringRevision, 'offeringRevisionIri');
        reference(DetailField.evidence, 'evidenceId');
        for (final part in selector) {
          add(DetailField.selector, part);
        }
        for (final key in [
          'conceptLabel',
          'definition',
          'conceptDescription',
        ]) {
          provenance(key);
        }
      case ProviderSection.instances:
        final expiration = required('expiresAt');
        final heartbeat = optional('lastHeartbeatAt');
        final names = json['capabilityNames'] is List
            ? values('capabilityNames').toList()
            : <String>[];
        cells = [
          reference(DetailField.instance, 'instanceId'),
          LeaseStatus.values.byName(required('leaseStatus').toLowerCase()).name,
          names.isEmpty ? null : names.join(', '),
          heartbeat,
          DateTime.parse(expiration).toIso8601String(),
        ];
        add(DetailField.expiration, expiration);
        reference(DetailField.assetRevision, 'assetRevisionIri');
        for (final value in values('offeringRevisionIris')) {
          add(DetailField.offeringRevision, value);
        }
        for (final value in values('bindingRevisionIris')) {
          add(DetailField.bindingRevision, value);
        }
      case ProviderSection.history:
        final at = required('at');
        final revisions = json['revisions'] as List;
        final affected = [
          for (final revision in revisions)
            (revision['name'] as Map<String, dynamic>?)?['value'] as String? ??
                readable(
                  (revision['iri'] as String?) ??
                      revision['revisionIri'] as String,
                ),
        ];
        cells = [
          required('type'),
          DateTime.parse(at).toIso8601String(),
          affected.isEmpty ? null : affected.join('\n'),
        ];
        add(DetailField.time, at);
        reference(DetailField.eventId, 'eventId');
        for (final revision in revisions) {
          add(DetailField.affectedResource, revision['iri'] as String?);
          add(DetailField.affectedRevision, revision['revisionIri'] as String);
        }
        add(DetailField.registrationId, optional('registrationId'));
        add(DetailField.approvalMode, optional('approvalMode'));
        for (final revision in revisions) {
          final name = revision['name'];
          if (name is Map<String, dynamic>) {
            final facts = <String, String>{};
            for (final field in [
              'role',
              'source',
              'sourceRevision',
              'language',
              'predicate',
              'graphIri',
              'ontologyIri',
              'edition',
            ]) {
              if (name[field] is String) facts[field] = name[field] as String;
            }
            metadata['history:${revision['revisionIri']}'] = facts;
          }
        }
    }
    return DetailRow(
      cells,
      references,
      secondary: secondary,
      metadata: metadata,
      matchSource: section == ProviderSection.mapping
          ? optional('matchSource')
          : null,
      humanConfirmed:
          section == ProviderSection.mapping && json['humanConfirmed'] == true,
      meaningIsDefinition: meaningIsDefinition,
      selectionKey: optional('selectionKey') ?? selectionKey,
    );
  }
}

enum RuntimeObservation { observed, unavailable }

class ProviderSectionPage {
  const ProviderSectionPage(
    this.items,
    this.nextCursor,
    this.observation,
    this.observedAt,
  );

  final List<DetailRow> items;
  final String? nextCursor;
  final RuntimeObservation? observation;
  final DateTime? observedAt;

  factory ProviderSectionPage.parse(
    String body,
    String providerId,
    ProviderSection section,
  ) {
    final json = jsonDecode(body) as Map<String, dynamic>;
    if (json['providerId'] != providerId) {
      throw const FormatException('Unexpected section provider');
    }
    final items = (json['items'] as List)
        .map((item) => DetailRow.parse(section, item as Map<String, dynamic>))
        .toList();
    final nextCursor = json['nextCursor'] as String?;
    if (section != ProviderSection.instances) {
      return ProviderSectionPage(items, nextCursor, null, null);
    }
    final observation = RuntimeObservation.values.byName(
      (json['observation'] as String).toLowerCase(),
    );
    final observedAt = DateTime.parse(json['observedAt'] as String);
    return observation == RuntimeObservation.unavailable
        ? ProviderSectionPage(const [], null, observation, observedAt)
        : ProviderSectionPage(items, nextCursor, observation, observedAt);
  }

  factory ProviderSectionPage.parseLight(
    String body,
    String providerId,
    ProviderSection section,
  ) {
    final json = jsonDecode(body) as Map<String, dynamic>;
    if (json['providerId'] != providerId) {
      throw const FormatException('Unexpected section provider');
    }
    return ProviderSectionPage(
      (json['items'] as List)
          .map((item) => DetailRow.light(section, item as Map<String, dynamic>))
          .toList(),
      json['nextCursor'] as String?,
      json['observed'] == false
          ? RuntimeObservation.unavailable
          : json['observed'] == true
          ? RuntimeObservation.observed
          : null,
      json['observedAt'] == null
          ? null
          : DateTime.parse(json['observedAt'] as String),
    );
  }
}
