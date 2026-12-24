// SPDX-License-Identifier: Apache-2.0
import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:karabakom_studio/app/semantic_editor.dart';
import 'package:karabakom_studio/auth/auth_service.dart';
import 'package:karabakom_studio/l10n/app_localizations.dart';

class _Catalog implements AuthenticationService {
  final calls = <Map<String, String>>[];
  int status = 200;
  bool duplicate = false, standard = false;
  @override
  int get sessionGeneration => 1;
  @override
  Future<http.Response> catalogRequest(Map<String, String> fields) async {
    calls.add(fields);
    final term = {
      'name': 'Delivery window',
      'meaning': 'Agreed time for delivery',
      'enterprise': !standard,
      'concept': 'one',
      'synonyms': ['Delivery slot'],
      'editable': !standard,
    };
    final data = switch (fields['action']) {
      'list' => {
        'head': 'v1',
        'scope': 'reader',
        'collections': standard
            ? []
            : [
                {'id': 'one', 'name': 'Warehouse'},
              ],
        'rows': [term],
        'more': !fields.containsKey('offset'),
      },
      'open' => {'term': term},
      'check' when duplicate => {
        'matches': [term],
      },
      'edit' when fields.containsKey('preview') => {'saved': true},
      'check' ||
      'edit' => {'preview': 'checked', 'affected': 1, 'ambiguous': 0},
      'create' => {'saved': true},
      _ => throw StateError('unexpected action'),
    };
    return http.Response(jsonEncode(data), status);
  }

  @override
  dynamic noSuchMethod(Invocation invocation) => super.noSuchMethod(invocation);
}

void main() {
  late _Catalog auth;
  Future<void> start(
    WidgetTester t, {
    String lang = 'en',
    double width = 1024,
  }) async {
    t.view.physicalSize = Size(width, 820);
    t.view.devicePixelRatio = 1;
    addTearDown(t.view.resetPhysicalSize);
    addTearDown(t.view.resetDevicePixelRatio);
    await t.pumpWidget(
      MaterialApp(
        locale: Locale(lang),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: Scaffold(body: SemanticEditor(authentication: auth)),
      ),
    );
    await t.pumpAndSettle();
  }

  Future<void> tap(WidgetTester t, String label) async {
    await t.tap(find.text(label).last);
    await t.pumpAndSettle();
  }

  Future<void> draft(WidgetTester t) async {
    await tap(t, 'New term');
    await t.enterText(find.byType(TextField).at(1), 'Pickup window');
    await t.enterText(
      find.byType(TextField).at(2),
      'Time agreed for collecting an order.',
    );
    await tap(t, 'Check');
  }

  setUp(() {
    auth = _Catalog();
  });
  testWidgets('Italian narrow list, search and read-only standard', (t) async {
    auth.standard = true;
    await start(t, lang: 'it', width: 320);
    expect(find.text('Nuovo termine'), findsNothing);
    await t.enterText(find.byType(TextField), 'Delivery slot');
    await t.pump(const Duration(milliseconds: 350));
    await t.pumpAndSettle();
    expect(auth.calls.last['query'], 'Delivery slot');
    await tap(t, 'Avanti');
    expect(auth.calls.last['scope'], 'reader');
    await tap(t, 'Delivery window');
    expect(find.text('Sola lettura'), findsOneWidget);
    expect(find.text('Modifica termine'), findsNothing);
  });
  testWidgets(
    'blocked duplicate preserves draft, requires evidence before create',
    (t) async {
      auth.duplicate = true;
      await start(t);
      await draft(t);
      expect(find.text('Create term'), findsNothing);
      await tap(t, 'Back');
      expect(find.text('Pickup window'), findsOneWidget);
      auth.duplicate = false;
      await tap(t, 'Check');
      await tap(t, 'Create term');
      expect(auth.calls.last['action'], 'check');
      await t.enterText(
        find.byType(TextField).at(1),
        'During warehouse pickup',
      );
      await t.enterText(
        find.byType(TextField).at(2),
        'Customer collects in person',
      );
      await tap(t, 'Create term');
      expect(
        auth.calls.where((m) => m['action'] == 'create').single['preview'],
        'checked',
      );
      expect(find.text('Term saved.'), findsOneWidget);
    },
  );
  for (final status in [409, 503, 403, 200]) {
    testWidgets('review before editing, single submit $status', (t) async {
      await start(t);
      await tap(t, 'Open');
      await tap(t, 'Edit term');
      await t.enterText(
        find.byType(TextField).at(1),
        'Time agreed for local deliveries',
      );
      await tap(t, 'Check');
      expect(find.text('Before'), findsOneWidget);
      auth.status = status;
      await tap(t, 'Save changes');
      expect(auth.calls.where((m) => m.containsKey('preview')).length, 1);
      if (status == 200) {
        expect(find.text('Term saved.'), findsOneWidget);
      } else {
        expect(find.text('Term saved.'), findsNothing);
        expect(find.text('Save changes'), findsNothing);
        expect(find.text('Time agreed for local deliveries'), findsOneWidget);
        if (status == 409) {
          auth.status = 200;
          await tap(t, "Reload and keep draft");
          expect(find.text("Time agreed for local deliveries"), findsOneWidget);
          await tap(t, "Check");
          expect(auth.calls.last.containsKey("preview"), isFalse);
          expect(find.text("Before"), findsOneWidget);
        }
      }
    });
  }
  testWidgets('failed request is distinct from an empty list', (t) async {
    auth.status = 503;
    await start(t);
    expect(find.text('Try again'), findsOneWidget);
    auth.status = 200;
    await tap(t, 'Try again');
    expect(find.text('Delivery window'), findsOneWidget);
  });
}
