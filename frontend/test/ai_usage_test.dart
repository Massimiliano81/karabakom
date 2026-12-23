// SPDX-License-Identifier: Apache-2.0
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:karabakom_studio/ai/api.dart';
import 'package:karabakom_studio/ai/usage.dart';

class PolicyApi implements AiApi {
  int version = 1, writes = 0;
  int? fail;
  String endpoint = 'https://lab.example';
  String? provider = 'Local';
  bool blocked = false, effective = false;
  Map<String, dynamic> policy = {
    'enabled': false,
    'authorized': false,
    'adaptive': false,
    'passes': 1,
    'shortlist': 10,
    'seconds': 30,
    'tokens': 2048,
    'retries': 0,
    'concurrency': 2,
    'queueCapacity': 50,
    'scope': '',
  };
  @override
  Future<Map<String, dynamic>> request(
    String method,
    String suffix, {
    Map<String, dynamic>? body,
    int? revision,
  }) async {
    expect(suffix, '/usage');
    if (method == 'PUT') {
      writes++;
      if (fail != null) throw AiFailure(fail!, 'never show this');
      if (revision != version) throw const AiFailure(412, 'stale');
      policy = Map.of(body!);
      version++;
    } else {
      expect(method, 'GET');
    }
    return {
      'usage': Map.of(policy),
      'effective': effective,
      'sharingEligible': provider != null && !blocked,
      'strategy': 'B',
      'revision': version,
      'active': provider,
      if (provider != null)
        'activeItem': {
          'id': provider,
          'name': provider,
          'model': 'sample',
          'zone': 'private',
          'endpoint': endpoint,
          'policyBlocked': blocked,
        },
    };
  }
}

void main() {
  late PolicyApi api;
  setUp(() => api = PolicyApi());
  Future<void> start(WidgetTester t) async {
    t.view.devicePixelRatio = 1;
    t.view.physicalSize = const Size(1440, 1000);
    addTearDown(t.view.resetPhysicalSize);
    addTearDown(t.view.resetDevicePixelRatio);
    await t.pumpWidget(
      MaterialApp(
        home: Scaffold(
          body: Usage(api: api, onProviders: () {}),
        ),
      ),
    );
    await t.pumpAndSettle();
  }

  Future<void> tap(WidgetTester t, String text) async {
    await t.tap(find.text(text).last);
    await t.pumpAndSettle();
  }

  testWidgets('Retain a legacy threshold for repair and enforce the floor', (t) async {
    api.policy['confidenceThreshold'] = 0.94;
    await start(t);
    final state = t.state<UsageState>(find.byType(Usage));
    expect(state.draft['confidenceThreshold'], 0.94);
    expect(state.valid('confidenceThreshold', 0.9499), isFalse);
    expect(state.valid('confidenceThreshold', 0.95), isTrue);
    expect(state.valid('confidenceThreshold', 1), isTrue);
    final rounded = await api.request('GET', '/usage');
    rounded['usage']['confidenceThreshold'] = 0.95;
    rounded['legacyThreshold'] = '0.94999999999999999999';
    state.accept(rounded);
    expect(state.valid('confidenceThreshold', state.draft['confidenceThreshold']), isFalse);
    state.edit('confidenceThreshold', 0.95);
    expect(state.dirty, isTrue);
    expect(api.writes, 0);
  });

  const enable = 'Assist with registration',
      approve = 'Allow sharing with this provider';
  testWidgets(
    'No destination, invalid limits, discard and independent enabling',
    (t) async {
      api.provider = null;
      await start(t);
      expect(find.textContaining('Disabled'), findsOneWidget);
      expect(
        t.widget<SwitchListTile>(find.byType(SwitchListTile).last).onChanged,
        isNull,
      );
      await t.enterText(find.byType(TextFormField).first, '11');
      await t.pumpAndSettle();
      expect(
        t
            .widget<FilledButton>(find.widgetWithText(FilledButton, 'Save'))
            .onPressed,
        isNull,
      );
      await tap(t, 'Discard changes');
      await tap(t, enable);
      await tap(t, 'Save');
      expect(api.policy['authorized'], false);
      expect(api.policy['concurrency'], 2);
      expect(find.textContaining('No active provider'), findsWidgets);
    },
  );
  testWidgets('Reusable consent, production lock and revocation', (t) async {
    api.endpoint = 'http://lab.example:8000/v1';
    api.policy.addAll({'enabled': true, 'queueCapacity': 42});
    await start(t);
    expect(find.textContaining('approval required'), findsOneWidget);
    expect(find.textContaining('HTTP (unencrypted)'), findsOneWidget);
    expect(find.byType(SwitchListTile), findsNWidgets(2));
    await tap(t, approve);
    expect(
      find.textContaining('HTTP (unencrypted)', skipOffstage: false),
      findsNWidgets(2),
    );
    await tap(t, 'Cancel');
    expect(api.writes, 0);
    await tap(t, approve);
    expect(
      find.textContaining('eligible Enterprise Catalog definitions'),
      findsWidgets,
    );
    await tap(t, 'I agree');
    await tap(t, 'Save');
    expect(api.policy['scope'], 'semantic-v2');
    expect(api.policy['queueCapacity'], 42);

    expect(find.textContaining('locked'), findsWidgets);
    expect(find.textContaining('Ready'), findsNothing);
    await tap(t, approve);
    await tap(t, 'Save');
    expect(api.policy['scope'], '');
  });
  testWidgets('Only an effective complete policy can show Ready', (t) async {
    api.effective = true;
    api.policy['enabled'] = true;
    await start(t);
    expect(find.textContaining('Ready'), findsNothing);
    api.policy.addAll({'authorized': true, 'scope': 'semantic-v2'});
    await tap(t, 'Reload');
    expect(find.textContaining('Ready'), findsOneWidget);
    expect(find.textContaining('locked'), findsNothing);
  });
  for (final status in [412, 0, 400]) {
    testWidgets('Failed save $status never retries or rebases approval', (
      t,
    ) async {
      await start(t);
      await tap(t, approve);
      expect(
        find.textContaining('eligible Enterprise Catalog definitions'),
        findsWidgets,
      );
      await tap(t, 'I agree');
      api.fail = status;
      await tap(t, 'Save');
      expect(api.writes, 1);
      expect(find.textContaining('never show this'), findsNothing);
      api.fail = null;
      if (status == 400) {
        await tap(t, 'Save');
        expect(api.writes, 2);
        return;
      }
      expect(find.textContaining('Last known'), findsOneWidget);
      api.provider = 'Replacement';
      api.version++;
      await tap(t, 'Reload');
      await tap(t, 'Discard changes');
      expect(find.textContaining('Replacement'), findsOneWidget);
      expect(find.textContaining('Changed since last load'), findsOneWidget);
      expect(api.policy['authorized'], false);
      expect(api.writes, 1);
    });
  }
  testWidgets('Blocked destination and five responsive sizes', (t) async {
    api.blocked = true;
    api.policy['enabled'] = true;
    await start(t);
    expect(
      t.widget<SwitchListTile>(find.byType(SwitchListTile).last).onChanged,
      isNull,
    );
    for (final size in const [
      Size(1920, 1080),
      Size(1440, 900),
      Size(1024, 768),
      Size(820, 1080),
      Size(390, 844),
    ]) {
      t.view.physicalSize = size;
      await t.pumpAndSettle();
      expect(t.takeException(), isNull);
    }
    expect(api.writes, 0);
  });
}
