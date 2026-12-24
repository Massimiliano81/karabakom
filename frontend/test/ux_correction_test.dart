// SPDX-License-Identifier: Apache-2.0
import 'dart:async';
import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:karabakom_studio/app/offering_triage.dart';
import 'package:karabakom_studio/auth/auth_service.dart';
import 'package:karabakom_studio/l10n/app_localizations.dart';

class _Session extends Fake implements AuthenticationService {
  @override
  int get sessionGeneration => 1;
  int saveStatus = 200;
  Map<String, dynamic>? last;

  @override
  Future<http.Response> approvalRequest(String route, Map<String, dynamic> body,
      {Completer<void>? cancellation}) async {
    last = body;
    if (body['action'] == 'SET_OVERRIDE' && saveStatus != 200) {
      return http.Response('private response detail', saveStatus);
    }
    final data = switch (body['action']) {
      'LIST' => {
        'registrationId': 'receipt', 'generation': 'g', 'total': 1,
        'items': [{'selector': 'op-123', 'offeringId': 'o', 'revisionId': 'r', 'outcome': 'TRIAGE'}],
      },
      'TARGETS' => {
        'targets': [{'selector': 't', 'category': 'CAPABILITY', 'path': ['operations','op-123'], 'name': 'Locate fixture'}],
        'versions': {}, 'corrections': {},
      },
      'SEARCH' => {
        'items': [{'label': 'Get work order', 'description': 'Retrieve by ID', 'concept': 'c', 'edition': 'e'}],
        'more': false,
      },
      _ => <String, dynamic>{},
    };
    return http.Response(jsonEncode(data), 200);
  }
}

void main() {
  for (final language in ['en', 'it']) {
    for (final status in [200, 403, 409]) {
      testWidgets('Correction selection and refresh after HTTP $status ($language)', (tester) async {
        final session = _Session()..saveStatus = status;
        var changes = 0;
        await tester.pumpWidget(MaterialApp(
          locale: Locale(language),
          supportedLocales: AppLocalizations.supportedLocales,
          localizationsDelegates: AppLocalizations.localizationsDelegates,
          home: Scaffold(body: SingleChildScrollView(child: OfferingTriage(
            auth: session, registration: 'receipt', changed: () { changes++; },
          ))),
        ));
        final labels = AppLocalizations.of(tester.element(find.byType(OfferingTriage)))!;
        expect(labels.localeName, language);
        Future<void> tap(Finder finder) async {
          await tester.ensureVisible(finder);
          await tester.pumpAndSettle();
          await tester.tap(finder);
          await tester.pumpAndSettle();
        }
        await tap(find.text(labels.offReview));
        await tap(find.byType(ListTile).first);
        await tap(find.text('Locate fixture'));
        await tester.enterText(find.byType(TextField).last, 'work');
        await tester.pumpAndSettle();
        await tap(find.byIcon(Icons.search));
        expect(session.last!['selector'], 't');
        await tap(find.text('Get work order'));
        final save = find.widgetWithText(OutlinedButton, labels.offOverride);
        expect(tester.widget<OutlinedButton>(save).onPressed, isNull);
        await tester.enterText(find.byType(TextField).last, 'order');
        await tester.pumpAndSettle();
        expect(find.text('Get work order'), findsNothing);
        await tap(find.byIcon(Icons.search));
        await tap(find.text('Get work order'));
        await tester.enterText(find.byType(TextField).first, 'Retrieve by ID');
        await tester.pumpAndSettle();
        await tap(save);
        expect(session.last, containsPair('action', 'SET_OVERRIDE'));
        expect(session.last, containsPair('edition', 'e'));
        expect(session.last, containsPair('concept', 'c'));
        expect(session.last, containsPair('version', 'NONE'));
        expect(changes, status == 200 ? 1 : 0);
        expect(find.text('Get work order'), findsNothing);
        expect(find.text('Retrieve by ID'), findsNothing);
        expect(find.text('private response detail'), findsNothing);
        expect(save, findsNothing);
        if (status != 200) {
          final strings = AppLocalizations.of(tester.element(find.byType(OfferingTriage)))!;
          expect(find.text(status == 403 ? strings.registryUnauthorized : strings.offChanged), findsOneWidget);
          await tap(find.text(labels.offReview));
          expect(session.last!['action'], 'LIST');
          expect(session.last!.containsKey('generation'), isFalse);
          expect(find.text('Get work order'), findsNothing);
        }
      });
    }
  }
}
