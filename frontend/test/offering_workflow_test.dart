// SPDX-License-Identifier: Apache-2.0
import 'dart:async';
import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:karabakom_studio/app/approval_policy.dart';
import 'package:karabakom_studio/app/approvals.dart';
import 'package:karabakom_studio/app/triage.dart';
import 'package:karabakom_studio/app/offering_triage.dart';
import 'package:karabakom_studio/auth/auth_service.dart';
import 'package:karabakom_studio/l10n/app_localizations.dart';

class _Session extends AuthenticationService {
  final requests = <Map<String, dynamic>>[];
  final responses = <Object>[];
  @override
  bool get canReadRegistry => true;
  http.Response send(Map<String, dynamic> request) {
    requests.add(request);
    final next = responses.removeAt(0);
    return next is int
        ? http.Response('', next)
        : http.Response(jsonEncode(next), 200);
  }

  @override
  Future<http.Response> administratorRequest(
    String method,
    String path, [
    Map<String, dynamic>? body,
  ]) async => send({'path': path, 'method': method, ...?body});
  @override
  Future<http.Response> approvalRequest(
    String route,
    Map<String, dynamic> body, {
    Completer<void>? cancellation,
  }) async => send({'route': route, ...body});
  @override
  Future<http.Response> synonymRequest(Map<String, String> fields) async =>
      send(fields);
}

Widget app(Widget child, {String language = 'en'}) => MaterialApp(
  locale: Locale(language),
  localizationsDelegates: AppLocalizations.localizationsDelegates,
  supportedLocales: AppLocalizations.supportedLocales,
  home: Scaffold(
    body: child is ApprovalPolicy ? child : SingleChildScrollView(child: child),
  ),
);

