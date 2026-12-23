// SPDX-License-Identifier: Apache-2.0
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:karabakom_studio/ai/api.dart';
import 'package:karabakom_studio/ai/workspace.dart';

const presets = [
  'openai',
  'azure',
  'anthropic',
  'gemini',
  'bedrock',
  'mistral',
  'groq',
  'deepseek',
  'ollama',
  'vllm',
  'lmstudio',
  'custom',
];

class Fixture implements AiApi {
  final rows = <Map<String, dynamic>>[];
  AiFailure? failure;
  int writes = 0;
  bool submitted = false;
  Map<String, dynamic> record(String id, {bool active = false}) => {
    'id': id,
    'version': 2,
    'preset': active ? 'custom' : 'openai',
    'active': active,
    'zone': active ? 'private' : 'public',
    'name': id,
    'endpoint': 'https://example.test',
    'model': 'small',
    'credentialPresent': true,
    'verified': true,
  };
  @override
  Future<Map<String, dynamic>> request(
    String method,
    String suffix, {
    Map<String, dynamic>? body,
    int? revision,
  }) async {
    if (suffix == '/presets') {
      return {
        'items': [
          for (final p in presets)
            {
              'id': p,
              'label': p,
              'implemented': p != 'bedrock',
              'base': 'https://example.test',
              'protocol': 'chat',
              'auth': 'bearer',
              'discovery': true,
            },
        ],
      };
    }
    if (suffix.startsWith('/audit')) {
      return {
        'items': [
          {
            'sequence': 1,
            'actor': 'local-administrator',
            'timestamp': 100,
            'operation': 'inference',
            'responseModel': 'fixture-model',
            'inputTokens': 12,
            'outcome': 'OK',
            'version': 1,
          },
        ],
        'total': 1,
      };
    }
    if (method == 'GET') {
      return {
        'items': rows,
        'generation': 3,
        'revision': 7,
        'activeItem': rows.where((r) => r['active'] == true).firstOrNull,
      };
    }
    expect(revision, 7);
    writes++;
    if (failure != null) throw failure!;
    if (suffix == '/activation') {
      expect(body!['generation'], 3);
      expect(
        body['oldId'],
        rows.where((r) => r['active'] == true).firstOrNull?['id'] ?? '',
      );
      for (final r in rows) {
        r['active'] = r['id'] == body['newId'];
      }
    } else if (suffix.endsWith('/credential-intent')) {
      return {'intent': 'once', 'clientPasswordRequired': true};
    } else if (suffix.endsWith('/credential')) {
      submitted =
          body?['intent'] == 'once' &&
          body?['secret'] == 'synthetic' &&
          body?['clientPassword'] == 'fixture';
    } else if (suffix == '') {
      rows.add({
        ...record('created'),
        ...body!,
        'credentialPresent': false,
        'verified': false,
      });
      return {'item': rows.last};
    } else if (method == 'DELETE') {
      rows.clear();
    }
    return {
      'outcome': 'OK',
      if (suffix.endsWith('/inference')) ...{
        'responseModel': 'fixture-model',
        'inputTokens': 12,
        'outputTokens': 8,
      },
    };
  }
}

