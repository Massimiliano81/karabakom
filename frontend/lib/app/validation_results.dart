// SPDX-License-Identifier: Apache-2.0
import 'package:flutter/material.dart';
import '../l10n/app_localizations.dart';
import 'studio_theme.dart';

/// Only a declared direction or an operation's request path establishes input.
String mappingDirection(
  AppLocalizations s,
  String? category,
  List<String> path,
) => switch (category) {
  'CAPABILITY' => s.detailCapabilityAssociation,
  'INPUT' => s.contractInput,
  'OUTPUT' => s.contractOutput,
  'PARAMETER'
      when path.length > 3 &&
          path.first == 'operations' &&
          const {
            'requestBody',
            'inputSchema',
            'parameters',
          }.contains(path[2]) =>
    s.contractInput,
  'PARAMETER' => s.uxParameter,
  _ => s.contractUnknown,
};

/// Historical checks are independent of the host's current publication evidence.
class ValidationResults extends StatelessWidget {
  const ValidationResults(
    this.checks, {
    super.key,
    required this.publication,
    this.review,
  });

  final Map<String, dynamic> checks;
  final String publication;
  final (String, VoidCallback)? review;

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    final theme = Theme.of(context).textTheme;
    final labels = {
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
    };
    final failed = labels.keys.where((key) => checks[key] == 'FAILED').toList();
    final warning = labels.keys.any((key) => checks[key] == 'WARNING');
    final initial = failed.isNotEmpty
        ? s.uxAttention
        : warning
        ? s.triageWarning
        : switch (checks['qualification']) {
            'PASSED' => s.uxQualified,
            'NOT_EXECUTED' => s.triageSkipped,
            'NOT_APPLICABLE' => s.triageNA,
            _ => s.uxUnknownAssessment,
          };

    Widget fact(String label, String value) => Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(label, style: theme.labelMedium),
        Text(value, style: theme.titleSmall),
      ],
    );

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        const SizedBox(height: StudioLayout.gap),
        Container(
          padding: const EdgeInsets.all(StudioLayout.section),
          decoration: BoxDecoration(
            color: failed.isNotEmpty || warning
                ? const Color(0xfffff6e5)
                : const Color(0xffedf6f6),
            borderRadius: BorderRadius.circular(8),
          ),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Wrap(
                spacing: 32,
                runSpacing: 8,
                children: [
                  fact(s.uxInitial, initial),
                  fact(s.uxPublication, publication),
                ],
              ),
              const SizedBox(height: StudioLayout.gap),
              Text(s.triageSnapshot),
              if (failed.contains('matching'))
                Text(
                  checks['coverage'] == 'PASSED'
                      ? s.uxAssessedUnmatched
                      : s.uxMatchProblem,
                )
              else if (failed.contains('contract'))
                Text(s.uxContractIssue)
              else if (failed.contains('coverage'))
                Text(s.triageCoverageFailed),
              if (review case final action?)
                TextButton.icon(
                  onPressed: action.$2,
                  icon: const Icon(Icons.arrow_forward, size: 18),
                  label: Text(action.$1),
                ),
            ],
          ),
        ),
        for (final entry in labels.entries) ...[
          _Check(entry.value, checks[entry.key]),
          const Divider(height: 1),
        ],
      ],
    );
  }
}

class _Check extends StatelessWidget {
  const _Check(this.label, this.outcome);
  final String label;
  final Object? outcome;

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    final (result, color) = switch (outcome) {
      'PASSED' => (s.triagePass, Colors.teal.shade800),
      'FAILED' => (s.triageFail, Colors.red.shade800),
      'WARNING' => (s.triageWarning, Colors.brown.shade800),
      'NOT_EXECUTED' => (s.triageSkipped, Colors.blueGrey.shade800),
      'NOT_APPLICABLE' => (s.triageNA, Colors.blueGrey.shade800),
      _ => (s.triageUnknown, Colors.blueGrey.shade800),
    };
    final value = Text(
      result,
      style: TextStyle(color: color, fontWeight: FontWeight.w600),
    );
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: StudioLayout.gap),
      child: LayoutBuilder(
        builder: (context, box) =>
            box.maxWidth < MediaQuery.textScalerOf(context).scale(360)
            ? Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [Text(label), value],
              )
            : Row(
                children: [
                  Expanded(flex: 3, child: Text(label)),
                  const SizedBox(width: 8),
                  Expanded(flex: 2, child: value),
                ],
              ),
      ),
    );
  }
}
