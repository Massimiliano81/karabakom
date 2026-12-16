// SPDX-License-Identifier: Apache-2.0
import 'dart:convert';

class ContractFunctional {
  const ContractFunctional(this.members);
  final List<ContractMember> members;

  factory ContractFunctional.parse(String body) {
    final json = jsonDecode(body) as Map<String, dynamic>;
    return ContractFunctional([
      for (final item in json['members'] as List)
        ContractMember.parse(item as Map<String, dynamic>),
    ]);
  }
}

class ContractMember {
  const ContractMember(
    this.identity,
    this.name,
    this.description,
    this.kind,
    this.protocol,
    this.inputState,
    this.input,
    this.outputState,
    this.output,
  );

  final String identity, name, kind, inputState, outputState;
  final String? description;
  final Map<String, String> protocol;
  final List<ContractField> input, output;

  factory ContractMember.parse(Map<String, dynamic> json) => ContractMember(
    json['identity'] as String,
    json['name'] as String,
    json['description'] as String?,
    json['kind'] as String,
    Map<String, String>.from(json['protocol'] as Map),
    json['inputState'] as String,
    [
      for (final field in json['input'] as List)
        ContractField.parse(field as Map<String, dynamic>),
    ],
    json['outputState'] as String,
    [
      for (final field in json['output'] as List)
        ContractField.parse(field as Map<String, dynamic>),
    ],
  );
}

class ContractField {
  const ContractField(
    this.name,
    this.dataType,
    this.required,
    this.cardinality,
    this.description,
    this.format,
    this.sourceGroup,
    this.enumValues,
    this.nullable,
    this.structure,
  );

  final String name, dataType, cardinality, sourceGroup;
  final bool? required;
  final String? description, format;
  final List<String> enumValues;
  final bool nullable;
  final Map<String, dynamic>? structure;

  factory ContractField.parse(Map<String, dynamic> json) => ContractField(
    json['name'] as String,
    json['dataType'] as String,
    json['required'] as bool?,
    json['cardinality'] as String,
    json['description'] as String?,
    json['format'] as String?,
    json['sourceGroup'] as String,
    List<String>.from(json['enumValues'] as List),
    json['nullable'] as bool,
    json['structure'] == null
        ? null
        : jsonDecode(json['structure'] as String) as Map<String, dynamic>,
  );
}
