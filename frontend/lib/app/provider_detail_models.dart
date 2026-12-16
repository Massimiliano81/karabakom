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
}

enum DetailField {
  capability,
  capabilityRevision,
  offering,
  offeringRevision,
  assetRevision,
  contract,
  contractRevision,
  origin,
  sourceId,
  sourceRevision,
  bindingRevision,
  target,
  edition,
  category,
  evidence,
  selector,
  instance,
  lease,
  expiration,
  event,
  time,
  eventId,
  affectedResource,
  affectedRevision,
  registrationId,
}

List<DetailField> sectionColumns(ProviderSection section) {
  return switch (section) {
    ProviderSection.capabilities => [
      DetailField.capability,
      DetailField.offering,
      DetailField.offeringRevision,
    ],
    ProviderSection.contracts => [
      DetailField.contract,
      DetailField.contractRevision,
      DetailField.origin,
    ],
    ProviderSection.mapping => [
      DetailField.target,
      DetailField.edition,
      DetailField.category,
      DetailField.offeringRevision,
    ],
    ProviderSection.instances => [
      DetailField.instance,
      DetailField.lease,
      DetailField.expiration,
    ],
    ProviderSection.history => [
      DetailField.event,
      DetailField.time,
      DetailField.eventId,
    ],
  };
}

class DetailRow {
  const DetailRow(this.cells, this.references);

  final List<String?> cells;
  final List<(DetailField, String)> references;

  factory DetailRow.parse(ProviderSection section, Map<String, dynamic> json) {
    String required(String key) => json[key] as String;
    String? optional(String key) => json[key] as String?;
    Iterable<String> values(String key) => List<String>.from(json[key] as List);
    final references = <(DetailField, String)>[];
    String reference(DetailField field, String key) {
      final value = required(key);
      references.add((field, value));
      return value;
    }

    void add(DetailField field, String? value) {
      if (value != null) references.add((field, value));
    }

    final List<String?> cells;
    switch (section) {
      case ProviderSection.capabilities:
        cells = [
          reference(DetailField.capability, 'capabilityIri'),
          reference(DetailField.offering, 'offeringIri'),
          reference(DetailField.offeringRevision, 'offeringRevisionIri'),
        ];
        add(DetailField.capabilityRevision, optional('capabilityRevisionIri'));
        reference(DetailField.assetRevision, 'assetRevisionIri');
      case ProviderSection.contracts:
        cells = [
          reference(DetailField.contract, 'contractIri'),
          reference(DetailField.contractRevision, 'contractRevisionIri'),
          optional('origin'),
        ];
        add(DetailField.sourceId, optional('sourceId'));
        add(DetailField.sourceRevision, optional('sourceRevision'));
        add(DetailField.bindingRevision, optional('bindingRevisionIri'));
      case ProviderSection.mapping:
        cells = [
          reference(DetailField.target, 'targetIri'),
          reference(DetailField.edition, 'edition'),
          reference(DetailField.category, 'category'),
          reference(DetailField.offeringRevision, 'offeringRevisionIri'),
        ];
        reference(DetailField.evidence, 'evidenceId');
        for (final selector in values('targetSelector')) {
          add(DetailField.selector, selector);
        }
      case ProviderSection.instances:
        cells = [
          reference(DetailField.instance, 'instanceId'),
          LeaseStatus.values.byName(required('leaseStatus').toLowerCase()).name,
          DateTime.parse(required('expiresAt')).toIso8601String(),
        ];
        reference(DetailField.assetRevision, 'assetRevisionIri');
        for (final value in values('offeringRevisionIris')) {
          add(DetailField.offeringRevision, value);
        }
        for (final value in values('bindingRevisionIris')) {
          add(DetailField.bindingRevision, value);
        }
      case ProviderSection.history:
        cells = [
          required('type'),
          DateTime.parse(required('at')).toIso8601String(),
          reference(DetailField.eventId, 'eventId'),
        ];
        for (final revision in json['revisions'] as List) {
          add(DetailField.affectedResource, revision['iri'] as String?);
          add(DetailField.affectedRevision, revision['revisionIri'] as String);
        }
        add(DetailField.registrationId, optional('registrationId'));
    }
    return DetailRow(cells, references);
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
}