void main() {
  testWidgets('mixed queue opens the authorized offering detail', (t) async {
    final row = {
      'registration': 'reg',
      'qualificationRevision': 'rev',
      'received': '2026-12-23T12:00:00Z',
      'provider': 'Factory',
      'origin': 'OPENAPI',
      'category': 'OFFERING_TRIAGE',
      'acceptanceCount': 97,
      'triageCount': 3,
    };
    final auth = _Session()
      ..responses.addAll([
        {
          'head': 'h',
          'items': [row],
          'more': false,
        },
        {
          ...row,
          'head': 'h',
          'canManageOfferings': true,
          'items': [],
          'more': false,
        },
      ]);
    await t.pumpWidget(app(Triage(authentication: auth)));
    await t.pumpAndSettle();
    await t.ensureVisible(find.text('Factory'));
    await t.tap(find.text('Factory'));
    await t.pumpAndSettle();
    expect(find.textContaining('97 Ready for review'), findsOneWidget);
    expect(find.byType(OfferingTriage), findsOneWidget);
  });

  testWidgets(
    'automatic approvals use the loaded revision and stop on conflict',
    (t) async {
      final auth = _Session()
        ..responses.addAll([
          {
            'automaticApprovals': false,
            'independentManualReview': true,
            'revision': 'v1',
          },
          409,
        ]);
      await t.pumpWidget(app(ApprovalPolicy(authentication: auth)));
      await t.pumpAndSettle();
      await t.tap(find.byType(Switch));
      await t.pumpAndSettle();
      await t.tap(find.text('Save changes'));
      await t.pumpAndSettle();
      expect(auth.requests.last, {
        'path': '/api/v1/admin/automatic-approvals',
        'method': 'POST',
        'revision': 'v1',
        'automaticApprovals': true,
      });
      expect(find.byType(Switch), findsNothing);
      expect(find.textContaining('latest receipt'), findsOneWidget);
    },
  );

  testWidgets('receipt pins survive selection, stale command clears the form', (
    t,
  ) async {
    final auth = _Session()
      ..responses.addAll([
        {
          'registrationId': 'receipt',
          'generation': 'gen',
          'total': 1,
          'items': [
            {
              'selector': 'orderUsage',
              'offeringId': 'one',
              'revisionId': 'r',
              'assessmentId': 'a',
              'outcome': 'TRIAGE',
            },
          ],
        },
        {'targets': [], 'corrections': {}, 'versions': {}},
        409,
      ]);
    await t.pumpWidget(
      app(
        OfferingTriage(
          auth: auth,
          registration: 'receipt',
          changed: () => fail('stale edit'),
        ),
      ),
    );
    for (final label in ['Review offerings', 'orderUsage']) {
      await t.tap(find.text(label));
      await t.pumpAndSettle();
    }
    await t.enterText(find.byType(TextField), 'Review operation');
    await t.pumpAndSettle();
    await t.tap(find.text('Request resubmission'));
    await t.pumpAndSettle();
    expect(auth.requests.last, {
      'route': 'receipt/triage',
      'action': 'REQUEST_RESUBMISSION',
      'generation': 'gen',
      'offset': '0',
      'offering': 'one',
      'revision': 'r',
      'assessment': 'a',
      'reason': 'Review operation',
    });
    expect(find.byType(TextField), findsNothing);
    expect(find.textContaining('latest receipt'), findsOneWidget);
  });

  testWidgets('changing a synonym invalidates the preview', (t) async {
    final auth = _Session()
      ..responses.addAll([
        for (final token in ['one', 'two'])
          {
            'head': 'h',
            'preview': token,
            'impacted': [],
            'examined': 4,
            'previouslyUnmatched': 2,
            'resolved': 1,
            'ambiguous': 0,
          },
        {'head': 'h2'},
      ]);
    var saved = false;
    await t.pumpWidget(
      app(SynonymEditor(auth: auth, head: 'h', changed: () => saved = true)),
    );
    await t.tap(find.text('Enterprise synonyms'));
    await t.pumpAndSettle();
    await t.enterText(find.byType(TextFormField).first, 'urn:term');
    for (final word in ['Job', 'Work']) {
      await t.enterText(find.byType(TextFormField).at(1), word);
      await t.pumpAndSettle();
      await t.tap(find.text('Preview impact'));
      await t.pumpAndSettle();
    }
    await t.tap(find.text('Apply reviewed change'));
    await t.pumpAndSettle();
    expect(auth.requests.last, {
      'head': 'h',
      'concept': 'urn:term',
      'add': 'Work',
      'preview': 'two',
    });
    expect(saved, isTrue);
  });

  for (final language in ['en', 'it']) {
    testWidgets('independent reviewer inspects the manual association ($language)', (
      t,
    ) async {
      final row = {
        'registration': 'reg',
        'qualificationRevision': 'rev',
        'associationDigest': 'd',
        'received': '2026-12-23T12:00:00Z',
        'provider': 'Factory',
        'origin': 'MCP',
        'manualCount': 9,
        'deterministicCount': 0,
        'assistedCount': 0,
        'effect': 'FIRST',
        'offeringSelector': 'orderUsage',
      };
      final auth = _Session()
        ..responses.addAll([
          {
            'head': 'h',
            'items': [row],
            'more': false,
          },
          {
            ...row,
            'head': 'h',
            'canApprove': true,
            'more': true,
            'items': [
              for (var index = 0; index < 8; index++)
              {
                'current': {
                  'matchingSource': 'MANUAL',
                  'label': 'Job $index',
                  'contract': {
                    'category': 'CAPABILITY',
                    'canonical': 'urn:job',
                    'edition': 'urn:e',
                    'overrideVersion': 'v1',
                    'selector': ['job$index'],
                  },
                },
              },
            ],
          },
        ]);
      await t.pumpWidget(app(Approvals(authentication: auth), language: language));
      await t.pumpAndSettle();
      await t.tap(find.textContaining('orderUsage'));
      await t.pumpAndSettle();
      final labels = AppLocalizations.of(t.element(find.byType(Approvals)))!;
      expect(labels.localeName, language);
      expect(auth.requests.length, 2);
      expect(
        t
            .widget<FilledButton>(
              find.widgetWithText(FilledButton, labels.approvalConfirm),
            )
            .onPressed,
        isNotNull,
      );
    });
  }
}
