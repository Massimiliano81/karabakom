// SPDX-License-Identifier: Apache-2.0
import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:karabakom_studio/app/registry_resource_picker.dart';
import 'package:karabakom_studio/app/users_roles_screen.dart';
import 'user_fixture.dart';
import 'package:karabakom_studio/auth/auth_service.dart';
import 'package:karabakom_studio/l10n/app_localizations.dart';

class _Admin extends ChangeNotifier implements AuthenticationService {
  @override
  bool administrator = true;
  @override
  int get sessionGeneration => 1;
  @override
  dynamic noSuchMethod(Invocation invocation) => super.noSuchMethod(invocation);

  @override
  bool get canReadRegistry => true;
  bool partial = false;
  Map<String, dynamic> user = ordinary();
  int reads = 0;

  @override
  Future<http.Response> administratorRequest(String method, String path,
      [Map<String, dynamic>? body]) async {
    if (path.endsWith('/roles')) return http.Response('{"roles":[]}', 200);
    if (path.contains('/users?')) {
      return http.Response(jsonEncode({'users':[user], 'total':1}), 200);
    }
    if (method == 'PATCH') {
      user = {...user, ...body!, 'version': 1};
    } else {
      reads++;
      if (partial && reads > 1) {
        return http.Response(jsonEncode({...user, 'registryResources':['urn:a']}), 200);
      }
    }
    return http.Response(jsonEncode(user), 200);
  }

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

  for (final partial in [true, false]) {
    testWidgets('verify persisted 66-resource assignment, partial = $partial', (tester) async {
      final admin = _Admin()..partial = partial;
      tester.view.physicalSize = const Size(1700, 1700);
      tester.view.devicePixelRatio = 1;
      addTearDown(tester.view.resetPhysicalSize);
      addTearDown(tester.view.resetDevicePixelRatio);
      await tester.pumpWidget(MaterialApp(
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        home: Scaffold(body: SingleChildScrollView(
          child: UsersRolesScreen(authenticationService: admin),
        )),
      ));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Sample Person'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Resource access'));
      await tester.pumpAndSettle();
      final lines = List.generate(66, (i) => 'urn:demo:asset$i');
      await tester.enterText(find.byType(TextField).at(1), [...lines, lines.first].join('\n'));
      await tester.pumpAndSettle();
      await tester.ensureVisible(find.text('Save changes'));
      await tester.tap(find.text('Save changes'));
      await tester.pumpAndSettle();
      expect(admin.reads, 2);
      expect(admin.user['registryResources'], unorderedEquals(lines));
      expect(find.text('Changes saved.'), partial ? findsNothing : findsOneWidget);
      expect(find.textContaining('Save could not be verified'), partial ? findsOneWidget : findsNothing);
    });
  }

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
