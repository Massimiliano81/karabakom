// SPDX-License-Identifier: Apache-2.0
import 'package:flutter/material.dart';
import 'studio_theme.dart';

import '../l10n/app_localizations.dart';
import 'contract_functional_models.dart';

class ContractFunctionalView extends StatefulWidget {
  const ContractFunctionalView({
    super.key,
    required this.contract,
    this.contractName,
    this.contractDescription,
  });
  final String? contractName, contractDescription;
  final ContractFunctional contract;

  @override
  State<ContractFunctionalView> createState() => _ContractFunctionalViewState();
}

class _ContractFunctionalViewState extends State<ContractFunctionalView> {
  int selected = 0;

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    if (widget.contract.members.isEmpty) {
      return Text(s.contractMembersUnavailable);
    }
    final members = widget.contract.members;
    if (selected >= members.length) selected = 0;
    final member = members[selected];
    final navigation = Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Text(switch (member.kind) {
          'TOOL' => s.contractTools,
          'SKILL' => s.contractSkills,
          _ => s.contractOperations,
        }, style: Theme.of(context).textTheme.titleMedium),
        const SizedBox(height: 8),
        for (final (index, item) in members.indexed)
          Padding(
            padding: const EdgeInsets.only(bottom: 6),
            child: ListTile(
              selected: index == selected,
              shape: RoundedRectangleBorder(
                borderRadius: BorderRadius.circular(8),
              ),
              title: Text(item.name),
              subtitle: item.description == null
                  ? null
                  : Text(
                      item.description!,
                      maxLines: 2,
                      overflow: TextOverflow.ellipsis,
                    ),
              onTap: () => setState(() => selected = index),
            ),
          ),
      ],
    );
    final details = Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        if (member.name != widget.contractName)
          Text(member.name, style: Theme.of(context).textTheme.titleLarge),
        if (member.description != null &&
            member.description != widget.contractDescription) ...[
          const SizedBox(height: 4),
          SelectableText(member.description!),
        ],
        const SizedBox(height: 14),
        _FieldSection(
          title: s.contractInput,
          state: member.inputState,
          fields: member.input,
        ),
        const SizedBox(height: 12),
        _FieldSection(
          title: s.contractOutput,
          state: member.outputState,
          fields: member.output,
        ),
        if (member.protocol.isNotEmpty) ...[
          const SizedBox(height: 12),
          ExpansionTile(
            title: Text(s.detailTechnicalReferencesAndProvenance),
            children: [
              Wrap(
                spacing: StudioLayout.section,
                runSpacing: 8,
                children: [
                  for (final fact in member.protocol.entries)
                    SizedBox(
                      width: 190,
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            _protocolLabel(s, fact.key),
                            style: Theme.of(context).textTheme.labelMedium,
                          ),
                          SelectableText(fact.value),
                        ],
                      ),
                    ),
                ],
              ),
            ],
          ),
        ],
      ],
    );
    return Card.outlined(
      child: Padding(
        padding: const EdgeInsets.all(StudioLayout.section),
        child: LayoutBuilder(
          builder: (context, size) {
            if (members.length == 1) return details;
            if (size.maxWidth < 760) {
              return Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [navigation, const Divider(height: 24), details],
              );
            }
            return Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                SizedBox(width: 240, child: navigation),
                const SizedBox(width: 20),
                Expanded(child: details),
              ],
            );
          },
        ),
      ),
    );
  }
}

String _protocolLabel(AppLocalizations s, String key) => switch (key) {
  'method' => s.contractMethod,
  'path' => s.contractPath,
  'operationId' => s.contractOperationId,
  'name' => s.contractToolName,
  'advertisedSkillId' => s.contractSkillId,
  'agentVersion' => s.contractAgentVersion,
  'protocolVersion' => s.contractProtocolVersion,
  'interactionMode' => s.contractInteractionMode,
  'transport' => s.contractTransport,
  'defaultInputModes' => s.contractInputModes,
  'defaultOutputModes' => s.contractOutputModes,
  _ => s.contractProtocol,
};

