// SPDX-License-Identifier: Apache-2.0
import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:karabakom_studio/app/registry_resource_picker.dart';
import 'package:karabakom_studio/auth/auth_service.dart';
import 'package:karabakom_studio/l10n/app_localizations.dart';

class _Admin extends ChangeNotifier implements AuthenticationService {
  @override
  bool administrator = true;
  @override
  int get sessionGeneration => 1;
  @override
  dynamic noSuchMethod(Invocation invocation) => super.noSuchMethod(invocation);

  void expire() {
    administrator = false;
    notifyListeners();
  }

  @override
  Future<http.Response> registryRequest(String path, Map<String, dynamic> body,
      {String? ifMatch}) async {
    final providers = path.endsWith('search-light');
    expect(ifMatch, providers ? isNull : '"head"');
    if (path.endsWith('describe')) {
      expect(body['resourcePreview'], 'registration');
      expect(body['offeringRevisionIri'], 'rev');
    }
    return http.Response(jsonEncode(providers ? {
      'composition': {'installedSectors': ['MANUFACTURING','BANKING']},
      'items': [{'providerId':'test-api','displayName':'Test API'}],
    } : path.endsWith('search') ? {
      'providerId':'test-api',
      'items':[{'name':'Get order','description':'Read','offeringRevisionIri':'rev'}],
    } : {
      'offeringRevisionIri':'rev',
      'registryResources':['urn:a','urn:b'],
    }), 200, headers: {'etag':'"head"'});
  }
}

void main() {
  test('66 exact resources survive CRLF paste and unordered readback', () {
    final resources = List.generate(66, (i) => 'urn:demo:asset$i');
    final draft = exactResources('${resources.join("\r\n")}\nurn:demo:asset0 ');
    expect(draft.length, 66);
    expect(sameAssignment(draft, resources.reversed.toList()), isTrue);
    expect(sameAssignment(draft, resources.take(1).toList()), isFalse);
    expect(sameAssignment(draft, [...resources.take(65), 'urn:other']), isFalse);
    expect(() => exactResources('urn:demo:*'), throwsFormatException);
  });

  for (final expire in [false, true]) {
    testWidgets('registration preview, expired session = $expire', (tester) async {
      final admin = _Admin();
      Set<String>? result;
      await tester.pumpWidget(MaterialApp(
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        home: Builder(builder: (context) => Scaffold(body: TextButton(
          onPressed: () async {
            result = await showDialog<Set<String>>(context: context,
                builder: (_) => RegistryResourcePicker(auth: admin, assigned: const {'urn:a'}));
          },
          child: const Text('Open'),
        ))),
      ));
      for (final name in ['Open','Test API','Get order']) {
        await tester.tap(find.text(name));
        await tester.pumpAndSettle();
      }
      expect(find.text('Add to draft (+1)'), findsOneWidget);
      if (expire) {
        admin.expire();
        await tester.pumpAndSettle();
        expect(tester.widget<FilledButton>(find.byType(FilledButton)).onPressed, isNull);
        expect(find.text('Get order'), findsNothing);
      } else {
        await tester.tap(find.text('Add to draft (+1)'));
        await tester.pumpAndSettle();
        expect(result, {'urn:b'});
      }
    });
  }
}
