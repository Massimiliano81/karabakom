// SPDX-License-Identifier: Apache-2.0
import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';

/// Web Roboto lacks the narrow no-break space used by English AM/PM.
String studioTimeText(String formatted) =>
    kIsWeb ? formatted.replaceAll('\u202f', '\u00a0') : formatted;

final ThemeData studioLightTheme = ThemeData(
  useMaterial3: true,
  colorScheme: ColorScheme.fromSeed(seedColor: const Color(0xFF245A5A)),
  visualDensity: VisualDensity.standard,
);

// Authenticated screens share this scale. Login keeps its approved theme.
abstract final class StudioLayout {
  static const small = 4.0;
  static const gap = 8.0;
  static const section = 12.0;
  static const margin = 16.0;
  static const large = 24.0;
  static const sidebar = 216.0;
  static const row = 40.0;
  static const heading = 36.0;
  static const toolbar = 44.0;
  static const header = Color(0xFF0B3442);
  static const avatar = Color(0xFFD9F0F2);
  static const headerLabel = TextStyle(
    color: Colors.white,
    fontSize: 14,
    fontWeight: FontWeight.w500,
  );
  static const brand = TextStyle(
    color: Colors.white,
    fontSize: 20,
    fontWeight: FontWeight.w700,
  );
  static const separator = SizedBox(
    width: large,
    height: large,
    child: VerticalDivider(color: Colors.white38, thickness: 1),
  );

  static bool desktop(BuildContext context) =>
      MediaQuery.sizeOf(context).width >= 700 &&
      !{
        TargetPlatform.android,
        TargetPlatform.iOS,
        TargetPlatform.fuchsia,
      }.contains(defaultTargetPlatform);

  static double tabHeight(BuildContext context) {
    final minimum = desktop(context) ? heading : kMinInteractiveDimension;
    return (MediaQuery.textScalerOf(context).scale(14) * 1.5 + gap).clamp(
      minimum,
      double.infinity,
    );
  }
}

ThemeData studioCompactTheme(ThemeData base) => base.copyWith(
  visualDensity: VisualDensity.compact,
  materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
  textTheme: base.textTheme.copyWith(
    headlineMedium: base.textTheme.headlineSmall,
  ),
  appBarTheme: const AppBarThemeData(toolbarHeight: StudioLayout.toolbar),
  inputDecorationTheme: const InputDecorationThemeData(
    isDense: true,
    contentPadding: EdgeInsets.symmetric(
      horizontal: StudioLayout.section,
      vertical: StudioLayout.section,
    ),
    prefixIconConstraints: BoxConstraints(minWidth: StudioLayout.row),
    suffixIconConstraints: BoxConstraints(minWidth: StudioLayout.row),
  ),
  listTileTheme: ListTileThemeData(
    minTileHeight: StudioLayout.row,
    minLeadingWidth: StudioLayout.large,
    horizontalTitleGap: StudioLayout.section,
    contentPadding: const EdgeInsets.symmetric(horizontal: StudioLayout.gap),
    titleTextStyle: base.textTheme.bodyMedium,
  ),
  dataTableTheme: const DataTableThemeData(
    headingRowHeight: StudioLayout.heading,
    dataRowMinHeight: StudioLayout.row,
    horizontalMargin: StudioLayout.section,
    columnSpacing: StudioLayout.margin,
  ),
  dialogTheme: const DialogThemeData(
    actionsPadding: EdgeInsets.all(StudioLayout.section),
  ),
);