class _FieldSection extends StatelessWidget {
  const _FieldSection({
    required this.title,
    required this.state,
    required this.fields,
  });
  final String title, state;
  final List<ContractField> fields;

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Text(title, style: Theme.of(context).textTheme.titleMedium),
        const SizedBox(height: 6),
        if (fields.isEmpty)
          Text(
            state == 'EMPTY' ? s.contractNoFields : s.contractSchemaUnavailable,
          )
        else ...[
          if (state != 'COMPLETE') Text(s.contractPartialSchema),
          for (final group
              in fields.map((field) => field.sourceGroup).toSet()) ...[
            Padding(
              padding: const EdgeInsets.only(top: 6),
              child: Text(
                _groupLabel(s, group),
                style: Theme.of(context).textTheme.labelLarge,
              ),
            ),
            LayoutBuilder(
              builder: (context, constraints) {
                final groupFields = fields
                    .where((field) => field.sourceGroup == group)
                    .toList();
                if (constraints.maxWidth < 500) {
                  return Column(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      for (final field in groupFields) ...[
                        const Divider(),
                        SelectableText(
                          field.name.split('/').last,
                          style: const TextStyle(fontWeight: FontWeight.w600),
                        ),
                        Text('${s.contractDataType}: ${_type(field)}'),
                        Text(
                          '${s.contractRequired}: ${field.required == null
                              ? s.contractUnknown
                              : field.required!
                              ? s.contractYes
                              : s.contractNo}',
                        ),
                        if (field.cardinality.isNotEmpty)
                          Text(
                            '${s.contractCardinality}: ${field.cardinality}',
                          ),
                        if (field.description != null)
                          SelectableText(field.description!),
                      ],
                    ],
                  );
                }
                return SingleChildScrollView(
                  scrollDirection: Axis.horizontal,
                  child: DataTable(
                    dataRowMaxHeight: double.infinity,
                    columnSpacing: 18,
                    horizontalMargin: 8,
                    columns: [
                      DataColumn(label: Text(s.contractFieldName)),
                      DataColumn(label: Text(s.contractDataType)),
                      DataColumn(label: Text(s.contractRequired)),
                      DataColumn(label: Text(s.contractCardinality)),
                      DataColumn(label: Text(s.detailDescription)),
                    ],
                    rows: [
                      for (final field in groupFields)
                        DataRow(
                          cells: [
                            DataCell(
                              SelectableText(field.name.split('/').last),
                            ),
                            DataCell(Text(_type(field))),
                            DataCell(
                              Text(
                                field.required == null
                                    ? s.contractUnknown
                                    : field.required!
                                    ? s.contractYes
                                    : s.contractNo,
                              ),
                            ),
                            DataCell(
                              Text(
                                field.cardinality.isEmpty
                                    ? s.contractUnknown
                                    : field.cardinality,
                              ),
                            ),
                            DataCell(
                              SizedBox(
                                width: 230,
                                child: SelectableText(field.description ?? ''),
                              ),
                            ),
                          ],
                        ),
                    ],
                  ),
                );
              },
            ),
          ],
          for (final field in fields)
            if (field.structure != null || field.enumValues.isNotEmpty)
              ExpansionTile(
                title: Text(field.name.split('/').last),
                children: [
                  if (field.enumValues.isNotEmpty)
                    ListTile(
                      title: Text(s.contractAllowedValues),
                      subtitle: SelectableText(field.enumValues.join(', ')),
                    ),
                  if (field.structure case final structure?)
                    _NestedSchema(schema: structure, depth: 0),
                ],
              ),
        ],
      ],
    );
  }

  String _type(ContractField field) {
    final base = field.dataType.isEmpty ? '—' : field.dataType;
    final format = field.format == null || field.format!.isEmpty
        ? ''
        : ' (${field.format})';
    return '$base$format${field.nullable ? '?' : ''}';
  }

  String _groupLabel(AppLocalizations s, String group) {
    final parts = group.split(':');
    return switch (parts.first) {
      'PARAMETER' =>
        '${s.contractParameter} · ${parts.length > 1 ? parts[1] : s.contractUnknown}',
      'REQUEST_BODY' =>
        '${s.contractRequestBody} · ${parts.length > 1 ? parts[1] : s.contractUnknown}',
      'RESPONSE_BODY' =>
        '${s.contractResponseBody} · ${parts.length > 2 ? '${parts[1]} · ${parts[2]}' : s.contractUnknown}',
      _ => s.contractDeclaredSchema,
    };
  }
}

class _NestedSchema extends StatelessWidget {
  const _NestedSchema({required this.schema, required this.depth});
  final Map<String, dynamic> schema;
  final int depth;

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    if (depth >= 8) return Text(s.contractSchemaUnavailable);
    final values = schema['enum'];
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        if (schema['format'] != null)
          Text('${s.contractFormat} · ${schema['format']}'),
        if (schema['nullable'] is bool)
          Text(
            '${s.contractNullable} · ${schema['nullable'] == true ? s.contractYes : s.contractNo}',
          ),
        if (values is List && values.isNotEmpty)
          SelectableText('${s.contractAllowedValues} · ${values.join(', ')}'),
        _children(s),
      ],
    );
  }

  Widget _children(AppLocalizations s) {
    final items = schema['items'];
    if (items is Map) {
      return Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Text('${s.contractItems} · ${items['type'] ?? s.contractUnknown}'),
          _NestedSchema(
            schema: Map<String, dynamic>.from(items),
            depth: depth + 1,
          ),
        ],
      );
    }
    final properties = schema['properties'];
    if (properties is! Map || properties.isEmpty) {
      return const SizedBox.shrink();
    }
    final required = (schema['required'] as List?)?.whereType<String>().toSet();
    return Padding(
      padding: const EdgeInsetsDirectional.only(start: 16, end: 8, bottom: 8),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          for (final entry in properties.entries)
            if (entry.value is Map)
              Builder(
                builder: (context) {
                  final child = Map<String, dynamic>.from(entry.value as Map);
                  final name = entry.key.toString();
                  final type = child['type']?.toString() ?? s.contractUnknown;
                  final description = child['description']?.toString();
                  return ExpansionTile(
                    title: Text(
                      '$name · $type · ${required == null
                          ? s.contractUnknown
                          : required.contains(name)
                          ? s.contractRequired
                          : s.contractNo}',
                    ),
                    subtitle: description == null ? null : Text(description),
                    children: [_NestedSchema(schema: child, depth: depth + 1)],
                  );
                },
              ),
        ],
      ),
    );
  }
}
