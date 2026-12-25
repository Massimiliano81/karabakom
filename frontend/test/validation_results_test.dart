// SPDX-License-Identifier: Apache-2.0
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:karabakom_studio/app/validation_results.dart';
import 'package:karabakom_studio/l10n/app_localizations.dart';

void main() {
  testWidgets('A complete assessment can still fail matching', (tester) async {
    tester.view.physicalSize = const Size(320, 740);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    var opened = 0;
    await tester.pumpWidget(
      MaterialApp(
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        locale: const Locale('it'),
        home: Builder(
          builder: (context) {
            final s = AppLocalizations.of(context)!;
            return Scaffold(
              body: MediaQuery(
                data: MediaQuery.of(
                  context,
                ).copyWith(textScaler: TextScaler.linear(1.6)),
                child: SingleChildScrollView(
                  child: ValidationResults(
                    const {
                      'coverage': 'PASSED',
                      'matching': 'FAILED',
                      'graph': 'NOT_EXECUTED',
                    },
                    publication: s.uxPrivate,
                    review: (s.uxReviewIssues, () => opened++),
                  ),
                ),
              ),
            );
          },
        ),
      ),
    );
    await tester.pumpAndSettle();
    final s = AppLocalizations.of(
      tester.element(find.byType(ValidationResults)),
    )!;
    expect(find.text('Da verificare'), findsOneWidget);
    expect(find.text('Privata · In Triage'), findsOneWidget);
    expect(find.text(s.uxAssessedUnmatched), findsOneWidget);
    expect(find.text(s.triageUnknown), findsNWidgets(7));
    expect(find.text(s.triageSkipped), findsOneWidget);
    expect(opened, 0);
    await tester.ensureVisible(find.text(s.uxReviewIssues));
    await tester.pumpAndSettle();
    await tester.tap(find.text(s.uxReviewIssues));
    expect(opened, 1);
    expect(tester.takeException(), isNull);
  });

  test('A parameter needs request evidence to be called an input', () async {
    final s = await AppLocalizations.delegate.load(const Locale('en'));
    expect(mappingDirection(s, 'PARAMETER', ['value']), s.uxParameter);
    expect(
      mappingDirection(s, 'PARAMETER', [
        'operations',
        'x',
        'inputSchema',
        'value',
      ]),
      s.contractInput,
    );
    expect(mappingDirection(s, 'OUTPUT', []), s.contractOutput);
    expect(mappingDirection(s, null, []), s.contractUnknown);
  });
}
