// SPDX-License-Identifier: Apache-2.0
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:karabakom_studio/app/studio_app.dart';

void main() {
  testWidgets(
    'foundation starts with English text and Material 3 light theme',
    (tester) async {
      await tester.pumpWidget(const StudioApp());
      await tester.pumpAndSettle();

      expect(find.text('Karabakom Studio'), findsOneWidget);
      final app = tester.widget<MaterialApp>(find.byType(MaterialApp));
      expect(app.supportedLocales, const [Locale('en')]);
      expect(app.theme!.useMaterial3, isTrue);
      expect(app.theme!.brightness, Brightness.light);
    },
  );
}
