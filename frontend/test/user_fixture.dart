// SPDX-License-Identifier: Apache-2.0
const userId = '11111111-1111-1111-1111-111111111111';
const adminId = '00000000-0000-0000-0000-000000000001';

Map<String, dynamic> ordinary({
  int version = 0,
  List<String> roles = const [],
}) => {
  'id': userId,
  'kind': 'OIDC_HUMAN',
  'issuer': 'https://issuer.example',
  'subject': 'subject-1',
  'displayName': 'Sample Person',
  'email': 'sample@example.test',
  'state': roles.isEmpty ? 'PENDING' : 'ACTIVE',
  'version': version,
  'roles': roles,
  'lastLoginAt': '2026-12-15T10:00:00Z',
  'registeredAt': '2026-12-15T09:00:00Z',
  'registryResources': <String>[],
  'discoveryResources': <String>[],
  'reviewRevisions': <String, dynamic>{},
  'mappingReviewRevisions': <String>[],
  'directCompatibilityPermissions': <String>[],
};
