// SPDX-License-Identifier: Apache-2.0
import 'dart:async';
import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:karabakom_studio/app/search_statistics.dart';
import 'package:karabakom_studio/auth/auth_service.dart';
import 'package:karabakom_studio/l10n/app_localizations.dart';

class _Admin extends AuthenticationService {
  _Admin() {
    administrator = true;
    administratorBootstrap = false;
    administratorNavigation = {'discovery'};
    administratorPermissions = {'discovery:read'};
  }
  final requests = <int>[];
  bool empty = false, limited = false;
  int status = 200;
  Completer<void>? hold;
  void revoke() {
    administrator = false;
    notifyListeners();
  }

  @override
  Future<http.Response> searchStatistics(int hours) async {
    requests.add(hours);
    if (hours == 1 && hold != null) await hold!.future;
    final n = hours == 1
        ? 12
        : hours == 24
        ? 24
        : 7;
    final step = hours * 3600000 ~/ n;
    const start = 1797000000000;
    Map<String, dynamic> series(String label, int count, int ms) => {
      'label': label,
      'total': {
        'count': count,
        'start': start,
        if (count > 0) ...{'average': ms, 'p95': ms + 5},
      },
      'points': [
        for (int i = 0; i < n; i++)
          {
            'start': start + i * step,
            'count': i == n - 1 ? count : 0,
            if (i == n - 1 && count > 0) ...{'average': ms, 'p95': ms + 5},
          },
      ],
    };
    return http.Response(
      jsonEncode({
        'from': start,
        'until': start + n * step,
        'limited': limited,
        'incomplete': limited,
        'all': series('', empty ? 0 : 100, 26),
        'top': empty
            ? []
            : [
                series('Shipment status', 60, 15),
                series('Delivery date', 21, 33),
              ],
      }),
      status,
    );
  }
}

void main() {
  late _Admin auth;
  setUp(() => auth = _Admin());
  Future<void> start(WidgetTester t, {bool narrow = false}) async {
    await t.binding.setSurfaceSize(Size(narrow ? 320 : 1120, 920));
    addTearDown(() => t.binding.setSurfaceSize(null));
    await t.pumpWidget(
      MaterialApp(
        locale: Locale(narrow ? 'it' : 'en'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: Scaffold(body: SearchStatistics(authentication: auth)),
      ),
    );
    await t.pumpAndSettle();
  }

  Future<void> tap(WidgetTester t, String label) async {
    final target = find.text(label).last;
    await t.ensureVisible(target);
    await t.pumpAndSettle();
    await t.tap(target);
    await t.pumpAndSettle();
  }

  testWidgets('ranking, other count, reset and time windows', (t) async {
    await start(t);
    expect(find.text('Other searches · 19'), findsOneWidget);
    await tap(t, 'Shipment status');
    expect(find.text('15 ms'), findsOneWidget);
    expect(find.text('20 ms'), findsOneWidget);
    await tap(t, 'Show all');
    expect(find.text('26 ms'), findsOneWidget);
    await tap(t, 'Last hour');
    await tap(t, '7 days');
    expect(auth.requests, [24, 1, 168]);
    await t.tap(find.byTooltip('Previous interval'));
    await t.pumpAndSettle();
    expect(find.textContaining('· Searches 0'), findsOneWidget);
  });
  testWidgets('Italian phone ranking and accessible values', (t) async {
    await start(t, narrow: true);
    await tap(t, 'Delivery date');
    expect(find.text('33 ms'), findsOneWidget);
    await tap(t, 'Vedi i valori');
    expect(find.byType(DataTable), findsOneWidget);
    await tap(t, 'Mostra tutte');
    expect(find.text('Tutte le ricerche'), findsOneWidget);
  });
  testWidgets('an empty server has no latency', (t) async {
    auth.empty = true;
    await start(t);
    expect(find.textContaining('No searches completed'), findsOneWidget);
    expect(find.text('—'), findsNWidgets(2));
  });
  testWidgets('partial counters and ranking are disclosed', (t) async {
    auth.limited = true;
    await start(t);
    expect(find.textContaining('Partial ranking'), findsOneWidget);
    expect(find.textContaining('Counts are partial'), findsOneWidget);
  });
  testWidgets('late reads cannot replace the selected range', (t) async {
    await start(t);
    auth.hold = Completer<void>();
    await t.tap(find.text('Last hour'));
    await t.pump();
    await t.tap(find.text('7 days'));
    await t.pumpAndSettle();
    auth.hold!.complete();
    await t.pumpAndSettle();
    await tap(t, 'View values');
    expect(t.widget<DataTable>(find.byType(DataTable)).rows.length, 7);
  });
  testWidgets('permission loss while reading discards labels', (t) async {
    await start(t);
    auth.hold = Completer<void>();
    await t.tap(find.text('Last hour'));
    await t.pump();
    auth.revoke();
    auth.hold!.complete();
    await t.pumpAndSettle();
    expect(find.text('Shipment status'), findsNothing);
  });
  for (final status in [403, 429, 503]) {
    testWidgets('no stale data after $status', (t) async {
      await start(t);
      auth.status = status;
      await tap(t, 'Last hour');
      expect(find.text('Shipment status'), findsNothing);
      expect(find.text('26 ms'), findsNothing);
    });
  }
  test('local administrator after bootstrap only', () {
    expect(auth.canReadStatistics, isTrue);
    auth.administratorBootstrap = true;
    expect(auth.canReadStatistics, isFalse);
    auth.administratorBootstrap = false;
    auth.administratorPermissions.clear();
    expect(auth.canReadStatistics, isFalse);
    auth.revoke();
    auth.effectivePermissions = {'discovery:read'};
    expect(auth.canReadStatistics, isFalse);
  });
}
