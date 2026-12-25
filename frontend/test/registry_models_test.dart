// SPDX-License-Identifier: Apache-2.0
import 'package:flutter_test/flutter_test.dart';
import 'package:karabakom_studio/app/provider_detail_models.dart';
import 'package:karabakom_studio/app/registry_models.dart';

import 'package:karabakom_studio/app/registry_presentation.dart'
    show domainLabel;
import 'package:karabakom_studio/l10n/app_localizations_en.dart';
import 'package:karabakom_studio/l10n/app_localizations_it.dart';

void main() {
  test('OpenAPI field names preserve the selector and real schema properties', () {
    DetailRow field(String category, List<String> path) => DetailRow.parse(
      ProviderSection.mapping,
      {
        'offeringRevisionIri': 'urn:test:revision',
        'evidenceId': 'urn:test:evidence',
        'targetIri': 'urn:test:asset',
        'edition': 'urn:test:edition',
        'category': category,
        'targetSelector': path,
      },
    );
    for (final operation in ['get', 'update']) {
      final path = ['operations', operation, 'parameters', 'workOrderId', 'schema'];
      final row = field('PARAMETER', path);
      expect(row.cells.first, 'workOrderId');
      expect(
        row.references.where((r) => r.$1 == DetailField.selector).map((r) => r.$2),
        path,
      );
    }
    final input = ['operations', 'create', 'requestBody', 'content', 'application/json', 'schema'];
    final output = ['operations', 'get', 'responses', '200', 'content', 'application/json', 'schema'];
    expect(field('INPUT', input).cells.first, isNull);
    expect(field('OUTPUT', output).cells.first, isNull);
    expect(field('INPUT', [...input, 'properties', 'schema']).cells.first, 'schema');
    expect(field('OUTPUT', [...output, 'properties', 'workOrderId']).cells.first, 'workOrderId');
    expect(field('PARAMETER', ['operations', 'get', 'parameters', 'schema', 'schema']).cells.first, 'schema');
  });

  test('Italian counts use singular and plural', () {
    final s = AppLocalizationsIt();
    expect(s.reviewAutoCount(1), '1 automatica');
    expect(s.reviewAiCount(1), '1 assistita da IA');
    expect(s.reviewAutoCount(2), '2 automatiche');
    expect(s.reviewAiCount(0), '0 assistite da IA');
  });

  test('healthcare follows the interface language', () {
    expect(domainLabel(AppLocalizationsEn(), 'HEALTHCARE'), 'Healthcare');
    expect(domainLabel(AppLocalizationsIt(), 'HEALTHCARE'), 'Sanità');
  });

  test('energy, IoT and building labels follow the interface language', () {
    const sectors = ['ENERGY', 'IOT', 'SMART_BUILDINGS'];
    expect(sectors.map((id) => domainLabel(AppLocalizationsEn(), id)), [
      'Energy',
      'Internet of Things',
      'Smart Buildings',
    ]);
    expect(sectors.map((id) => domainLabel(AppLocalizationsIt(), id)), [
      'Energia',
      'Internet delle cose',
      'Edifici intelligenti',
    ]);
  });

  test('retail sector retains its server identity across languages', () {
    final sector = InstallationComposition(['RETAIL']).installedSectors.single;
    expect(domainLabel(AppLocalizationsEn(), sector), 'Retail and E-commerce');
    expect(
      domainLabel(AppLocalizationsIt(), sector),
      'Commercio al dettaglio ed e-commerce',
    );
  });

  test('mapping origin alone never establishes human confirmation', () {
    DetailRow mapping(Map<String, dynamic> evidence) =>
        DetailRow.parse(ProviderSection.mapping, {
          'offeringRevisionIri': 'urn:test:revision',
          'evidenceId': 'urn:test:evidence',
          'targetIri': 'urn:test:asset',
          'edition': 'urn:test:edition',
          'category': 'PARAMETER',
          'targetSelector': ['assetId'],
          ...evidence,
        });

    for (final source in ['AUTOMATIC', 'ASSISTED', 'MANUAL']) {
      final row = mapping({'matchSource': source, 'humanConfirmed': true});
      expect(row.matchSource, source);
      expect(row.humanConfirmed, isTrue);
      expect(mapping({'matchSource': source}).humanConfirmed, isFalse);
    }
    final automatic = mapping({
      'matchSource': 'AUTOMATIC',
      'humanConfirmed': false,
    });
    expect(automatic.humanConfirmed, isFalse);
    expect(mapping({'humanConfirmed': null}).humanConfirmed, isFalse);
  });

  test('provider page preserves backend identities and composition', () {
    final page = ProviderPage.parse(
      '''{
      "composition":{"installedSectors":["BANKING","INSURANCE"]},
      "items":[{"providerId":"provider_1","displayName":"Provider One",
        "publicationState":"CURRENT","origins":["NATIVE","MCP"],
        "domains":["BANKING","INSURANCE"],"leaseStatus":"UNKNOWN",
        "lastUpdated":null}],"nextCursor":"opaque","leaseRefreshToken":"anchor"}''',
    );
    expect(page.composition.showsDomains, isTrue);
    expect(page.items.single.providerId, 'provider_1');
    expect(page.items.single.origins, ['NATIVE', 'MCP']);
    expect(page.items.single.domains, ['BANKING', 'INSURANCE']);
    expect(page.items.single.leaseStatus, LeaseStatus.unknown);
    expect(page.items.single.lastUpdated, isNull);
    expect(page.nextCursor, 'opaque');
    expect(InstallationComposition(['BANKING']).showsDomains, isFalse);
    expect(InstallationComposition([]).showsDomains, isFalse);
  });

  test('search only sends supported criteria and cursor', () {
    expect(const ProviderSearchCriteria().toJson(), {
      'visibility': 'CURRENT',
      'pageSize': 16,
    });
    expect(
      const ProviderSearchCriteria(
        query: 'Loan',
        origin: 'OPENAPI',
        domain: 'UNCLASSIFIED',
        leaseStatus: 'ACTIVE',
        visibility: PublicationVisibility.withdrawn,
        pageSize: 64,
        cursor: 'opaque',
      ).toJson(),
      {
        'query': 'Loan',
        'origin': 'OPENAPI',
        'domain': 'UNCLASSIFIED',
        'leaseStatus': 'ACTIVE',
        'visibility': 'WITHDRAWN',
        'pageSize': 64,
        'cursor': 'opaque',
      },
    );
  });

  test(
    'light provider preserves authorized text and an absent name fallback',
    () {
      final page = ProviderPage.parseLight(
        '''{"composition":{"installedSectors":[]},"items":[
        {"providerId":"provider_1","publicationState":"CURRENT",
         "displayName":"Provider One","description":"Actual source text",
         "origins":["MCP"],"leaseStatus":"ACTIVE",
         "lastUpdated":"2026-12-18T10:00:00Z"},
        {"providerId":"provider_2","publicationState":"CURRENT"}
      ],"nextCursor":null}''',
      );
      expect(page.items.first.displayName, 'Provider One');
      expect(page.items.first.description, 'Actual source text');
      expect(page.items.first.origins, ['MCP']);
      expect(page.items.first.leaseStatus, LeaseStatus.active);
      expect(
        page.items.first.withLease(LeaseStatus.expiring).description,
        'Actual source text',
      );
      expect(page.items.last.displayName, 'provider_2');
      expect(page.items.last.description, isNull);
    },
  );

  test('lease response updates exact provider statuses', () {
    final result = LeaseRefreshResponse.parse(
      '''{"observedAt":"2026-12-16T08:00:00Z",
      "items":[{"providerId":"provider_1","leaseStatus":"EXPIRING"}]}''',
    );
    expect(result.statuses, {'provider_1': LeaseStatus.expiring});
  });
}
