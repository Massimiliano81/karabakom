// SPDX-License-Identifier: Apache-2.0
import 'dart:async';
import 'dart:convert';
import 'dart:io';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:karabakom_studio/app/studio_app.dart';
import 'package:karabakom_studio/auth/auth_service.dart';

void main() {
  testWidgets('Triage filters the full group and avoids inferred causes', (tester) async {
    final workspace = await _Workspace.open(tester);
    workspace.searches.single.reply(_page('First'));
    await tester.pumpAndSettle();
    final requests = <Map<String, dynamic>>[];
    workspace.approval = (request) {
      final fields = jsonDecode(request.body) as Map<String, dynamic>;
      requests.add(fields);
      return http.Response(jsonEncode({
        'head': 'h',
        'more': fields['group'] == null,
        'items': [
          for (final status in fields['group'] == null
              ? ['QUEUED']
              : ['INFRASTRUCTURE_FAILURE', 'AWAITING_REPLAY', 'AUTHORIZATION_REQUIRED'])
            {
              'registration': status,
              'qualificationRevision': 'q',
              'provider': 'Provider $status',
              'origin': 'A2A',
              'category': 'QUALIFICATION_FAILED',
              'received': '2026-12-19T15:00:00Z',
              'assistanceStatus': status,
            },
        ],
      }), 200);
    };
    await tester.tap(find.text('Triage'));
    await tester.pumpAndSettle();
    expect(find.text('Qualification pending'), findsOneWidget);
    expect(find.text('In progress (1)'), findsNothing);
    await tester.tap(find.text('Registration group'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Requires attention · Service'));
    await tester.pumpAndSettle();
    expect(requests.last['group'], 'SERVICE');
    expect(requests.last.containsKey('after'), isFalse);
    for(final label in ['Assistance unavailable', 'Qualification interrupted', 'Authorization required']) {
      expect(find.text(label), findsOneWidget);
    }
    expect(find.textContaining('timeout'), findsNothing);
    expect(find.text('Qualification pending'), findsNothing);
    await workspace.close();
  });

  testWidgets('Triage separates active work and service issues', (
    tester,
  ) async {
    final workspace = await _Workspace.open(tester);
    workspace.searches.single.reply(_page('First'));
    await tester.pumpAndSettle();
    final rows = [
      for (final status in ['DISPATCHED', 'DELIVERY_UNKNOWN'])
        {
          'registration': status,
          'qualificationRevision': 'q',
          'provider': 'Provider $status',
          'origin': 'OPENAPI',
          'category': 'QUALIFICATION_FAILED',
          'received': '2026-12-19T15:00:00Z',
          'assistanceStatus': status,
        },
    ];
    workspace.approval = (request) {
      final id = jsonDecode(request.body)['registration'];
      return http.Response(
        jsonEncode({
          'head': 'h',
          'more': false,
          if (id != null) ...rows.firstWhere((r) => r['registration'] == id),
          'items': id == null ? rows : [],
        }),
        200,
      );
    };
    await tester.tap(find.text('Triage'));
    await tester.pumpAndSettle();
    expect(find.text('Automatic qualification failed'), findsNothing);
    expect(find.text('Assistance in progress'), findsOneWidget);
    expect(find.text('Request outcome unknown'), findsOneWidget);
    await tester.ensureVisible(find.text('In progress (1)'));
    await tester.tap(find.text('In progress (1)'));
    await tester.pumpAndSettle();
    expect(find.text('Assistance in progress'), findsNothing);
    tester.view.physicalSize = const Size(390, 844);
    await tester.pumpAndSettle();
    await tester.ensureVisible(find.text('Provider DELIVERY_UNKNOWN'));
    await tester.tap(find.text('Provider DELIVERY_UNKNOWN'));
    await tester.pumpAndSettle();
    expect(find.textContaining('whether the service received'), findsOneWidget);
    expect(find.text('In progress (1)'), findsNothing);
    await tester.ensureVisible(find.text('All registrations'));
    await tester.tap(find.text('All registrations'));
    await tester.pumpAndSettle();
    expect(find.text('In progress (1)'), findsOneWidget);
    expect(find.text('Assistance in progress'), findsNothing);
    await workspace.close();
  });

  for (final (origin, code, advice) in [
    ('OPENAPI', 'LOW_CONFIDENCE', 'Clarify the capability'),
    ('A2A', 'CONFIDENCE_UNAVAILABLE', 'Clarify the capability'),
    (
      'NATIVE',
      'INCOMPLETE_TECHNICAL_CONTRACT',
      'correct the authoritative contract',
    ),
    ('MCP', 'MISSING_OUTPUT_SCHEMA', 'Only inputSchema is mandatory'),
    (
      'A2A',
      'MISSING_STRUCTURED_CONTRACT',
      'Structured skill contracts are optional',
    ),
  ]) {
    testWidgets('$origin Triage directs technical corrections upstream', (
      tester,
    ) async {
      final workspace = await _Workspace.open(tester);
      workspace.searches.single.reply(_page('First'));
      await tester.pumpAndSettle();
      final row = {
        'registration': 'r',
        'qualificationRevision': 'q',
        'provider': 'Precision Works',
        'origin': origin,
        'category': code,
        'received': '2026-12-19T15:00:00Z',
        'count': 1,
      };
      workspace.approval = (request) {
        final fields = jsonDecode(request.body) as Map<String, dynamic>;
        return http.Response(
          jsonEncode({
            'head': 'h',
            'more': false,
            if (fields.containsKey('registration')) ...{
              ...row,
              'items': [
                {
                  'category': '',
                  'path': ['production'],
                  if (code == 'LOW_CONFIDENCE')
                    'assistance': {'confidence': 0.87, 'threshold': 0.95},
                  'code': code,
                  'contract': 'production',
                  'meanings': [],
                },
              ],
            } else
              'items': [row],
          }),
          200,
        );
      };
      await tester.tap(find.text('Triage'));
      await tester.pumpAndSettle();
      await tester.ensureVisible(find.text('Precision Works'));
      await tester.tap(find.text('Precision Works'));
      await tester.pumpAndSettle();
      expect(find.textContaining(advice), findsOneWidget);
      if (code == 'LOW_CONFIDENCE') {
        expect(find.textContaining('87.00%'), findsOneWidget);
        expect(find.textContaining('0.95'), findsOneWidget);
      }
      expect(find.textContaining(code.contains('CONFIDENCE')
          ? 'Provider owner' : 'provider developer'), findsOneWidget);
      await workspace.close();
    });
  }

  testWidgets(
    'Triage loads pinned sections on demand and clears the whole workspace on denial',
    (tester) async {
      final workspace = await _Workspace.open(tester);
      workspace.searches.single.reply(_page('First'));
      await tester.pumpAndSettle();
      final calls = <Map<String, dynamic>>[];
      final row = {
        'registration': 'r',
        'qualificationRevision': 'q',
        'provider': 'Precision Works',
        'origin': 'MCP',
        'category': 'AMBIGUOUS',
        'received': '2026-12-19T15:00:00Z',
        'count': 1,
      };
      workspace.approval = (request) {
        final fields = jsonDecode(request.body) as Map<String, dynamic>;
        calls.add(fields);
        if (fields['section'] == 'validation') return http.Response('', 403);
        return http.Response(
          jsonEncode({
            'head': 'h',
            'more': false,
            if (fields.containsKey('registration')) ...{
              ...row,
              'items': [
                {
                  'category': 'INPUT',
                  'path': ['plant'],
                  'code': 'AMBIGUOUS',
                  'contract': 'production',
                  'meanings': [
                    ['Site', 'Production facility'],
                    ['Factory', 'Processing facility'],
                  ],
                },
              ],
            } else
              'items': [row],
          }),
          200,
        );
      };
      await tester.tap(find.text('Triage'));
      await tester.pumpAndSettle();
      expect(calls.single.containsKey('registration'), isFalse);
      await tester.ensureVisible(find.text('Precision Works'));
      await tester.tap(find.text('Precision Works'));
      await tester.pumpAndSettle();
      expect(calls.last['qualificationRevision'], 'q');
      expect(calls.last['section'], 'issues');
      expect(find.text('Production facility'), findsOneWidget);
      tester.view.physicalSize = const Size(410, 800);
      await tester.pumpAndSettle();
      expect(tester.takeException(), isNull);
      await tester.ensureVisible(find.text('Validation results'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Validation results'));
      await tester.pumpAndSettle();
      expect(calls.length, 3);
      expect(find.text('Precision Works'), findsNothing);
      expect(find.text('Production facility'), findsNothing);
      await workspace.close();
    },
  );

  for (final scenario in [
    'reject',
    'inspect',
    'stale',
    'automatic',
    'reader',
    'compare',
    'expired',
    'incomplete',
    'concurrent',
    'large',
    'locked',
    'revoked',
    'baseline',
    'evidence',
  ]) {
    testWidgets('Approvals evidence $scenario', (tester) async {
      final workspace = await _Workspace.open(tester);
      workspace.searches.single.reply(_page('First'));
      await tester.pumpAndSettle();
      const id = '10000000-0000-4000-8000-000000000001';
      final large = scenario == 'large';
      final lastOffset = large ? 128 : 8;
      final paged = large || scenario == 'inspect' || scenario == 'stale';
      final automatic = scenario == 'automatic';
      final row = {
        'registration': id,
        'qualificationRevision': id,
        'associationDigest': 'a' * 64,
        'provider': large ? 'Extended name ' * 14 : 'Reject report',
        'origin': 'OPENAPI',
        'revision': '3.0',
        'effect': 'FIRST',
        'received': '2026-12-19T15:00:00Z',
        'deterministicCount': paged
            ? lastOffset
            : automatic
            ? 1
            : 0,
        'assistedCount': automatic ? 0 : 1,
      };
      Map<String, dynamic> field(
        bool ai, {
        String canonical = 'accepted',
        String name = 'scrapQty',
      }) => {
        'matchingSource': ai ? 'AI' : 'ENGLISH_3',
        'label': 'Accepted quantity',
        'definition': 'Units that passed inspection.' * (large ? 30 : 1),
        'contract': {
          'canonical': canonical,
          'edition': 'v1',
          'category': 'PROPERTY',
          'direction': 'OUTPUT',
          'selector': ['op', automatic ? r'$' : name],
          'position': {'dataType': 'number'},
          'providerDescription': scenario == 'locked' ? 'Schedule work.' : 'Units discarded after final inspection.',
          if (ai)
            'assistance': {
              'confidence': 0.98,
              'explanation': scenario == 'locked' ? 'Schedules work.' : 'A quantity after inspection.',
              'returnedModel': 'simulator',
              'alternatives': [
                {
                  'iri': canonical,
                  'edition': 'v1',
                  'label': 'Selected duplicate',
                },
                {
                  'iri': 'discarded',
                  'edition': 'v1',
                  'label': 'Discarded quantity',
                },
              ],
              'prompt': 'never display',
            },
        },
      };
      final writes = <Map<String, dynamic>>[];
      final requests = <Map<String, dynamic>>[];
      workspace.approval = (request) {
        final body = jsonDecode(request.body) as Map<String, dynamic>;
        if (!request.url.path.endsWith('/pending')) {
          writes.add(body);
          if (scenario == 'revoked') return http.Response('', 403);
          if (scenario == 'concurrent') return http.Response('', 409);
          return http.Response(
            jsonEncode({
              'registration': id,
              'state': scenario == 'reject' ? 'REJECTED' : 'PUBLISHED',
            }),
            200,
          );
        }
        requests.add(body);
        final offset = int.parse(body['offset'] ?? '0');
        final second = offset == lastOffset;
        final compare = body['section'] == 'changes';
        return http.Response(
          jsonEncode({
            'head': second && scenario == 'stale' ? 'replaced' : id,
            'more': paged && !second && body.containsKey('registration'),
            if (!body.containsKey('registration'))
              'items': [row]
            else ...{
              ...row,
              'canApprove': automatic,
              'canConfirmAssisted': !automatic && !['reader', 'locked'].contains(scenario),
              'canReject': !automatic && scenario != 'reader',
              if (!automatic &&
                  scenario != 'incomplete' &&
                  scenario != 'locked')
                'inspection': 'receipt$offset',
              if (scenario == 'compare' || scenario == 'baseline')
                'comparison': compare && scenario == 'baseline' ? 'changed' : id,
              if (body['section'] == 'evidence') 'matchingPolicy': 'test policy',
              'items': [
                if (compare) ...[
                  {
                    'current': field(true),
                    'previous': field(false),
                    'change': 'UNCHANGED',
                  },
                  {
                    'current': field(true),
                    'previous': field(true, canonical: 'old'),
                    'change': 'ASSOCIATION',
                  },
                  {'current': {...field(true), 'operation': 'Reject report'}, 'change': 'ADDED'},
                  {'previous': {...field(false), 'operation': 'Production log'}, 'change': 'REMOVED'},
                ] else if (paged && !second)
                  for (var i = 0; i < 8; i++)
                    {'current': field(false, name: 'output${offset + i}')}
                else
                  {'current': field(!automatic)},
              ],
            },
          }),
          200,
        );
      };
      Future<void> tap(String label) async {
        final target = find.text(label).last;
        await tester.ensureVisible(target);
        await tester.pumpAndSettle();
        await tester.tap(target);
        await tester.pumpAndSettle();
      }

      await tap('Approvals');
      if (paged) {
        await tap('All match sources');
        await tap('Mixed');
        expect(requests.last['matchSource'], 'MIXED');
      }
      await tap('${row["provider"]} · OpenAPI · 3.0');
      if (paged) {
        expect(
          tester
              .widget<FilledButton>(
                find.widgetWithText(FilledButton, 'Confirm proposal'),
              )
              .onPressed,
          isNull,
        );
        for (var offset = 0; offset < lastOffset; offset += 8) {
          await tap('Next page');
          expect(requests.last['inspection'], 'receipt$offset');
        }
        expect(
          requests.where((r) => r['section'] == 'proposal'),
          hasLength(lastOffset ~/ 8 + 1),
        );
      }
      if (automatic) {
        expect(find.text('Reject proposal'), findsNothing);
        expect(find.text('1 association · 1 automatic'), findsOneWidget);
        expect(find.text('Result'), findsOneWidget);
        expect(find.textContaining('Output · Number'), findsOneWidget);
      }
      if (large) {
        await tap('scrapQty');
        expect(find.text('Units that passed inspection.' * 30), findsOneWidget);
        await tester.sendKeyEvent(LogicalKeyboardKey.tab);
        await tester.pumpAndSettle();
        expect(FocusManager.instance.primaryFocus, isNotNull);
      }
      if (scenario == 'expired') {
        await tester.pump(const Duration(minutes: 16));
        await tester.pumpAndSettle();
      }
      if (scenario == 'locked') {
        expect(find.text('Reject proposal'), findsOneWidget);
        await tap('scrapQty');
        expect(find.text('No additional explanation available.'), findsOneWidget);
        expect(find.textContaining('Schedules work.'), findsNothing);
        await tap('Show technical details');
        expect(find.textContaining('Schedules work.'), findsOneWidget);
        expect(find.text('98.00%'), findsOneWidget);
      }
      if (scenario == 'reader') {
        expect(find.text('Read-only access'), findsOneWidget);
        expect(find.text('Reject proposal'), findsNothing);
        expect(find.text('Confirm proposal'), findsNothing);
        expect(writes, isEmpty);
      } else if (['stale', 'incomplete', 'expired', 'locked'].contains(scenario)) {
        expect(find.text('Confirm proposal'), findsNothing);
        expect(writes, isEmpty);
      } else if (scenario == 'baseline') {
        await tap('Compare changes');
        expect(find.text('Confirm proposal'), findsNothing);
        expect(writes, isEmpty);
      } else if (scenario == 'evidence') {
        await tap('Review details');
        expect(requests.last['section'], 'evidence');
        expect(requests.last.containsKey('inspection'), isFalse);
        expect(find.textContaining('test policy'), findsOneWidget);
        expect(find.textContaining('receipt0'), findsNothing);
        await tap('Confirm proposal');
        await tap('Confirm proposal');
        expect(writes.single['inspection'], 'receipt0');
      } else if (scenario == 'compare') {
        await tap('Compare changes');
        for (final word in [
          'Production log · Output · Number',
          'Reject report · Output · Number',
          'Match source changed · Same meaning',
          'Business meaning changed',
          'Added',
          'Removed',
        ]) {
          expect(find.text(word), findsOneWidget);
        }
      } else if (scenario == 'reject') {
        final semantics = tester.ensureSemantics();
        expect(find.bySemanticsLabel(RegExp('scrapQty')), findsWidgets);
        semantics.dispose();
        await tap('scrapQty');
        for (final word in [
          'Units discarded after final inspection.',
          'Units that passed inspection.',
          'Accepted quantity',
          'AI-generated suggestion',
          'Discarded quantity',
          'Output · Number',
        ]) {
          expect(find.textContaining(word), findsOneWidget);
        }
        expect(find.textContaining('Selected duplicate'), findsNothing);
        await tap('Show technical details');
        expect(find.textContaining('never display'), findsNothing);
        for (final size in const [
          Size(1920, 1080),
          Size(1440, 900),
          Size(1024, 768),
          Size(820, 1080),
          Size(390, 844),
        ]) {
          tester.view.physicalSize = size;
          await tester.pumpAndSettle();
          expect(tester.takeException(), isNull);
        }
        tester.view.physicalSize = const Size(1440, 900);
        await tester.pumpAndSettle();
        expect(tester.getSize(find.widgetWithText(OutlinedButton, 'Reject proposal')).height,
            greaterThanOrEqualTo(kMinInteractiveDimension));
        await tap('Reject proposal');
        expect(find.text('The provider can read your reason.'), findsOneWidget);
        expect(
          tester
              .widget<FilledButton>(
                find.widgetWithText(FilledButton, 'Reject proposal'),
              )
              .onPressed,
          isNull,
        );
        await tester.enterText(
          find.descendant(
            of: find.byType(AlertDialog),
            matching: find.byType(TextField),
          ),
          '  Discarded units  ',
        );
        await tester.pumpAndSettle();
        await tap('Reject proposal');
        expect(writes.single['reason'], 'Discarded units');
        expect(writes.single.containsKey('inspection'), isFalse);
      } else {
        await tap('Confirm proposal');
        await tap('Confirm proposal');
        expect(
          writes.single['inspection'],
          automatic
              ? null
              : paged
              ? 'receipt$lastOffset'
              : 'receipt0',
        );
        if (scenario == 'concurrent') {
          expect(find.textContaining('no longer available'), findsOneWidget);
        } else if (scenario == 'revoked') {
          expect(find.text('Accepted quantity'), findsNothing);
        } else {
          expect(find.textContaining('Registration published.'), findsOneWidget);
        }
      }
      await workspace.close();
    });
  }

  testWidgets(
    'Approvals keeps exact pins and drops restricted content on denial',
    (tester) async {
      final workspace = await _Workspace.open(tester);
      workspace.searches.single.reply(_page('First'));
      await tester.pumpAndSettle();
      const id = '10000000-0000-4000-8000-000000000001';
      final row = {
        'provider': 'Manufacturing',
        'registration': id,
        'origin': 'OPENAPI',
        'revision': '2.4.0',
        'effect': 'REPLACE',
        'qualificationRevision': '20000000-0000-4000-8000-000000000002',
        'associationDigest': 'a' * 64,
        'received': '2026-12-19T15:00:00Z',
      };
      final requests = <Map<String, dynamic>>[];
      workspace.approval = (request) {
        final fields = jsonDecode(request.body) as Map<String, dynamic>;
        requests.add(fields);
        if (fields['section'] == 'changes') return http.Response('', 403);
        return http.Response(
          jsonEncode(
            fields.containsKey('registration')
                ? {
                    ...row,
                    'head': id,
                    'comparison': id,
                    'reason': 'Clarify scheduling',
                    if (fields['section'] == 'validation')
                      'checks': {
                        'admission': 'PASSED',
                        'schema': 'NOT_APPLICABLE',
                        'shacl': 'NOT_EXECUTED',
                        'coverage': 'WARNING',
                        'matching': 'FAILED',
                      },
                    'canReject': false,
                    'canApprove': false,
                    'items': [],
                  }
                : {
                    'head': id,
                    'more': false,
                    'items': [row],
                  },
          ),
          200,
        );
      };
      await tester.tap(find.text('Approvals'));
      await tester.pumpAndSettle();
      await tester.tap(find.textContaining('Manufacturing'));
      await tester.pumpAndSettle();
      expect(requests.last['associationDigest'], row['associationDigest']);
      expect(
        requests.last['qualificationRevision'],
        row['qualificationRevision'],
      );
      expect(find.textContaining('Clarify scheduling'), findsOneWidget);
      expect(find.text('Read-only access'), findsOneWidget);
      expect(find.text('Reject proposal'), findsNothing);
      expect(find.text('Confirm proposal'), findsNothing);
      expect(requests.last['section'], 'proposal');
      await tester.tap(find.text('Validation results'));
      await tester.pumpAndSettle();
      expect(requests.last['section'], 'validation');
      expect(
        requests.last['qualificationRevision'],
        row['qualificationRevision'],
      );
      expect(requests.last['associationDigest'], row['associationDigest']);
      for (final label in [
        'Passed',
        'Failed',
        'Warning',
        'Not applicable',
        'Not executed',
        'No result recorded',
      ]) {
        expect(find.text(label), findsWidgets);
      }
      await tester.tap(find.text('Compare changes'));
      await tester.pumpAndSettle();
      expect(find.textContaining('Clarify scheduling'), findsNothing);
      expect(
        find.textContaining('Registry access is unavailable'),
        findsOneWidget,
      );
      await workspace.close();
    },
  );

  for (final (status, message) in [
    (413, 'This result exceeds a resource limit.'),
    (429, 'The Registry is busy'),
    (504, 'The Registry did not complete'),
  ]) {
    testWidgets('Registry explains HTTP $status', (tester) async {
      final workspace = await _Workspace.open(tester);
      workspace.searches.single.reply(http.Response('', status));
      await tester.pumpAndSettle();
      expect(find.textContaining(message), findsOneWidget);
      expect(find.text('No current providers are published.'), findsNothing);
      await workspace.close();
    });
  }

  testWidgets('origin change and Refresh restart the filtered first page', (
    tester,
  ) async {
    final workspace = await _Workspace.open(tester);
    workspace.searches.single.reply(_page('First', cursor: 'next-anchor'));
    await tester.pumpAndSettle();
    expect(find.text('Domain'), findsNothing);
    await tester.tap(find.text('Next page'));
    await tester.pump();
    expect(workspace.searches.last.body['cursor'], 'next-anchor');
    workspace.searches.last.reply(_page('Second'));
    await tester.pumpAndSettle();
    expect(find.text('Page 2'), findsOneWidget);

    await tester.tap(find.text('All origins'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('MCP').last);
    await tester.pump();
    final criteria = {'visibility': 'CURRENT', 'pageSize': 16, 'origin': 'MCP'};
    expect(workspace.searches.last.body, criteria);
    workspace.searches.last.reply(_page('Matching'));
    await tester.pumpAndSettle();
    expect(find.text('Page 1'), findsOneWidget);
    expect(find.text('Matching'), findsOneWidget);
    await tester.tap(find.text('Refresh'));
    await tester.pump();
    expect(workspace.searches.last.body, criteria);
    workspace.searches.last.reply(_page('Refreshed'));
    await tester.pumpAndSettle();
    expect(find.text('Refreshed'), findsOneWidget);
    await workspace.close();
  });

  testWidgets('typing invalidates old searches and debounces the final query', (
    tester,
  ) async {
    final workspace = await _Workspace.open(tester);
    final initial = workspace.searches.single;
    await tester.enterText(find.byType(TextField), 'al');
    await tester.pump(const Duration(milliseconds: 300));
    await tester.enterText(find.byType(TextField), ' alpha ');
    initial.reply(_page('Stale during debounce'));
    await tester.pump(const Duration(milliseconds: 349));
    expect(find.text('Stale during debounce'), findsNothing);
    expect(workspace.searches, hasLength(1));
    await tester.pump(const Duration(milliseconds: 1));
    final alpha = workspace.searches.last;
    expect(alpha.body['query'], 'alpha');
    await tester.enterText(find.byType(TextField), 'beta');
    await tester.pump(const Duration(milliseconds: 350));
    expect(workspace.searches, hasLength(3));
    expect(workspace.searches.last.body['query'], 'beta');
    workspace.searches.last.reply(_page('Newest'));
    await tester.pumpAndSettle();
    alpha.reply(_page('Slow alpha'));
    await tester.pump();
    expect(find.text('Newest'), findsOneWidget);
    expect(find.text('Slow alpha'), findsNothing);
    await workspace.close();
  });

  testWidgets('expired cursor reloads the same criteria from page one', (
    tester,
  ) async {
    final workspace = await _Workspace.open(tester);
    workspace.searches.single.reply(_page('Initial'));
    await tester.pumpAndSettle();
    await tester.enterText(find.byType(TextField), 'match');
    await tester.pump(const Duration(milliseconds: 350));
    workspace.searches.last.reply(_page('Match', cursor: 'expired'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Next page'));
    await tester.pump();
    expect(workspace.searches.last.body['cursor'], 'expired');
    workspace.searches.last.reply(http.Response('', 422));
    await tester.pump();
    expect(workspace.searches.last.body, {
      'query': 'match',
      'visibility': 'CURRENT',
      'pageSize': 16,
    });
    workspace.searches.last.reply(_page('Recovered match'));
    await tester.pumpAndSettle();
    expect(find.text('Page 1'), findsOneWidget);
    expect(find.text('Recovered match'), findsOneWidget);
    await workspace.close();
  });

  testWidgets(
    'withdrawn row navigation keeps its exact identity and criteria',
    (tester) async {
      final workspace = await _Workspace.open(tester);
      workspace.searches.single.reply(_page('Same display name'));
      await tester.pumpAndSettle();
      await tester.tap(find.byType(DropdownButtonFormField<String?>).last);
      await tester.pumpAndSettle();
      await tester.tap(find.text('Withdrawn').last);
      await tester.pump();
      await tester.tap(find.text('Same display name'));
      expect(find.text('fixture-provider'), findsNothing);
      workspace.searches.last.reply(
        _page(
          'Same display name',
          publication: 'WITHDRAWN',
          id: 'withdrawn-id',
        ),
      );
      await tester.pumpAndSettle();
      await tester.tap(find.text('Same display name'));
      await tester.pump();
      final summary = workspace.details.single;
      expect(summary.method, 'GET');
      expect(summary.path, '/api/v1/registry/providers/withdrawn-id');
      expect(summary.headers['provider-visibility'], 'WITHDRAWN');
      summary.reply(_detail(id: 'withdrawn-id', publication: 'WITHDRAWN'));
      await tester.pump();
      final history = workspace.details.last;
      expect(history.path, endsWith('/history/search'));
      expect(history.body['visibility'], 'WITHDRAWN');
      history.reply(_section([], id: 'withdrawn-id'));
      await tester.pumpAndSettle();
      expect(find.text('withdrawn-id'), findsNothing);
      await tester.tap(find.byTooltip('Technical references and provenance'));
      await tester.pumpAndSettle();
      expect(find.text('Provider ID'), findsOneWidget);
      expect(find.text('withdrawn-id'), findsOneWidget);
      expect(find.text('fixture-provider'), findsNothing);
      expect(find.text('Withdrawn'), findsOneWidget);
      expect(find.text('Capabilities'), findsNothing);
      expect(find.text('Lease'), findsNothing);
      await tester.tap(find.text('Back to Providers'));
      await tester.pump();
      expect(workspace.searches.last.body['visibility'], 'WITHDRAWN');
      workspace.searches.last.reply(
        _page('Withdrawn', publication: 'WITHDRAWN'),
      );
      await tester.pumpAndSettle();
      await workspace.close();
    },
  );

  testWidgets(
    'loads each section on selection and displays exact authorized references',
    (tester) async {
      final workspace = await _Workspace.open(tester);
      workspace.searches.single.reply(_page('List name'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('List name'));
      await tester.pump();
      workspace.details.single.reply(_detail());
      await tester.pump();
      expect(find.text('Authorized provider'), findsOneWidget);
      for (final origin in ['Native', 'OpenAPI', 'MCP', 'A2A']) {
        expect(find.text(origin), findsOneWidget);
      }

      final fixtures = [
        (
          'Capabilities',
          'capabilities',
          {
            'capabilityIri':
                'https://fixture.example/capability/process-payment',
            'capabilityRevisionIri': 'urn:fixture:capability:r2',
            'offeringIri': 'urn:fixture:offering:payments',
            'offeringRevisionIri': 'urn:fixture:offering:r3',
            'assetRevisionIri': 'urn:fixture:asset:r4',
          },
          'urn:fixture:capability:r2',
        ),
        (
          'Contract',
          'contracts',
          {
            'contractIri': 'urn:fixture:contract',
            'contractRevisionIri': 'urn:fixture:contract:r1',
            'origin': 'A2A',
            'sourceId': 'urn:fixture:source',
            'sourceRevision': 'urn:fixture:source:r6',
            'bindingRevisionIri': 'urn:fixture:binding:r5',
          },
          'urn:fixture:source:r6',
        ),
        (
          'Semantic View',
          'semantic-mapping',
          {
            'targetIri': 'urn:fixture:confirmed-target',
            'edition': 'urn:fixture:edition:r7',
            'category': 'PARAMETER',
            'offeringRevisionIri': 'urn:fixture:offering:r3',
            'evidenceId': 'urn:fixture:confirmed-evidence',
            'targetSelector': ['exact', 'inputs/value'],
            'privateReview': 'private detail',
          },
          'inputs/value',
        ),
        (
          'Instances',
          'instances',
          {
            'instanceId': 'instance-01',
            'leaseStatus': 'EXPIRING',
            'expiresAt': '2026-12-16T08:03:00Z',
            'assetRevisionIri': 'urn:fixture:asset:r4',
            'offeringRevisionIris': ['urn:fixture:offering:r3'],
            'bindingRevisionIris': ['urn:fixture:binding:r5'],
            'endpoint': 'private detail',
          },
          'urn:fixture:binding:r5',
        ),
        (
          'History',
          'history',
          {
            'eventId': '10000000-0000-0000-0000-000000000001',
            'type': 'REVISION',
            'at': '2026-12-16T08:01:00Z',
            'registrationId': '10000000-0000-0000-0000-000000000002',
            'revisions': [
              {
                'iri': 'urn:fixture:offering:payments',
                'revisionIri': 'urn:fixture:offering:r1',
              },
            ],
            'actor': 'private detail',
          },
          'urn:fixture:offering:r1',
        ),
      ];
      for (final (index, fixture) in fixtures.indexed) {
        final (label, route, row, exact) = fixture;
        if (index > 1) {
          await tester.tap(find.text(label));
          await tester.pump();
        }
        expect(workspace.details, isNotEmpty);
        final request = workspace.details.last;
        expect(request.method, 'POST');
        expect(request.headers['authorization'], 'Bearer test-session');
        expect(
          request.path,
          endsWith(
            '/fixture-provider/$route/${route == 'contracts' ? 'functional-search' : 'search'}',
          ),
        );
        expect(request.body, {
          'visibility': 'CURRENT',
          'language': 'en',
          'pageSize': 16,
        });
        request.reply(
          _section([
            row,
          ], observation: route == 'instances' ? 'OBSERVED' : null),
        );
        await tester.pump();
        if (route == 'capabilities') {
          await tester.tap(find.byType(ListTile).last);
          await tester.pump();
        } else if (route == 'semantic-mapping') {
          expect(find.text('Unknown'), findsWidgets);
          await tester.tap(find.text(exact));
          await tester.pumpAndSettle();
        } else if (route == 'contracts') {
          expect(workspace.details.last.path, endsWith('/contracts/describe'));
          workspace.details.last.reply(
            http.Response('{"contract":{},"members":[]}', 200),
          );
          await tester.pumpAndSettle();
        } else {
          await tester.tap(find.byIcon(Icons.expand_more).last);
          await tester.pumpAndSettle();
        }
        final technical = index < 3
            ? find.byTooltip('Technical references and provenance').last
            : find.text('Technical references and provenance').last;
        await tester.ensureVisible(technical);
        await tester.tap(technical);
        if (index == 0) {
          await tester.pump();
        } else {
          await tester.pumpAndSettle();
        }
        expect(
          find.widgetWithText(SelectableText, exact),
          route == 'semantic-mapping' ? findsWidgets : findsOneWidget,
        );
        expect(find.text('private detail'), findsNothing);
        expect(tester.takeException(), isNull);
      }
      await workspace.close();
    },
  );

  testWidgets('descriptive source text remains selectable literal text', (
    tester,
  ) async {
    const untrusted = '<img src="https://example.invalid/x" onerror="run()">';
    final workspace = await _Workspace.open(tester);
    workspace.searches.single.reply(_page('List name'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('List name'));
    await tester.pump();
    workspace.details.single.reply(_detail());
    await tester.pump();
    workspace.details.last.reply(
      _section([
        {
          'capabilityIri': 'urn:fixture:capability',
          'offeringIri': 'urn:fixture:offering',
          'offeringRevisionIri': 'urn:fixture:offering:r1',
          'assetRevisionIri': 'urn:fixture:asset:r1',
          'canonicalLabel': {
            'value': untrusted,
            'role': 'rdfs:label',
            'source': 'urn:fixture:graph',
            'sourceRevision': 'urn:fixture:edition',
          },
        },
      ]),
    );
    await tester.pumpAndSettle();
    await tester.tap(find.text(untrusted));
    await tester.pump();
    workspace.details.last.reply(_section([]));
    await tester.pumpAndSettle();
    expect(find.widgetWithText(SelectableText, untrusted), findsWidgets);

    expect(tester.takeException(), isNull);
    await workspace.close();
  });

  testWidgets(
    'detail cursor recovery and Back retain the Providers page and focus',
    (tester) async {
      final workspace = await _Workspace.open(tester);
      workspace.searches.single.reply(_page('First', cursor: 'list-next'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Next page'));
      await tester.pump();
      workspace.searches.last.reply(_page('Second'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Second'));
      await tester.pump();
      workspace.details.last.reply(_detail());
      await tester.pump();
      workspace.details.last.reply(_section([], cursor: 'detail-next'));
      await tester.pumpAndSettle();
      await tester.tap(find.byTooltip('Next page'));
      await tester.pump();
      expect(workspace.details.last.body['cursor'], 'detail-next');
      workspace.details.last.reply(_section([]));
      await tester.pumpAndSettle();
      expect(find.text('Page 2'), findsOneWidget);
      await tester.tap(find.byTooltip('Previous page'));
      await tester.pump();
      expect(workspace.details.last.body['cursor'], isNull);
      workspace.details.last.reply(_section([], cursor: 'new-detail-next'));
      await tester.pumpAndSettle();
      await tester.tap(find.byTooltip('Next page'));
      await tester.pump();
      expect(workspace.details.last.body['cursor'], 'new-detail-next');
      workspace.details.last.reply(http.Response('', 422));
      await tester.pump();
      expect(workspace.details.last.body['cursor'], isNull);
      workspace.details.last.reply(_section([]));
      await tester.pumpAndSettle();
      expect(find.text('Page 1'), findsOneWidget);
      await tester.tap(find.text('Back to Providers'));
      await tester.pump();
      expect(workspace.searches.last.body['cursor'], 'list-next');
      expect(find.text('Second'), findsNothing);
      workspace.searches.last.reply(_page('Second'));
      await tester.pumpAndSettle();
      expect(find.text('Page 2'), findsOneWidget);
      await tester.sendKeyEvent(LogicalKeyboardKey.enter);
      await tester.pump();
      expect(workspace.details.last.method, 'GET');
      workspace.details.last.reply(http.Response('', 404));
      await tester.pumpAndSettle();
      await workspace.close();
    },
  );

  testWidgets(
    'Instances distinguishes observed empty from unavailable during Refresh',
    (tester) async {
      final workspace = await _Workspace.open(tester);
      workspace.searches.single.reply(_page('List name'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('List name'));
      await tester.pump();
      workspace.details.last.reply(_detail(sections: ['instances']));
      await tester.pump();
      expect(find.text('Capabilities'), findsNothing);
      workspace.details.last.reply(_section([], observation: 'OBSERVED'));
      await tester.pumpAndSettle();
      expect(
        find.text(
          'An active asset lease shows registered presence. Only live registrations with eligible offering pins indicate capability availability. Expired registrations are retained for reference. Endpoint health is not measured.',
        ),
        findsOneWidget,
      );
      expect(find.text('No visible instances observed.'), findsOneWidget);
      expect(find.textContaining('Observed Dec'), findsOneWidget);
      await tester.tap(find.text('Refresh'));
      await tester.pump();
      expect(find.text('No visible instances observed.'), findsNothing);
      workspace.details.last.reply(_detail(sections: ['instances']));
      await tester.pump();
      expect(workspace.details.last.path, endsWith('/instances/search'));
      workspace.details.last.reply(_section([], observation: 'UNAVAILABLE'));
      await tester.pumpAndSettle();
      expect(find.text('Runtime observation unavailable.'), findsOneWidget);
      expect(find.text('No visible instances observed.'), findsNothing);
      await workspace.close();
    },
  );

  testWidgets(
    'late sections stay hidden and a denial clears all Registry data',
    (tester) async {
      final workspace = await _Workspace.open(tester);
      workspace.searches.single.reply(_page('List name'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('List name'));
      await tester.pump();
      workspace.details.last.reply(_detail());
      await tester.pump();
      final delayed = workspace.details.last;
      await tester.tap(find.text('Instances'));
      await tester.pump();
      workspace.details.last.reply(_section([], observation: 'OBSERVED'));
      await tester.pumpAndSettle();
      delayed.reply(
        _section([
          {
            'capabilityIri': 'stale capability',
            'offeringIri': 'stale offering',
            'offeringRevisionIri': 'stale offering revision',
            'assetRevisionIri': 'stale asset revision',
          },
        ]),
      );
      await tester.pumpAndSettle();
      expect(find.text('stale capability'), findsNothing);
      await tester.tap(find.text('History'));
      await tester.pump();
      final denied = workspace.details.last;
      await tester.tap(find.text('Back to Providers'));
      await tester.pump();
      denied.reply(http.Response('', 403));
      workspace.searches.last.reply(_page('Old protected list'));
      await tester.pumpAndSettle();
      expect(find.text('Old protected list'), findsNothing);
      expect(find.text('Authorized provider'), findsNothing);
      expect(
        find.textContaining('Registry access is unavailable'),
        findsOneWidget,
      );
      await workspace.close();
    },
  );

  testWidgets(
    'logout aborts outstanding detail and rejects its late response',
    (tester) async {
      final workspace = await _Workspace.open(tester);
      workspace.searches.single.reply(_page('List name'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('List name'));
      await tester.pump();
      final pending = workspace.details.last;
      await workspace.service.logout();
      await tester.pumpAndSettle();
      expect(pending.aborted, isTrue);
      pending.reply(_detail());
      await tester.pumpAndSettle();
      expect(find.text('Authorized provider'), findsNothing);
      expect(workspace.details, hasLength(1));
      await workspace.close();
    },
  );

  for (final status in [409, 422]) {
    testWidgets('lease response $status suspends polling until Refresh', (
      tester,
    ) async {
      final workspace = await _Workspace.open(tester);
      workspace.searches.single.reply(_page('Fixture row', token: 'old'));
      await tester.pumpAndSettle();
      await workspace.tick();
      expect(workspace.leases.single.body, {'leaseRefreshToken': 'old'});
      workspace.leases.single.reply(http.Response('', status));
      await tester.pumpAndSettle();
      expect(find.text('Fixture row'), findsNothing);
      expect(
        find.textContaining('Lease status could not be refreshed'),
        findsOneWidget,
      );
      await workspace.tick();
      expect(workspace.leases, hasLength(1));
      await tester.tap(find.text('Refresh'));
      await tester.pump();
      workspace.searches.last.reply(_page('Fixture row', token: 'new'));
      await tester.pumpAndSettle();
      await workspace.tick();
      expect(workspace.leases.last.body, {'leaseRefreshToken': 'new'});
      workspace.leases.last.reply(_active);
      await tester.pumpAndSettle();
      expect(find.text('Active'), findsOneWidget);
      await workspace.close();
    });
  }

  testWidgets('late lease responses cannot change a replacement page or tab', (
    tester,
  ) async {
    final workspace = await _Workspace.open(tester);
    workspace.searches.single.reply(_page('First', token: 'first'));
    await tester.pumpAndSettle();
    await workspace.tick();
    final firstPoll = workspace.leases.single;
    await tester.tap(find.text('Refresh'));
    await tester.pump();
    workspace.searches.last.reply(_page('Replacement', token: 'second'));
    await tester.pumpAndSettle();
    firstPoll.reply(_active);
    await tester.pumpAndSettle();
    expect(find.text('Replacement'), findsOneWidget);
    expect(find.text('Unknown'), findsOneWidget);
    expect(find.text('Active'), findsNothing);

    await workspace.tick();
    await tester.tap(find.text('Approvals'));
    await tester.pumpAndSettle();
    workspace.leases.last.reply(_active);
    await tester.pumpAndSettle();
    await workspace.tick();
    expect(workspace.leases, hasLength(2));
    expect(find.text('Replacement'), findsNothing);
    await tester.tap(find.text('Providers'));
    await tester.pump();
    workspace.searches.last.reply(_page('Returned'));
    await tester.pumpAndSettle();
    expect(find.text('Returned'), findsOneWidget);
    expect(find.text('Active'), findsNothing);
    await workspace.close();
  });

  testWidgets('lease denial removes protected rows before session recheck', (
    tester,
  ) async {
    final check = Completer<http.Response>();
    final workspace = await _Workspace.open(tester, administratorCheck: check);
    workspace.searches.single.reply(_page('Protected', token: 'anchor'));
    await tester.pumpAndSettle();
    await workspace.tick();
    await tester.tap(find.text('Refresh'));
    await tester.pump();
    final concurrentSearch = workspace.searches.last;
    workspace.leases.single.reply(http.Response('', 403));
    await tester.pumpAndSettle();
    expect(check.isCompleted, isFalse);
    expect(find.text('Protected'), findsNothing);
    expect(
      find.textContaining('Registry access is unavailable'),
      findsOneWidget,
    );
    concurrentSearch.reply(_page('Late protected result'));
    await tester.pumpAndSettle();
    expect(find.text('Late protected result'), findsNothing);
    check.complete(http.Response('', 403));
    await tester.pumpAndSettle();
    expect(find.text('Providers'), findsNothing);
    expect(workspace.service.authenticated, isFalse);
    await workspace.tick();
    expect(workspace.leases, hasLength(1));
    await workspace.close();
  });

  testWidgets(
    'logout aborts outstanding Registry requests and drops old data',
    (tester) async {
      final workspace = await _Workspace.open(tester);
      workspace.searches.single.reply(_page('Old protected row', token: 'old'));
      await tester.pumpAndSettle();
      await workspace.tick();
      final lease = workspace.leases.single;
      await tester.tap(find.text('Refresh'));
      await tester.pump();
      final search = workspace.searches.last;
      await workspace.service.logout();
      await tester.pumpAndSettle();
      expect(lease.aborted, isTrue);
      expect(search.aborted, isTrue);
      expect(find.text('Old protected row'), findsNothing);
      await workspace.service.signInAsAdministrator('test-secret');
      await tester.pump();
      workspace.searches.last.reply(_page('New session'));
      await tester.pumpAndSettle();
      search.reply(_page('Late protected row'));
      lease.reply(_active);
      await workspace.tick();
      expect(find.text('Late protected row'), findsNothing);
      expect(find.text('Old protected row'), findsNothing);
      expect(find.text('New session'), findsOneWidget);
      expect(workspace.leases, hasLength(1));
      await workspace.close();
    },
  );

  testWidgets('administrator opens Registry first with provider projection', (
    tester,
  ) async {
    var sdk = File(Platform.resolvedExecutable).parent;
    while (!Directory(
      '${sdk.path}/bin/cache/artifacts/material_fonts',
    ).existsSync()) {
      if (sdk.path == sdk.parent.path) {
        throw StateError('Flutter fonts unavailable');
      }
      sdk = sdk.parent;
    }
    await tester.runAsync(() async {
      for (final (family, file) in [
        ('Roboto', 'roboto-regular.ttf'),
        ('MaterialIcons', 'materialicons-regular.otf'),
      ]) {
        final loader = FontLoader(family);
        loader.addFont(
          File(
            '${sdk.path}/bin/cache/artifacts/material_fonts/$file',
          ).readAsBytes().then((bytes) => bytes.buffer.asByteData()),
        );
        await loader.load();
      }
    });
    tester.view.physicalSize = const Size(1600, 900);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    var installed = ['BANKING', 'INSURANCE'];
    final requests = <http.Request>[];
    final service = AuthenticationService(
      client: MockClient((request) async {
        requests.add(request);
        switch (request.url.path) {
          case '/api/v1/auth/configuration':
            return http.Response(
              '{"bootstrap":true}',
              200,
              headers: {'content-type': 'application/json'},
            );
          case '/api/v1/admin/login':
            return http.Response('{"session":"test-session"}', 200);
          case '/api/v1/admin/status':
            return http.Response(
              '{"bootstrap":false,"permissions":["ALL"],"roles":["ALL"],"navigationPermissions":["registry","administration"]}',
              200,
            );
          case '/api/v1/registry/providers/search':
            return http.Response(
              '''{"composition":{"installedSectors":${jsonEncode(installed)}},
            "items":[{"providerId":"provider_1","displayName":"Provider One","publicationState":"CURRENT",
            "origins":["NATIVE","MCP"],"domains":["BANKING","INSURANCE"],"leaseStatus":"UNKNOWN",
            "lastUpdated":null}],"nextCursor":null,"leaseRefreshToken":"anchor"}''',
              200,
            );
          case '/api/v1/registry/providers/lease-status':
            expect(request.body, '{"leaseRefreshToken":"anchor"}');
            return http.Response(
              '''{"observedAt":"2026-12-16T08:00:00Z",
              "items":[{"providerId":"provider_1","leaseStatus":"ACTIVE"}]}''',
              200,
            );
          default:
            return http.Response('', 404);
        }
      }),
    );
    await service.connect(Uri.parse('https://server.example'));
    await service.signInAsAdministrator('secret');
    await tester.pumpWidget(StudioApp(authenticationService: service));
    await tester.pump(const Duration(milliseconds: 100));
    await tester.runAsync(
      () => precacheImage(
        const AssetImage('assets/branding/karabakom-k.png'),
        tester.element(find.byType(Scaffold).first),
      ),
    );
    await tester.pump();
    expect(
      requests.any((r) => r.url.path == '/api/v1/registry/providers/search'),
      isTrue,
    );
    expect(find.text('Provider One'), findsOneWidget);
    expect(find.text('Providers'), findsOneWidget);
    expect(find.text('Approvals'), findsOneWidget);
    expect(find.text('Triage'), findsOneWidget);
    expect(find.text('Validation'), findsNothing);
    expect(find.textContaining('MCP'), findsWidgets);
    expect(find.text('Banking · Insurance'), findsOneWidget);
    expect(tester.getSize(find.byType(AppBar)).height, 44);
    expect(tester.getSize(find.byType(ListView).first).width, 216);
    expect(tester.getTopLeft(find.text('Native · MCP')).dx,
        greaterThan(tester.getTopRight(find.text('Provider One')).dx));
    expect(tester.getSize(find.byType(TextField).first).height, inInclusiveRange(36, 40));
    expect(find.text('Unknown'), findsOneWidget);
    await expectLater(
      find.byType(MaterialApp),
      matchesGoldenFile('../../docs/analysis/evidence/d34k/sidebar/registry-wide.png'),
    );
    tester.view.physicalSize = const Size(650, 900);
    await tester.pump(const Duration(milliseconds: 300));
    expect(tester.takeException(), isNull);
    expect(find.text('Provider One'), findsOneWidget);
    await expectLater(
      find.byType(MaterialApp),
      matchesGoldenFile(
        '../../docs/analysis/evidence/r1-5/enterprise-compact/registry-narrow.png',
      ),
    );
    tester.platformDispatcher.textScaleFactorTestValue = 2;
    addTearDown(tester.platformDispatcher.clearTextScaleFactorTestValue);
    tester.view.physicalSize = const Size(390, 844);
    await tester.pumpAndSettle();
    expect(tester.takeException(), isNull);
    expect(find.text('Provider One'), findsOneWidget);
    expect(find.byTooltip('User menu'), findsOneWidget);
    tester.platformDispatcher.clearTextScaleFactorTestValue();
    await tester.pumpAndSettle();
    await tester.pump(const Duration(seconds: 30));
    await tester.pump();
    expect(find.text('Active'), findsOneWidget);
    await tester.tap(find.text('Refresh'));
    await tester.pump();
    expect(
      requests
          .where((r) => r.url.path == '/api/v1/registry/providers/search')
          .length,
      2,
    );
    tester.view.physicalSize = const Size(1366, 768);
    await tester.pumpAndSettle();
    for (final sector in ['MANUFACTURING', 'A very long sector name ' * 8, '']) {
      installed = sector.isEmpty ? [] : [sector];
      await tester.tap(find.text('Refresh'));
      await tester.pumpAndSettle();
      expect(tester.takeException(), isNull);
      if (sector.isEmpty) {
        expect(find.byIcon(Icons.domain_outlined), findsNothing);
      } else {
        expect(find.byTooltip(sector == 'MANUFACTURING' ? 'Manufacturing' : sector),
            findsOneWidget);
      }
    }
    await tester.pumpWidget(const SizedBox.shrink());
    service.dispose();
  }, variant: TargetPlatformVariant.only(TargetPlatform.windows));

  testWidgets(
    'one release is static and provider History needs no capability',
    (tester) async {
      final workspace = await _openLightCapability(
        tester,
        releases: 1,
        select: false,
      );
      expect(find.text('Published · API version 1.1.0'), findsOneWidget);
      expect(find.text('All published versions'), findsNothing);
      expect(
        workspace.details.last.path,
        endsWith('/capabilities-light/search'),
      );
      await tester.tap(find.text('Validation results'));
      await tester.pump();
      final validation = workspace.details.last;
      expect(validation.path, endsWith('/publications-light/describe'));
      expect(
        validation.body['publicationId'],
        '00000001-1111-1111-1111-111111111111',
      );
      validation.reply(
        http.Response(
          jsonEncode({
            'providerId': 'provider_1',
            'publicationId': validation.body['publicationId'],
            'checks': {'shacl': 'PASSED'},
          }),
          200,
          headers: {'etag': _lightRevision},
        ),
      );
      await tester.pumpAndSettle();
      expect(find.text('Passed'), findsOneWidget);
      expect(find.text('No result recorded'), findsNWidgets(9));
      await tester.tap(find.text('Validation results'));
      await tester.pumpAndSettle();
      expect(find.text('Passed'), findsNothing);
      await tester.tap(find.text('History'));
      await tester.pump();
      expect(
        workspace.details.last.path,
        endsWith('/history-events-light/search'),
      );
      expect(workspace.details.last.body.containsKey('capabilityIri'), isFalse);
      workspace.details.last.reply(
        _section([], id: 'provider_1', headers: {'etag': _lightRevision}),
      );
      await tester.pumpAndSettle();
      await workspace.close();
    },
  );

  testWidgets('a different publication cannot supply checks', (tester) async {
    final workspace = await _openLightCapability(
      tester,
      releases: 1,
      select: false,
    );
    await tester.tap(find.text('Validation results'));
    await tester.pump();
    workspace.details.last.reply(
      http.Response(
        jsonEncode({
          'providerId': 'provider_1',
          'publicationId': '00000002-1111-1111-1111-111111111111',
          'checks': {'shacl': 'PASSED'},
        }),
        200,
        headers: {'etag': _lightRevision},
      ),
    );
    await tester.pumpAndSettle();
    expect(find.text('Passed'), findsNothing);
    expect(find.text('Publication candidate SHACL validation'), findsNothing);
    await workspace.close();
  });

  testWidgets(
    'switching release rejects a late capability response and resets scope',
    (tester) async {
      final workspace = await _openLightCapability(
        tester,
        releases: 2,
        select: false,
      );
      await tester.tap(find.text('Selected capability'));
      await tester.pump();
      final pending = workspace.details.last;
      expect(find.text('Validation results'), findsNothing);
      await tester.tap(find.text('All published versions').first);
      await tester.pumpAndSettle();
      await tester.tap(find.text('API version 1.2.0').last);
      await tester.pump();
      final request = workspace.details.last;
      expect(
        request.body['publicationId'],
        '00000002-1111-1111-1111-111111111111',
      );
      expect(request.body.containsKey('cursor'), isFalse);
      pending.reply(_lightCapabilityDetail());
      request.reply(
        _section([], id: 'provider_1', headers: {'etag': _lightRevision}),
      );
      await tester.pumpAndSettle();
      expect(find.text('Contract'), findsNothing);
      expect(find.text('Semantic View'), findsNothing);
      await workspace.close();
    },
  );

  testWidgets('light Registry loads selected detail and preserves revision', (
    tester,
  ) async {
    final workspace = await _Workspace.open(tester, light: true);
    const revision = '"11111111-1111-1111-1111-111111111111"';
    expect(
      workspace.searches.single.path,
      '/api/v1/registry/providers/search-light',
    );
    workspace.searches.single.reply(
      http.Response(
        jsonEncode({
          'composition': {
            'installedSectors': ['BANKING'],
          },
          'items': [
            {'providerId': 'provider_1'},
          ],
          'nextCursor': null,
        }),
        200,
        headers: {'etag': revision},
      ),
    );
    await tester.pumpAndSettle();
    await tester.tap(find.text('Reference: provider_1'));
    await tester.pump();
    final summary = workspace.details.single;
    expect(summary.path, '/api/v1/registry/providers/provider_1/summary-light');
    expect(summary.headers['if-match'], revision);
    summary.reply(
      http.Response(
        '{"providerId":"provider_1"}',
        200,
        headers: {'etag': revision},
      ),
    );
    await tester.pump();
    final capabilities = workspace.details.last;
    expect(capabilities.path, endsWith('/capabilities-light/search'));
    expect(capabilities.headers['if-match'], revision);
    capabilities.reply(
      _section(
        [
          {
            'capabilityIri': 'urn:test:capability',
            'offeringIri': 'urn:test:offering',
            'offeringRevisionIri': 'urn:test:offering:r1',
            'name': 'Selected capability',
            'description': 'Provider claim text',
          },
        ],
        id: 'provider_1',
        headers: {'etag': revision},
      ),
    );
    await tester.pumpAndSettle();
    expect(workspace.details, hasLength(2));
    expect(find.text('Selected capability'), findsOneWidget);
    expect(find.text('Contracts'), findsNothing);
    expect(find.text('Semantic Mapping'), findsNothing);
    expect(find.text('urn:test:offering'), findsNothing);
    await tester.tap(find.text('Selected capability'));
    await tester.pump();
    final selected = workspace.details.last;
    expect(selected.path, endsWith('/capabilities-light/describe'));
    expect(selected.body['offeringRevisionIri'], 'urn:test:offering:r1');
    expect(selected.headers['if-match'], revision);
    selected.reply(
      http.Response(
        jsonEncode({
          'capabilityIri': 'urn:test:capability',
          'offeringIri': 'urn:test:offering',
          'offeringRevisionIri': 'urn:test:offering:r1',
          'assetRevisionIri': 'urn:test:asset:r1',
          'canonicalLabel': {'value': 'Canonical capability'},
        }),
        200,
        headers: {'etag': revision},
      ),
    );
    await tester.pump();
    final contracts = workspace.details.last;
    expect(contracts.path, endsWith('/contracts-light/search'));
    expect(contracts.body['offeringRevisionIri'], 'urn:test:offering:r1');
    expect(contracts.headers['if-match'], revision);
    contracts.reply(
      _section([], id: 'provider_1', headers: {'etag': revision}),
    );
    await tester.pumpAndSettle();
    expect(workspace.details, hasLength(4));
    await tester.tap(find.text('Semantic View'));
    await tester.pump();
    final mapping = workspace.details.last;
    expect(mapping.path, endsWith('/semantic-mapping-light/search'));
    Map<String, Object?> mapped(String target, String key) => {
      'targetIri': target,
      'matchSource': target == 'first-field' ? 'AUTOMATIC' : 'ASSISTED',
      'humanConfirmed': true,
      'edition': 'urn:test:edition',
      'category': 'PARAMETER',
      'offeringRevisionIri': 'urn:test:offering:r1',
      'evidenceId': 'urn:test:shared-evidence',
      'targetSelector': [
        'operations',
        'create',
        'requestBody',
        'content',
        'application/json',
        'schema',
        'properties',
        target,
      ],
      'conceptLabel': {'value': 'Shared label'},
      'selectionKey': key,
    };
    mapping.reply(
      _section(
        [
          mapped('first-field', 'position-first'),
          mapped('second-field', 'position-second'),
        ],
        id: 'provider_1',
        headers: {'etag': revision},
      ),
    );
    await tester.pumpAndSettle();
    expect(find.text('Input'), findsNWidgets(2));
    expect(find.text('Automatic match'), findsOneWidget);
    expect(find.text('AI-assisted match'), findsOneWidget);
    expect(find.text('Shared label · 1'), findsOneWidget);
    expect(find.text('Shared label · 2'), findsOneWidget);
    await tester.tap(find.text('second-field'));
    await tester.pump();
    final second = workspace.details.last;
    expect(second.path, endsWith('/semantic-mapping-light/describe'));
    expect(second.body['selectionKey'], 'position-second');
    second.reply(
      http.Response(
        jsonEncode({
          ...mapped('second-field', 'position-second'),
          'definition': {'value': 'Authorized definition'},
        }),
        200,
        headers: {'etag': revision},
      ),
    );
    await tester.pumpAndSettle();
    expect(find.text('Authorized definition'), findsOneWidget);
    expect(
      find.textContaining('confirmed the complete registration'),
      findsOneWidget,
    );
    await tester.tap(find.text('first-field'));
    await tester.pump();
    expect(find.text('Authorized definition'), findsNothing);
    expect(workspace.details.last.body['selectionKey'], 'position-first');
    workspace.details.last.reply(
      http.Response(
        jsonEncode(mapped('first-field', 'position-first')),
        200,
        headers: {'etag': revision},
      ),
    );
    await tester.pumpAndSettle();
    await workspace.close();
  });

  testWidgets(
    'light Instances renders active, expiring and expired rows across pages',
    (tester) async {
      final workspace = await _openLightCapability(tester);
      await tester.tap(find.text('Instances'));
      await tester.pump();
      expect(workspace.details.last.path, endsWith('/instances-light/search'));
      expect(
        workspace.details.last.body.containsKey('offeringRevisionIri'),
        isFalse,
      );
      workspace.details.last.reply(
        _section([], id: 'provider_1', headers: {'etag': _lightRevision}),
      );
      await tester.pumpAndSettle();
      await tester.tap(find.text('Only this offering'));
      await tester.pump();
      expect(
        workspace.details.last.body['offeringRevisionIri'],
        'urn:test:offering:r1',
      );
      expect(workspace.details.last.headers['if-match'], _lightRevision);
      workspace.details.last.reply(
        _section(
          [
            _lightInstance('one', 'ACTIVE'),
            _lightInstance('two', 'ACTIVE'),
            _lightInstance('expiring', 'EXPIRING'),
          ],
          id: 'provider_1',
          cursor: 'next-instances',
          headers: {'etag': _lightRevision},
        ),
      );
      await tester.pumpAndSettle();
      expect(tester.takeException(), isNull);
      expect(find.text('Instance · ref one'), findsOneWidget);
      expect(find.text('Instance · ref two'), findsOneWidget);
      expect(find.text('Instance · ref expiring'), findsOneWidget);
      expect(find.text('Active'), findsNWidgets(2));
      expect(find.text('Expiring'), findsWidgets);
      await tester.ensureVisible(find.text('Next page'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Next page'));
      await tester.pump();
      expect(workspace.details.last.body['cursor'], 'next-instances');
      workspace.details.last.reply(
        _section(
          [_lightInstance('three', 'EXPIRED')],
          id: 'provider_1',
          headers: {'etag': _lightRevision},
        ),
      );
      await tester.pumpAndSettle();
      expect(tester.takeException(), isNull);
      expect(find.text('Instance · ref three'), findsOneWidget);
      expect(find.text('Expired'), findsOneWidget);
      expect(find.text('Page 2'), findsOneWidget);

      await tester.tap(find.text('Capabilities'));
      await tester.pump();
      workspace.details.last.reply(
        _section([], id: 'provider_1', headers: {'etag': _lightRevision}),
      );
      await tester.pumpAndSettle();
      await tester.tap(find.text('Instances'));
      await tester.pump();
      expect(workspace.details.last.body['cursor'], isNull);
      workspace.details.last.reply(
        _section(
          [_lightInstance('returned', 'ACTIVE')],
          id: 'provider_1',
          headers: {'etag': _lightRevision},
        ),
      );
      await tester.pumpAndSettle();
      expect(find.text('Instance · ref returned'), findsOneWidget);
      expect(tester.takeException(), isNull);
      await workspace.close();
    },
  );

  testWidgets(
    'lease race retries once but a changed head drops the selected scope',
    (tester) async {
      final workspace = await _openLightCapability(tester);
      await tester.tap(find.text('Instances'));
      await tester.pump();
      workspace.details.last.reply(
        http.Response('{"code":"PROVIDER_RUNTIME_CHANGED"}', 409),
      );
      await tester.pump();
      expect(workspace.details.last.path, endsWith('/instances-light/search'));
      workspace.details.last.reply(
        http.Response('{"code":"PROVIDER_REVISION_CHANGED"}', 409),
      );
      await tester.pump();
      expect(workspace.details.last.path, endsWith('/summary-light'));
      expect(find.text('Only this offering'), findsNothing);
      workspace.details.last.reply(http.Response('', 503));
      await tester.pumpAndSettle();
      await workspace.close();
    },
  );

  testWidgets('light Instances empty state and Refresh discard prior rows', (
    tester,
  ) async {
    final workspace = await _openLightCapability(tester);
    await tester.tap(find.text('Instances'));
    await tester.pump();
    workspace.details.last.reply(
      _section([], id: 'provider_1', headers: {'etag': _lightRevision}),
    );
    await tester.pumpAndSettle();
    expect(find.text('No visible instances observed.'), findsOneWidget);
    expect(tester.takeException(), isNull);

    await tester.tap(find.text('Refresh'));
    await tester.pump();
    expect(find.text('No visible instances observed.'), findsNothing);
    workspace.details.last.reply(
      http.Response(
        '{"providerId":"provider_1"}',
        200,
        headers: {'etag': _lightRevision},
      ),
    );
    await tester.pumpAndSettle();
    expect(workspace.details.last.path, endsWith('/instances-light/search'));
    expect(
      workspace.details.last.body.containsKey('offeringRevisionIri'),
      isFalse,
    );
    workspace.details.last.reply(
      _section([], id: 'provider_1', headers: {'etag': _lightRevision}),
    );
    await tester.pumpAndSettle();
    await tester.tap(find.text('Capabilities'));
    await tester.pump();
    workspace.details.last.reply(_lightCapabilities());
    await tester.pumpAndSettle();
    await tester.tap(find.text('Selected capability'));
    await tester.pump();
    workspace.details.last.reply(_lightCapabilityDetail());
    await tester.pump();
    workspace.details.last.reply(
      _section([], id: 'provider_1', headers: {'etag': _lightRevision}),
    );
    await tester.pumpAndSettle();
    await tester.tap(find.text('Instances'));
    await tester.pump();
    workspace.details.last.reply(
      _section(
        [_lightInstance('after-refresh', 'ACTIVE')],
        id: 'provider_1',
        headers: {'etag': _lightRevision},
      ),
    );
    await tester.pumpAndSettle();
    expect(find.text('Instance · ref after-refresh'), findsOneWidget);
    expect(tester.takeException(), isNull);
    await workspace.close();
  });
  testWidgets(
    'scoped search, cursor and Semantic View survive section and offering changes',
    (tester) async {
      final workspace = await _openLightCapability(tester, select: false);
      final requests = workspace.details;
      final headers = {'etag': _lightRevision};
      void reply(List<Map<String, Object?>> rows, {String? cursor}) {
        requests.last.reply(
          _section(rows, id: 'provider_1', headers: headers, cursor: cursor),
        );
      }

      Future<void> tap(String label) async {
        final target = find.text(label).first;
        await tester.ensureVisible(target);
        await tester.tap(target);
        await tester.pump();
      }

      final search = find.widgetWithText(TextField, 'Search capabilities');
      await tester.enterText(search, 'supply');
      await tester.testTextInput.receiveAction(TextInputAction.search);
      await tester.pump();
      expect(requests.last.body['query'], 'supply');
      reply([], cursor: 'opaque');
      await tester.pumpAndSettle();
      await tester.tap(find.byTooltip('Next page'));
      await tester.pump();
      expect(requests.last.body['query'], 'supply');
      expect(requests.last.body['cursor'], 'opaque');
      reply([
        for (final id in ['A', 'B'])
          {
            'capabilityIri': 'urn:x',
            'offeringIri': 'urn:offer',
            'offeringRevisionIri': 'urn:$id',
            'name': 'Supply $id',
          },
      ]);
      await tester.pumpAndSettle();
      Future<void> choose(String id) async {
        await tap('Supply $id');
        expect(requests.last.body['offeringRevisionIri'], 'urn:$id');
        requests.last.reply(
          http.Response(
            jsonEncode({
              'capabilityIri': 'urn:x',
              'offeringIri': 'urn:offer',
              'offeringRevisionIri': 'urn:$id',
              'assetRevisionIri': 'urn:asset',
              'offeringName': {'value': 'Supply $id'},
            }),
            200,
            headers: headers,
          ),
        );
        await tester.pump();
      }

      await choose('A');
      expect(requests.last.path, endsWith('/contracts-light/search'));
      final pending = requests.last;
      await tap('Semantic View');
      expect(requests.last.path, endsWith('/semantic-mapping-light/search'));
      reply([]);
      pending.reply(_section([], id: 'provider_1', headers: headers));
      await tester.pumpAndSettle();
      await choose('B');
      expect(requests.last.path, endsWith('/semantic-mapping-light/search'));
      expect(requests.last.body['offeringRevisionIri'], 'urn:B');
      reply([]);
      await tester.pumpAndSettle();
      await tap('History');
      reply([]);
      await tester.pumpAndSettle();
      await tap('Capabilities');
      expect(requests.last.path, endsWith('/semantic-mapping-light/search'));
      expect(requests.last.body['offeringRevisionIri'], 'urn:B');
      reply([]);
      await tester.pumpAndSettle();
      expect(find.text('supply'), findsOneWidget);
      expect(find.text('Page 2'), findsOneWidget);
      tester.view.physicalSize = const Size(540, 950);
      await tester.pumpAndSettle();
      await tap('Back to capabilities');
      await tester.pumpAndSettle();
      expect(find.text('Supply A'), findsOneWidget);
      await tap('History');
      reply([]);
      await tester.pumpAndSettle();
      final before = requests.length;
      await tap('Capabilities');
      await tester.pumpAndSettle();
      expect(requests, hasLength(before));
      expect(find.text('Supply B'), findsOneWidget);
      expect(tester.takeException(), isNull);
      await workspace.close();
    },
  );

  testWidgets(
    'multiple contracts defer describe and stale responses cannot replace a choice',
    (tester) async {
      final workspace = await _openLightCapability(tester, select: false);
      final requests = workspace.details;
      await tester.tap(find.text('Selected capability'));
      await tester.pump();
      requests.last.reply(_lightCapabilityDetail());
      await tester.pump();
      final count = requests.length;
      final headers = {'etag': _lightRevision};
      final rows = [
        for (final pin in ['A', 'B'])
          {
            'contractIri': 'urn:contract',
            'contractRevisionIri': 'urn:$pin',
            'bindingRevisionIri': 'urn:binding:$pin',
            'selectionKey': pin,
            'name': 'Order',
            'origin': 'NATIVE',
            'version': '1',
          },
      ];
      requests.last.reply(_section(rows, id: 'provider_1', headers: headers));
      await tester.pumpAndSettle();
      expect(requests.length, count);
      for (final i in [0, 1]) {
        await tester.tap(find.byType(ChoiceChip).at(i));
        await tester.pump();
        expect(requests.last.body['selectionKey'], rows[i]['selectionKey']);
      }
      for (final i in [1, 0]) {
        requests[count + i].reply(
          http.Response(
            jsonEncode({
              'contract': {
                ...rows[i],
                'version': {'value': '1'},
                'title': {'value': 'Choice $i'},
              },
              'members': [],
            }),
            200,
            headers: headers,
          ),
        );
        await tester.pump();
      }
      await tester.pumpAndSettle();
      expect(find.textContaining('Choice 1'), findsOneWidget);
      expect(find.textContaining('Choice 0'), findsNothing);
      await workspace.close();
    },
  );
}

const _lightRevision = '"11111111-1111-1111-1111-111111111111"';

Map<String, Object?> _lightInstance(String id, String lease) => {
  'instanceId': id,
  'leaseStatus': lease,
  'lastHeartbeatAt': '2026-12-18T10:00:00Z',
  'expiresAt': '2026-12-18T10:01:30Z',
};

http.Response _lightCapabilities() => _section(
  [
    {
      'capabilityIri': 'urn:test:capability',
      'offeringIri': 'urn:test:offering',
      'offeringRevisionIri': 'urn:test:offering:r1',
      'name': 'Selected capability',
    },
  ],
  id: 'provider_1',
  headers: {'etag': _lightRevision},
);

http.Response _lightCapabilityDetail() => http.Response(
  jsonEncode({
    'capabilityIri': 'urn:test:capability',
    'offeringIri': 'urn:test:offering',
    'offeringRevisionIri': 'urn:test:offering:r1',
    'assetRevisionIri': 'urn:test:asset:r1',
  }),
  200,
  headers: {'etag': _lightRevision},
);

Future<_Workspace> _openLightCapability(
  WidgetTester tester, {
  int releases = 0,
  bool select = true,
}) async {
  final workspace = await _Workspace.open(tester, light: true);
  workspace.searches.single.reply(
    http.Response(
      jsonEncode({
        'composition': {
          'installedSectors': ['BANKING'],
        },
        'items': [
          {'providerId': 'provider_1'},
        ],
        'nextCursor': null,
      }),
      200,
      headers: {'etag': _lightRevision},
    ),
  );
  await tester.pumpAndSettle();
  await tester.tap(find.text('Reference: provider_1'));
  await tester.pump();
  workspace.details.last.reply(
    http.Response(
      jsonEncode({
        'providerId': 'provider_1',
        'publicationSelector': releases > 0,
      }),
      200,
      headers: {'etag': _lightRevision},
    ),
  );
  await tester.pump();
  if (releases > 0) {
    expect(workspace.details.last.path, endsWith('/publications-light/search'));
    workspace.details.last.reply(
      _section(
        [
          for (int i = 1; i <= releases; i++)
            {
              'publicationId': '0000000$i-1111-1111-1111-111111111111',
              'origin': 'OPENAPI',
              'declaredVersion': '1.$i.0',
              'registrationRevision': '1.$i.0',
              'at': '2026-01-01T00:00:00Z',
            },
        ],
        id: 'provider_1',
        headers: {'etag': _lightRevision},
      ),
    );
    await tester.pump();
  }
  workspace.details.last.reply(_lightCapabilities());
  await tester.pumpAndSettle();
  if (!select) return workspace;
  await tester.tap(find.text('Selected capability'));
  await tester.pump();
  workspace.details.last.reply(_lightCapabilityDetail());
  await tester.pump();
  workspace.details.last.reply(
    _section([], id: 'provider_1', headers: {'etag': _lightRevision}),
  );
  await tester.pumpAndSettle();
  return workspace;
}

http.Response _page(
  String name, {
  String? cursor,
  String? token,
  String publication = 'CURRENT',
  String id = 'fixture-provider',
}) => http.Response(
  jsonEncode({
    'composition': {
      'installedSectors': ['BANKING'],
    },
    'items': [
      {
        'providerId': id,
        'displayName': name,
        'publicationState': publication,
        'origins': ['NATIVE'],
        'domains': ['BANKING'],
        'leaseStatus': 'UNKNOWN',
        'lastUpdated': null,
      },
    ],
    'nextCursor': cursor,
    'leaseRefreshToken': token,
  }),
  200,
);

http.Response get _active => http.Response(
  '{"observedAt":"2026-12-16T08:00:00Z","items":[{"providerId":"fixture-provider","leaseStatus":"ACTIVE"}]}',
  200,
);

http.Response _detail({
  String id = 'fixture-provider',
  String publication = 'CURRENT',
  List<String> sections = const [
    'capabilities',
    'contracts',
    'semantic-mapping',
    'instances',
    'history',
  ],
}) => http.Response(
  jsonEncode({
    'provider': {
      'providerId': id,
      'displayName': 'Authorized provider',
      'publicationState': publication,
      'origins': ['NATIVE', 'OPENAPI', 'MCP', 'A2A'],
      'domains': ['BANKING'],
      'leaseStatus': 'UNKNOWN',
      'lastUpdated': '2026-12-16T08:00:00Z',
    },
    'availableSections': sections,
  }),
  200,
);

http.Response _section(
  List<Map<String, Object?>> rows, {
  String id = 'fixture-provider',
  String? cursor,
  String? observation,
  Map<String, String> headers = const {},
}) => http.Response(
  jsonEncode({
    'providerId': id,
    'items': rows,
    'nextCursor': cursor,
    'observation': ?observation,
    if (observation != null) 'observedAt': '2026-12-16T08:00:00Z',
  }),
  200,
  headers: headers,
);

class _Pending {
  _Pending(http.Request request)
    : method = request.method,
      path = request.url.path,
      headers = request.headers,
      body = request.body.isEmpty
          ? const {}
          : jsonDecode(request.body) as Map<String, dynamic> {
    unawaited(
      (request as http.AbortableRequest).abortTrigger!.then((_) {
        aborted = true;
      }),
    );
  }

  final Map<String, dynamic> body;
  final Map<String, String> headers;
  final String method, path;
  final response = Completer<http.Response>();
  bool aborted = false;

  void reply(http.Response value) => response.complete(value);
}

class _Workspace {
  _Workspace(this.tester, this.light);

  final WidgetTester tester;
  final bool light;
  final searches = <_Pending>[];
  http.Response Function(http.Request)? approval;
  final leases = <_Pending>[];
  final details = <_Pending>[];
  late final AuthenticationService service;

  static Future<_Workspace> open(
    WidgetTester tester, {
    Completer<http.Response>? administratorCheck,
    bool light = false,
  }) async {
    final workspace = _Workspace(tester, light);
    tester.view.physicalSize = const Size(1600, 900);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    workspace.service = AuthenticationService(
      client: MockClient.streaming((request, _) async {
        final response = await workspace.respond(
          request as http.Request,
          administratorCheck,
        );
        return http.StreamedResponse(
          Stream.value(response.bodyBytes),
          response.statusCode,
          headers: response.headers,
        );
      }),
    );
    await workspace.service.connect(Uri.parse('https://server.example'));
    await workspace.service.signInAsAdministrator('test-secret');
    await tester.pumpWidget(
      StudioApp(authenticationService: workspace.service),
    );
    await tester.pump();
    return workspace;
  }

  Future<http.Response> respond(
    http.Request request,
    Completer<http.Response>? administratorCheck,
  ) async {
    switch (request.url.path) {
      case '/api/v1/auth/configuration':
        return http.Response(
          '{"bootstrap":true}',
          200,
          headers: {'content-type': 'application/json'},
        );
      case '/api/v1/admin/login':
        return http.Response('{"session":"test-session"}', 200);
      case '/api/v1/admin/status':
        return http.Response(
          '{"bootstrap":false,"navigationPermissions":["registry","administration"]}',
          200,
        );
      case '/api/v1/admin/check':
        return administratorCheck?.future ?? http.Response('', 204);
      case '/api/v1/admin/logout':
        return http.Response('', 204);
      case '/api/v1/registry/providers/search':
        final call = _Pending(request);
        searches.add(call);
        return call.response.future;
      case '/api/v1/registry/registrations/triage':
      case '/api/v1/registry/registrations/10000000-0000-4000-8000-000000000001/confirm':
      case '/api/v1/registry/registrations/10000000-0000-4000-8000-000000000001/reject':
      case '/api/v1/registry/registrations/pending':
        return approval?.call(request) ??
            http.Response('{"items":[],"more":false}', 200);
      case '/api/v1/registry/providers/search-light':
        if (!light) return http.Response('', 404);
        final call = _Pending(request);
        searches.add(call);
        return call.response.future;
      case '/api/v1/registry/providers/lease-status':
        final call = _Pending(request);
        leases.add(call);
        return call.response.future;
      default:
        if (request.url.path.endsWith('/summary-light')) {
          if (!light) return http.Response('', 404);
        }
        if (request.url.path.startsWith('/api/v1/registry/providers/')) {
          final call = _Pending(request);
          details.add(call);
          return call.response.future;
        }
        throw StateError('Unexpected route: ${request.url.path}');
    }
  }

  Future<void> tick() async {
    await tester.pump(const Duration(seconds: 30));
    await tester.pump();
  }

  Future<void> close() async {
    await tester.pumpWidget(const SizedBox.shrink());
    service.dispose();
  }
}