void main() {
  late Fixture api;
  Future<void> start(
    WidgetTester t, [
    Size size = const Size(1440, 900),
  ]) async {
    t.view.devicePixelRatio = 1;
    t.view.physicalSize = size;
    addTearDown(t.view.resetPhysicalSize);
    addTearDown(t.view.resetDevicePixelRatio);
    await t.pumpWidget(
      MaterialApp(
        home: Scaffold(body: AiWorkspace(api: api)),
      ),
    );
    await t.pumpAndSettle();
  }

  Future<void> tap(WidgetTester t, String label) async {
    await t.pumpAndSettle();
    final f = find.text(label).last;
    await t.ensureVisible(f);
    await t.pumpAndSettle();
    await t.tap(f);
    await t.pumpAndSettle();
  }

  setUp(() {
    api = Fixture();
  });
  for (final size in [
    const Size(1920, 1080),
    const Size(1440, 900),
    const Size(1024, 768),
    const Size(820, 1080),
    const Size(390, 844),
  ]) {
    testWidgets('Empty workspace $size', (t) async {
      await start(t, size);
      expect(find.text('No saved configurations.'), findsOneWidget);
      await tap(t, '+ New configuration');
      expect(api.writes, 0);
    });
  }
  testWidgets('Preset list, dynamic deployment and Bedrock restrictions', (
    t,
  ) async {
    await start(t);
    final dropdown = find.byType(DropdownButton<String>).at(1);
    final menu = t.widget<DropdownButton<String>>(dropdown);
    expect(menu.items!.map((i) => i.value), presets);
    menu.onChanged!('azure');
    await t.pumpAndSettle();
    expect(find.text('Deployment name'), findsOneWidget);
    menu.onChanged!('bedrock');
    await t.pumpAndSettle();
    expect(find.textContaining('Configuration only'), findsOneWidget);
    expect(
      t
          .widget<OutlinedButton>(
            find.widgetWithText(OutlinedButton, 'Test inference'),
          )
          .onPressed,
      isNull,
    );
    menu.onChanged!('custom');
    await t.pumpAndSettle();
    expect(find.textContaining('Bearer or API key'), findsOneWidget);
  });
  testWidgets(
    'Private HTTP diagnostics require a fresh confirmation and None',
    (t) async {
      await start(t, const Size(390, 844));
      Future<void> choose(int i, String value) async {
        t
            .widget<DropdownButton<String>>(
              find.byType(DropdownButton<String>).at(i),
            )
            .onChanged!(value);
        await t.pumpAndSettle();
      }

      await choose(1, 'custom');
      final fields = find.byType(TextField);
      await t.enterText(fields.at(2), 'http://luna.valuecube.com:8000/v1');
      await tap(t, 'Save configuration');
      expect(find.textContaining('Private HTTP authorization'), findsOneWidget);
      expect(find.textContaining('Credentials prohibited'), findsOneWidget);
      expect(find.textContaining('Enter a model'), findsOneWidget);
      expect(find.textContaining('Invalid configuration name'), findsOneWidget);
      expect(api.writes, 0);
      await choose(2, 'public');
      await tap(t, 'Save configuration');
      expect(find.textContaining('HTTPS required'), findsOneWidget);
      expect(find.byType(CheckboxListTile), findsNothing);
      await choose(2, 'private');
      await choose(3, 'none');
      await t.enterText(fields.first, 'Luna');
      await tap(t, 'Allow insecure HTTP');
      await tap(t, 'Cancel');
      bool allowed() =>
          t.widget<CheckboxListTile>(find.byType(CheckboxListTile)).value!;
      expect(allowed(), false);
      Future<void> authorize() async {
        await tap(t, 'Allow insecure HTTP');
        await tap(t, 'Confirm');
        expect(allowed(), true);
      }

      await authorize();
      await t.enterText(fields.last, 'qwen4');
      await t.pumpAndSettle();
      expect(allowed(), false);
      await authorize();
      api.failure = const AiFailure(400, 'policy_missing');
      await tap(t, 'Save configuration');
      expect(
        find.textContaining('Private network policy missing'),
        findsOneWidget,
      );
      expect(allowed(), false);
      api.failure = null;
      await authorize();
      await tap(t, 'Save configuration');
      expect(api.rows.single['authentication'], 'none');
      expect(api.rows.single['allowInsecureHttp'], true);
      expect(find.text('Configure credentials'), findsNothing);
      expect(find.textContaining('HTTP (unencrypted)'), findsOneWidget);
      await tap(t, 'Test inference');
      await tap(t, 'Confirm');
      expect(find.textContaining('Successful'), findsOneWidget);
      await t.enterText(fields.first, 'New name');
      await t.pumpAndSettle();
      expect(allowed(), false);
      await authorize();
      await t.enterText(fields.at(2), 'http://new.example/v1');
      await t.pumpAndSettle();
      expect(allowed(), false);
    },
  );

  testWidgets('Unsaved, save inactive, audit and delete', (t) async {
    await start(t);
    await t.enterText(find.byType(TextField).first, 'Example');
    await t.pumpAndSettle();
    await tap(t, '+ New configuration');
    await tap(t, 'Cancel');
    await t.enterText(find.byType(TextField).last, 'small');
    await tap(t, 'Save configuration');
    expect(api.rows.single['active'], false);
    await tap(t, 'Audit history');
    expect(find.textContaining('local-administrator'), findsOneWidget);
    expect(
      find.textContaining('Response model fixture-model · Input tokens 12'),
      findsOneWidget,
    );
    expect(find.textContaining('Output tokens'), findsNothing);
    await tap(t, 'Back to configuration');
    await tap(t, 'Delete');
    await tap(t, 'Confirm');
    expect(api.rows, isEmpty);
  });
  testWidgets(
    'Replacement clears both controllers and cancels without sending',
    (t) async {
      api.rows.add(api.record('one'));
      await start(t);
      for (final action in ['Cancel', 'Confirm replacement']) {
        await tap(t, 'Replace credentials');
        final c = t
            .widgetList<TextField>(find.byType(TextField))
            .map((w) => w.controller!)
            .toList();
        await t.enterText(find.byType(TextField).first, 'synthetic');
        await t.enterText(find.byType(TextField).last, 'fixture');
        await tap(t, action);
        expect(c.every((v) => v.text.isEmpty), true);
        expect(api.submitted, action != 'Cancel');
      }
      await tap(t, 'Replace credentials');
      final secret = t
          .widget<TextField>(find.byType(TextField).first)
          .controller!;
      secret.text = 'synthetic';
      await t.pumpWidget(const SizedBox());
      expect(secret.text, isEmpty);
    },
  );
  for (final capable in [false, true]) {
    testWidgets('Private HTTP activation with semantic grant $capable', (
      t,
    ) async {
      api.rows.add(
        api.record('candidate')..addAll({
          'preset': 'custom',
          'zone': 'private',
          'authentication': 'none',
          'credentialPresent': false,
          'allowInsecureHttp': true,
          'endpoint': 'http://lab.example:8000/v1',
          'semanticCapable': capable,
        }),
      );
      await start(t);
      final button = t.widget<OutlinedButton>(
        find.widgetWithText(OutlinedButton, 'Activate'),
      );
      expect(button.onPressed != null, capable);
    });
  }
  testWidgets('Switch and deactivate only on confirmation', (t) async {
    api.rows.addAll([
      api.record('candidate'),
      api.record('current', active: true),
    ]);
    await start(t);
    await tap(t, 'Activate');
    expect(find.textContaining('Private to public'), findsOneWidget);
    expect(api.writes, 0);
    await tap(t, 'Confirm');
    expect(api.rows.first['active'], true);
    expect(api.rows.last['active'], false);
    await tap(t, 'Deactivate');
    await tap(t, 'Confirm');
    expect(api.rows.any((r) => r['active']), false);
  });
  testWidgets('Stale switch retains previous selection without retry', (
    t,
  ) async {
    api.rows.addAll([
      api.record('candidate'),
      api.record('current', active: true),
    ]);
    api.failure = const AiFailure(412, 'stale');
    await start(t);
    await tap(t, 'Activate');
    await tap(t, 'Confirm');
    expect(find.textContaining('Configuration changed'), findsOneWidget);
    expect(find.textContaining('Active · current'), findsOneWidget);
    expect(api.writes, 1);
  });
  testWidgets('Diagnostic success and sanitized failure', (t) async {
    api.rows.add(api.record('one'));
    await start(t);
    await tap(t, 'Test inference');
    await tap(t, 'Confirm');
    expect(find.textContaining('Successful'), findsOneWidget);
    api.failure = const AiFailure(502, 'TLS');
    expect(
      find.textContaining(
        'Response model fixture-model · Input tokens 12 · Output tokens 8',
      ),
      findsOneWidget,
    );
    await tap(t, 'Test connection');
    await tap(t, 'Confirm');
    expect(find.textContaining('TLS failure'), findsWidgets);
  });

  for (final error in {
    'CATALOG_INVALID': 'Invalid model catalog',
    'POLICY':
        'Check the destination grant and explicit inference authorization',
    'TIMEOUT': 'Check provider availability and latency',
    'PROTOCOL': 'Unexpected provider response',
    'invalid_response': 'Invalid Studio API response',
  }.entries) {
    testWidgets('Connection identifies ${error.key}', (t) async {
      api.rows.add(api.record('one'));
      await start(t);
      api.failure = AiFailure(502, error.key);
      await tap(t, 'Test connection');
      await tap(t, 'Confirm');
      expect(find.textContaining(error.value), findsWidgets);
    });
  }

  testWidgets('Active diagnostic available and retained on reload', (t) async {
    api.rows.add(api.record('one', active: true));
    await start(t);
    await tap(t, 'Test connection');
    await tap(t, 'Confirm');
    await tap(t, 'Reload');
    expect(find.textContaining('Successful'), findsOneWidget);
    expect(
      t
          .widget<OutlinedButton>(
            find.widgetWithText(OutlinedButton, 'Replace credentials'),
          )
          .onPressed,
      isNull,
    );
  });
}
