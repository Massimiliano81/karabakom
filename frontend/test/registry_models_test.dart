// SPDX-License-Identifier: Apache-2.0
import 'package:flutter_test/flutter_test.dart';
import 'package:karabakom_studio/app/registry_models.dart';

void main() {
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

  test('lease response updates exact provider statuses', () {
    final result = LeaseRefreshResponse.parse(
      '''{"observedAt":"2026-12-16T08:00:00Z",
      "items":[{"providerId":"provider_1","leaseStatus":"EXPIRING"}]}''',
    );
    expect(result.statuses, {'provider_1': LeaseStatus.expiring});
  });
}
