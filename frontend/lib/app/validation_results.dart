// SPDX-License-Identifier: Apache-2.0
import 'package:flutter/material.dart';
import 'studio_theme.dart';
import '../l10n/app_localizations.dart';

/// Missing outcomes stay unknown, even when the overall qualification succeeded.
class ValidationResults extends StatelessWidget {
  const ValidationResults(this.checks, {super.key});
  final Map<String, dynamic> checks;

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        const SizedBox(height: 12),
        Text(s.triageSnapshot),
        for (final entry in {
          'admission': s.triageAdmission,
          'contract': s.triageContract,
          'schema': s.triageSchemaCheck,
          'coverage': s.triageCoverage,
          'matching': s.triageMatch,
          'identity': s.triageUnique,
          'graph': s.triageValidation,
          'shacl': s.triageShacl,
          'dependencies': s.triageDependencies,

          'qualification': s.validationQualification,
        }.entries)
          Padding(
            padding: const EdgeInsets.symmetric(vertical: StudioLayout.small),
            child: Row(
              children: [
                Expanded(child: Text(entry.value)),
                Flexible(
                  child: Text(
                    switch (checks[entry.key]) {
                      'PASSED' => s.triagePass,
                      'FAILED' => s.triageFail,
                      'WARNING' => s.triageWarning,
                      'NOT_EXECUTED' => s.triageSkipped,
                      'NOT_APPLICABLE' => s.triageNA,
                      _ => s.triageUnknown,
                    },
                    style: TextStyle(
                      color: checks[entry.key] == 'FAILED'
                          ? Colors.red.shade800
                          : null,
                    ),
                  ),
                ),
              ],
            ),
          ),
      ],
    );
  }
}
