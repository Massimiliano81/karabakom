// SPDX-License-Identifier: Apache-2.0
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:karabakom_studio/app/contract_functional_models.dart';
import 'package:karabakom_studio/app/contract_functional_view.dart';
import 'package:karabakom_studio/l10n/app_localizations.dart';

void main() {
  testWidgets(
    'selected operation keeps fields and protocol alternatives distinct',
    (tester) async {
      final contract = ContractFunctional.parse('''{
      "members":[{
        "identity":"createMaintenanceWorkOrder",
        "name":"Create maintenance work order",
        "description":"Creates an authorized maintenance work order.",
        "kind":"OPERATION",
        "protocol":{"method":"POST","path":"/maintenance/work-orders"},
        "inputState":"COMPLETE",
        "input":[{"name":"equipmentId","dataType":"string","required":true,
          "cardinality":"1..1","description":"Equipment requiring maintenance.",
          "format":"","sourceGroup":"REQUEST_BODY:application/json",
          "enumValues":[],"nullable":false,"structure":null}],
        "outputState":"COMPLETE",
        "output":[{"name":"201/application/json/workOrderId","dataType":"string",
          "required":true,"cardinality":"1..1","description":"Created work order.",
          "format":"","sourceGroup":"RESPONSE_BODY:201:application/json",
          "enumValues":[],"nullable":false,"structure":null}]
      }] }''');
      await tester.pumpWidget(
        MaterialApp(
          localizationsDelegates: AppLocalizations.localizationsDelegates,
          supportedLocales: AppLocalizations.supportedLocales,
          home: Scaffold(
            body: SingleChildScrollView(
              child: ContractFunctionalView(contract: contract),
            ),
          ),
        ),
      );
      expect(find.text('Create maintenance work order'), findsWidgets);
      expect(find.text('Equipment requiring maintenance.'), findsOneWidget);
      expect(find.text('Request body · application/json'), findsOneWidget);
      expect(
        find.text('Response body · 201 · application/json'),
        findsOneWidget,
      );
      expect(find.text('/maintenance/work-orders'), findsNothing);
      await tester.tap(find.text('Technical references and provenance'));
      await tester.pumpAndSettle();
      expect(find.text('/maintenance/work-orders'), findsOneWidget);
      expect(find.text('Yes'), findsWidgets);
      tester.view.physicalSize = const Size(390, 844);
      tester.view.devicePixelRatio = 1;
      addTearDown(tester.view.resetPhysicalSize);
      addTearDown(tester.view.resetDevicePixelRatio);
      await tester.pumpAndSettle();
      expect(find.text('Required: Yes'), findsWidgets);
      expect(find.byType(DataTable), findsNothing);
      expect(tester.takeException(), isNull);
    },
  );
}
