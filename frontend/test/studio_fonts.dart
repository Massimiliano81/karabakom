// SPDX-License-Identifier: Apache-2.0
import 'dart:io';

import 'package:flutter/services.dart';

/// Use the SDK's fixed Roboto asset for the requested platform font aliases.
Future<void> loadStudioFonts(List<String> aliases) async {
  var sdk = File(Platform.resolvedExecutable).parent;
  const relative = 'bin/cache/artifacts/material_fonts';
  while (!Directory('${sdk.path}/$relative').existsSync()) {
    if (sdk.path == sdk.parent.path) {
      throw StateError('Flutter SDK material fonts unavailable');
    }
    sdk = sdk.parent;
  }
  final assets = {
    for (final asset in Directory('${sdk.path}/$relative').listSync().whereType<File>())
      asset.uri.pathSegments.last.toLowerCase(): asset,
  };
  for (final (family, file) in [
    for (final alias in aliases) (alias, 'roboto-regular.ttf'),
    ('MaterialIcons', 'materialicons-regular.otf'),
  ]) {
    final loader = FontLoader(family);
    loader.addFont(
      assets[file]!.readAsBytes().then((bytes) => bytes.buffer.asByteData()),
    );
    await loader.load();
  }
}
