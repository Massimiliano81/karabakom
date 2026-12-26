// SPDX-License-Identifier: Apache-2.0
import 'dart:convert';
import 'package:intl/intl.dart';

import 'package:flutter/material.dart';
import 'studio_theme.dart';
import 'registry_resource_picker.dart';
import '../auth/auth_service.dart';
import '../l10n/app_localizations.dart';

/// Administrative projection and versioned edits for the qualified user API.
class UsersRolesScreen extends StatefulWidget {
  const UsersRolesScreen({super.key, required this.authenticationService});
  final AuthenticationService authenticationService;

  @override
  State<UsersRolesScreen> createState() => UsersRolesScreenState();
}

class UsersRolesScreenState extends State<UsersRolesScreen> {
  static const _limit = 20;
  final search = TextEditingController();
  final resources = List.generate(3, (_) => TextEditingController());
  List<Map<String, dynamic>> users = [], catalog = [];
  Map<String, dynamic>? selected;
  Map<String, dynamic>? conflicted;
  Set<String> roles = {};
  String? state, error, notice;
  int offset = 0, total = 0, epoch = 0, selectionEpoch = 0;
  bool loading = true, saving = false, dirty = false, roleTab = false;

  @override
  void initState() {
    super.initState();
    widget.authenticationService.addListener(_sessionChanged);
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (mounted) _initial();
    });
  }

  void _sessionChanged() {
    if (!widget.authenticationService.administrator) {
      epoch++;
      selectionEpoch++;
      users = [];
      selected = null;
      catalog = [];
      roles = {};
      for (final field in resources) {
        field.clear();
      }
    }
  }

  List<String> _strings(Object? value) =>
      (value as List<dynamic>? ?? []).whereType<String>().toList();
  String _value(Map<String, dynamic> item, String key, AppLocalizations s) {
    final value = item[key];
    return value is String && value.isNotEmpty ? value : s.usersUnavailable;
  }

  String _lastLogin(Map<String, dynamic> item, AppLocalizations s) {
    final raw = _value(item, 'lastLoginAt', s);
    final local = DateTime.tryParse(raw)?.toLocal();
    if (local == null) return raw;
    return studioTimeText(DateFormat.yMd(s.localeName).add_jm().format(local));
  }

  String _name(Map<String, dynamic> user, AppLocalizations s) {
    if (user['kind'] == 'LOCAL_ADMINISTRATOR') return s.localAdministrator;
    final name = user['displayName'];
    return name is String && name.isNotEmpty
        ? name
        : _value(user, 'subject', s);
  }

  String _role(String id, AppLocalizations s) => switch (id) {
    'ALL' => s.usersRoleAll,
    'REGISTRY_OPERATOR' => s.usersRoleRegistryOperator,
    'SEMANTIC_STEWARD' => s.usersRoleSemanticSteward,
    'SEMANTIC_REVIEWER' => s.usersRoleSemanticReviewer,
    'SEMANTIC_CONSUMER' => s.usersRoleSemanticConsumer,
    'AUDITOR' => s.usersRoleAuditor,
    _ => id,
  };
  String _description(String id, AppLocalizations s) => switch (id) {
    'ALL' => s.usersAllExplanation,
    'REGISTRY_OPERATOR' => s.usersRegistryOperatorDescription,
    'SEMANTIC_STEWARD' => s.usersStewardDescription,
    'SEMANTIC_REVIEWER' => s.usersReviewerDescription,
    'SEMANTIC_CONSUMER' => s.usersConsumerDescription,
    'AUDITOR' => s.usersAuditorDescription,
    _ => s.usersUnavailable,
  };

  Future<Map<String, dynamic>> _request(
    String method,
    String path, [
    Map<String, dynamic>? body,
  ]) async {
    final response = await widget.authenticationService.administratorRequest(
      method,
      path,
      body,
    );
    if (response.statusCode != 200) throw _UsersFailure(response.statusCode);
    try {
      return jsonDecode(response.body) as Map<String, dynamic>;
    } catch (_) {
      throw const _UsersFailure(0);
    }
  }

  Future<void> _initial() async {
    final current = ++epoch;
    try {
      final result = await _request('GET', '/api/v1/admin/roles');
      if (!mounted || current != epoch) return;
      catalog = (result['roles'] as List<dynamic>? ?? [])
          .whereType<Map<String, dynamic>>()
          .toList();
      await _load();
    } catch (e) {
      if (mounted && current == epoch) {
        setState(() {
          loading = false;
          error = _message(e);
        });
      }
    }
  }

  String _message(Object failure) {
    final s = AppLocalizations.of(context)!;
    if (failure is AuthenticationException) {
      return failure.reason == AuthFailure.expired
          ? s.sessionExpired
          : s.usersRequestFailed;
    }
    final code = failure is _UsersFailure ? failure.code : 0;
    return switch (code) {
      400 => s.usersInvalidAssignment,
      403 => s.usersDenied,
      404 => s.usersMissing,
      409 => s.usersConflict,
      503 => s.usersUnavailableService,
      _ => s.usersRequestFailed,
    };
  }

  Future<void> _load({bool invalidateSelection = true}) async {
    final current = ++epoch;
    if (invalidateSelection) {
      selectionEpoch++;
      selected = null;
      conflicted = null;
      dirty = false;
    }
    setState(() {
      loading = true;
      error = null;
      notice = null;
    });
    final params = <String, String>{'offset': '$offset', 'limit': '$_limit'};
    if (search.text.trim().isNotEmpty) params['search'] = search.text.trim();
    if (state != null) params['state'] = state!;
    try {
      final result = await _request(
        'GET',
        '/api/v1/admin/users?${Uri(queryParameters: params).query}',
      );
      if (!mounted || current != epoch) return;
      setState(() {
        users = (result['users'] as List<dynamic>? ?? [])
            .whereType<Map<String, dynamic>>()
            .toList();
        total = result['total'] as int? ?? 0;
        loading = false;
      });
    } catch (e) {
      if (mounted && current == epoch) {
        setState(() {
          loading = false;
          error = _message(e);
        });
      }
    }
  }

  Future<bool> canLeave() async {
    if (saving) return false;
    if (!dirty) return true;
    final s = AppLocalizations.of(context)!;
    return await showDialog<bool>(
          context: context,
          builder: (context) => AlertDialog(
            title: Text(s.usersDiscardTitle),
            content: Text(s.usersDiscardPrompt),
            actions: [
              TextButton(
                onPressed: () => Navigator.pop(context, false),
                child: Text(s.idpCancel),
              ),
              FilledButton(
                onPressed: () => Navigator.pop(context, true),
                child: Text(s.usersDiscard),
              ),
            ],
          ),
        ) ??
        false;
  }

  Future<void> _select(Map<String, dynamic> user) async {
    if (!await canLeave()) return;
    final current = ++selectionEpoch;
    setState(() {
      selected = null;
      error = null;
      dirty = false;
    });
    try {
      final detail = await _request('GET', '/api/v1/admin/users/${user['id']}');
      if (!mounted || current != selectionEpoch) return;
      setState(() => _apply(detail));
    } catch (e) {
      if (mounted && current == selectionEpoch) {
        setState(() => error = _message(e));
      }
    }
  }

  void _apply(Map<String, dynamic> detail) {
    selected = detail;
    conflicted = null;
    roles = _strings(detail['roles']).toSet();
    resources[0].text = _strings(detail['discoveryResources']).join('\n');
    resources[1].text = const JsonEncoder.withIndent(
      '  ',
    ).convert(detail['reviewRevisions'] ?? <String, dynamic>{});
    resources[2].text = _strings(detail['mappingReviewRevisions']).join('\n');
    dirty = false;
    error = null;
  }

  String _count(int index, AppLocalizations s) {
    try {
      final entries = exactResources(resources[index].text);
      return '${s.grantCount} · ${entries.length}';
    } on FormatException {
      return s.usersInvalidResources;
    }
  }

  bool _validJurisdiction(String key, Object? value) {
    if (value is! Map<String, dynamic> || value['revision'] != key) {
      return false;
    }
    final urn = RegExp(r'^urn:[A-Za-z0-9:_-]{1,508}$');
    for (final field in [
      'mapping',
      'revision',
      'source',
      'target',
      'context',
      'policy',
    ]) {
      if (value[field] is! String || !urn.hasMatch(value[field] as String)) {
        return false;
      }
    }
    if (value['owner'] is! String ||
        !RegExp(r'^[A-Za-z0-9_-]{1,128}$').hasMatch(value['owner'] as String)) {
      return false;
    }
    for (final field in ['sourceRole', 'targetRole']) {
      if (value[field] is! String ||
          (value[field] != 'absent' && !urn.hasMatch(value[field] as String))) {
        return false;
      }
    }
    final dependencies = value['dependencies'];
    return dependencies is List<dynamic> &&
        dependencies.length <= 64 &&
        dependencies.every((item) => item is String && urn.hasMatch(item)) &&
        dependencies.toSet().length == dependencies.length;
  }

  Future<void> _save([Map<String, dynamic>? action]) async {
    final detail = selected;
    if (detail == null || saving || conflicted != null) return;
    final body = <String, dynamic>{'version': detail['version']};
    if (action != null) {
      body.addAll(action);
    } else {
      final newRoles = roles.toList()..sort();
      if (newRoles.join('|') != (_strings(detail['roles'])..sort()).join('|')) {
        body['roles'] = newRoles;
      }
      try {
        for (final pair in <(int, String)>[
          (0, 'discoveryResources'),
          (2, 'mappingReviewRevisions'),
        ]) {
          final values = exactResources(resources[pair.$1].text);
          if (values.join('|') !=
              (_strings(detail[pair.$2])..sort()).join('|')) {
            body[pair.$2] = values;
          }
        }
        final revisions = jsonDecode(resources[1].text);
        if (revisions is! Map<String, dynamic> ||
            revisions.keys.any(
              (key) => !RegExp(r'^urn:[A-Za-z0-9:_-]{1,508}$').hasMatch(key),
            ) ||
            revisions.entries.any(
              (entry) => !_validJurisdiction(entry.key, entry.value),
            )) {
          throw const _UsersFailure(400);
        }
        if (jsonEncode(revisions) !=
            jsonEncode(detail['reviewRevisions'] ?? {})) {
          body['reviewRevisions'] = revisions;
        }
      } catch (_) {
        setState(
          () => error = AppLocalizations.of(context)!.usersInvalidResources,
        );
        return;
      }
    }
    if (body.length == 1) {
      setState(() => _apply(detail));
      return;
    }
    final current = ++selectionEpoch;
    var verifying = false;
    setState(() {
      saving = true;
      error = null;
      notice = null;
    });
    try {
      final committed = await _request(
        'PATCH',
        '/api/v1/admin/users/${detail['id']}',
        body,
      );
      if (!mounted || current != selectionEpoch) return;
      final changedSets = ['roles', 'discoveryResources',
        'mappingReviewRevisions'].where(body.containsKey).toList();
      var verified = committed;
      if (changedSets.isNotEmpty) {
        verifying = true;
        verified = await _request('GET', '/api/v1/admin/users/${detail['id']}');
        if (!mounted || current != selectionEpoch) return;
        if (verified['id'] != detail['id'] || verified['version'] != committed['version'] ||
            changedSets.any((key) => !sameAssignment(body[key], verified[key]))) {
          throw const FormatException();
        }
        verifying = false;
      }
      setState(() {
        _apply(verified);
        notice = AppLocalizations.of(context)!.usersSaved;
      });
      await _load(invalidateSelection: false);
      if (mounted && current == selectionEpoch && error == null) {
        setState(() => notice = AppLocalizations.of(context)!.usersSaved);
      }
    } catch (e) {
      if (mounted && current == selectionEpoch && verifying) {
        setState(() {
          error = AppLocalizations.of(context)!.grantVerify;
          notice = null;
        });
        return;
      }
      if (!mounted || current != selectionEpoch) return;
      setState(() => error = _message(e));
      if (e is _UsersFailure && e.code == 409) {
        try {
          final latest = await _request(
            'GET',
            '/api/v1/admin/users/${detail['id']}',
          );
          if (mounted && current == selectionEpoch) {
            setState(() {
              conflicted = latest;
              error = AppLocalizations.of(context)!.usersConflict;
            });
          }
        } catch (_) {
          /* Keep the conflict message and unsaved draft. */
        }
      }
    } finally {
      if (mounted) setState(() => saving = false);
    }
  }

  Future<void> _confirm(
    String title,
    String prompt,
    Map<String, dynamic> action,
  ) async {
    final s = AppLocalizations.of(context)!;
    if (!await canLeave()) return;
    if (!mounted) return;
    final accepted = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text(title),
        content: Text(prompt),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: Text(s.idpCancel),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: Text(s.usersConfirm),
          ),
        ],
      ),
    );
    if (accepted == true) await _save(action);
  }

  Widget _badge(String label, Color color) => Container(
    padding: const EdgeInsets.symmetric(
      horizontal: StudioLayout.gap,
      vertical: StudioLayout.small,
    ),
    decoration: BoxDecoration(
      color: color.withValues(alpha: .13),
      borderRadius: BorderRadius.circular(12),
    ),
    child: Text(
      label,
      style: TextStyle(color: color, fontWeight: FontWeight.w600),
    ),
  );

  Widget _status(String? value, AppLocalizations s) => switch (value) {
    'ACTIVE' => _badge(s.usersActive, const Color(0xFF176B36)),
    'PENDING' => _badge(s.usersPending, const Color(0xFF875900)),
    'DISABLED' => _badge(s.usersDisabled, const Color(0xFF646C76)),
    'LOCAL_ADMINISTRATOR' => _badge(s.usersProtected, const Color(0xFF006D75)),
    _ => Text(s.usersUnavailable),
  };

  Widget _responsiveTable({
    required DataTable table,
    required double minWidth,
  }) => LayoutBuilder(
    builder: (context, constraints) => SingleChildScrollView(
      scrollDirection: Axis.horizontal,
      child: ConstrainedBox(
        constraints: BoxConstraints(
          minWidth: constraints.maxWidth > minWidth
              ? constraints.maxWidth
              : minWidth,
        ),
        child: table,
      ),
    ),
  );

  static const _usersTableWidth = 850.0;

  Widget _list(AppLocalizations s) => LayoutBuilder(
    builder: (context, constraints) => Card(
      child: Padding(
        padding: const EdgeInsets.all(StudioLayout.section),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Wrap(
              spacing: StudioLayout.margin,
              runSpacing: 8,
              crossAxisAlignment: WrapCrossAlignment.center,
              children: [
                SizedBox(
                  width: 280,
                  child: TextField(
                    controller: search,
                    maxLength: 160,
                    decoration: InputDecoration(
                      labelText: s.usersSearch,
                      prefixIcon: const Icon(Icons.search),
                      counterText: '',
                    ),
                    onSubmitted: (_) async {
                      if (await canLeave()) {
                        offset = 0;
                        _load();
                      }
                    },
                  ),
                ),
                DropdownButton<String?>(
                  value: state,
                  hint: Text(s.usersAllStates),
                  items:
                      [
                            null,
                            'PENDING',
                            'ACTIVE',
                            'DISABLED',
                            'LOCAL_ADMINISTRATOR',
                          ]
                          .map(
                            (value) => DropdownMenuItem(
                              value: value,
                              child: Text(
                                value == null
                                    ? s.usersAllStates
                                    : switch (value) {
                                        'PENDING' => s.usersPending,
                                        'ACTIVE' => s.usersActive,
                                        'DISABLED' => s.usersDisabled,
                                        _ => s.localAdministrator,
                                      },
                              ),
                            ),
                          )
                          .toList(),
                  onChanged: (value) async {
                    if (await canLeave()) {
                      setState(() {
                        state = value;
                        offset = 0;
                      });
                      _load();
                    }
                  },
                ),
                IconButton(
                  tooltip: s.usersRefresh,
                  onPressed: () async {
                    if (await canLeave()) _load();
                  },
                  icon: const Icon(Icons.refresh),
                ),
                Text(s.usersTotal('$total')),
              ],
            ),
            const SizedBox(height: StudioLayout.section),
            if (loading) const LinearProgressIndicator(),
            if (!loading && users.isEmpty)
              Padding(
                padding: const EdgeInsets.all(StudioLayout.section),
                child: Text(
                  search.text.isNotEmpty || state != null
                      ? s.usersNoResults
                      : s.usersEmpty,
                ),
              ),
            if (users.isNotEmpty &&
                constraints.maxWidth <
                    _usersTableWidth + StudioLayout.margin * 2)
              Column(
                children: users
                    .map(
                      (user) => ListTile(
                        selected: selected?['id'] == user['id'],
                        selectedTileColor: const Color(0xFFD9F0F2),
                        title: Text(_name(user, s)),
                        subtitle: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text(_value(user, 'email', s)),
                            const SizedBox(height: 4),
                            Wrap(
                              spacing: 4,
                              runSpacing: 4,
                              children: [
                                ..._strings(user['roles']).map(
                                  (id) => _badge(
                                    _role(id, s),
                                    const Color(0xFF006D75),
                                  ),
                                ),
                                _status(user['state'] as String?, s),
                              ],
                            ),
                            const SizedBox(height: 4),
                            Text(
                              '${s.usersLastLogin}: ${_lastLogin(user, s)}',
                            ),
                          ],
                        ),
                        onTap: () => _select(user),
                      ),
                    )
                    .toList(),
              )
            else if (users.isNotEmpty)
              _responsiveTable(
                minWidth: _usersTableWidth,
                table: DataTable(
                  showCheckboxColumn: false,
                  columnSpacing: 14,
                  horizontalMargin: 8,
                  dataRowMaxHeight: double.infinity,
                  columns: [
                    s.usersUser,
                    s.usersEmail,
                    s.usersRoles,
                    s.usersStatus,
                    s.usersLastLogin,
                    s.usersActions,
                  ].map((label) => DataColumn(label: Text(label))).toList(),
                  rows: users
                      .map(
                        (user) => DataRow(
                          selected: selected?['id'] == user['id'],
                          onSelectChanged: (_) => _select(user),
                          cells: [
                            DataCell(Text(_name(user, s))),
                            DataCell(
                              Text(
                                _value(user, 'email', s),
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                              ),
                            ),
                            DataCell(
                              Wrap(
                                spacing: 4,
                                runSpacing: 4,
                                children: _strings(user['roles'])
                                    .map(
                                      (id) => _badge(
                                        _role(id, s),
                                        const Color(0xFF006D75),
                                      ),
                                    )
                                    .toList(),
                              ),
                            ),
                            DataCell(_status(user['state'] as String?, s)),
                            DataCell(
                              Text(
                                _lastLogin(user, s),
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                              ),
                            ),
                            DataCell(
                              IconButton(
                                tooltip: s.usersOpenDetails,
                                icon: const Icon(Icons.open_in_new),
                                onPressed: () => _select(user),
                              ),
                            ),
                          ],
                        ),
                      )
                      .toList(),
                ),
              ),
            Row(
              mainAxisAlignment: MainAxisAlignment.end,
              children: [
                Text(
                  '${offset + (users.isEmpty ? 0 : 1)}–${offset + users.length} / $total',
                ),
                IconButton(
                  tooltip: s.usersPrevious,
                  onPressed: offset == 0
                      ? null
                      : () async {
                          if (await canLeave()) {
                            offset -= _limit;
                            _load();
                          }
                        },
                  icon: const Icon(Icons.chevron_left),
                ),
                IconButton(
                  tooltip: s.usersNext,
                  onPressed: offset + _limit >= total || offset + _limit > 10000
                      ? null
                      : () async {
                          if (await canLeave()) {
                            offset += _limit;
                            _load();
                          }
                        },
                  icon: const Icon(Icons.chevron_right),
                ),
              ],
            ),
          ],
        ),
      ),
    ),
  );

  Widget _detail(AppLocalizations s) {
    final user = selected;
    if (user == null) {
      return Card(
        child: Padding(
          padding: const EdgeInsets.all(StudioLayout.section),
          child: Text(s.usersSelect),
        ),
      );
    }
    final admin = user['kind'] == 'LOCAL_ADMINISTRATOR';
    final operations = <String>{
      ..._strings(user['directCompatibilityPermissions']),
      for (final role in catalog)
        if (roles.contains(role['id'])) ..._strings(role['permissions']),
    }.toList()..sort();
    Widget line(String label, String key) => Padding(
      padding: const EdgeInsets.symmetric(vertical: 4),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          SizedBox(
            width: 110,
            child: Text(
              label,
              style: const TextStyle(fontWeight: FontWeight.w600),
            ),
          ),
          Expanded(child: SelectableText(_value(user, key, s))),
        ],
      ),
    );
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(StudioLayout.section),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Align(
              alignment: Alignment.centerRight,
              child: IconButton(
                tooltip: s.usersCloseDetails,
                onPressed: () async {
                  if (await canLeave() && mounted) {
                    setState(() => selected = null);
                  }
                },
                icon: const Icon(Icons.close),
              ),
            ),
            Wrap(
              spacing: 12,
              runSpacing: 8,
              crossAxisAlignment: WrapCrossAlignment.center,
              children: [
                Text(
                  _name(user, s),
                  style: Theme.of(context).textTheme.titleLarge,
                ),
                _status(user['state'] as String?, s),
              ],
            ),
            const SizedBox(height: 8),
            Text(admin ? s.usersInstallationOwned : _value(user, 'email', s)),
            const Divider(height: 28),
            if (admin) ...[
              _badge(s.usersRoleAll, const Color(0xFF006D75)),
              const SizedBox(height: 12),
              Text(s.usersAllExplanation),
            ] else ...[
              Text(
                s.usersAssignRoles,
                style: Theme.of(context).textTheme.titleMedium,
              ),
              Text(s.usersRolesHint),
              ExpansionTile(
                title: Text('${s.grantPreview} · ${operations.length}'),
                expandedCrossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(s.grantHint),
                  Text(s.grantScope),
                  SelectableText(operations.isEmpty ? s.grantNone : operations.join(' · ')),
                ],
              ),
              ...catalog.where((role) => role['assignable'] == true).map((
                role,
              ) {
                final id = role['id'] as String;
                return CheckboxListTile(
                  dense: true,
                  contentPadding: EdgeInsets.zero,
                  title: Text(_role(id, s)),
                  subtitle: Text(_description(id, s)),
                  value: roles.contains(id),
                  onChanged: saving ? null : (value) => setState(() {
                    notice = null;
                    value == true ? roles.add(id) : roles.remove(id);
                    dirty = true;
                  }),
                );
              }),
              ExpansionTile(
                title: Text(s.usersResourceAccess),
                subtitle: Text(s.usersResourceHint),
                children: [
                  Text(s.grantDuplicates),
                  for (final pair in <(int, String)>[
                    (0, s.usersDiscoveryResources),
                    (1, s.usersReviewRevisions),
                    (2, s.usersMappingRevisions),
                  ])
                    Padding(
                      padding: const EdgeInsets.symmetric(vertical: 6),
                      child: TextField(
                        controller: resources[pair.$1],
                        enabled: !saving,
                        maxLines: pair.$1 == 1 ? 5 : 2,
                        keyboardType: TextInputType.multiline,
                        decoration: InputDecoration(
                          labelText: pair.$2,
                          border: const OutlineInputBorder(),
                          helperText: pair.$1 == 1
                              ? s.usersRevisionHint
                              : '${s.usersUrnHint} · ${_count(pair.$1, s)}',
                          helperMaxLines: 3,
                        ),
                        onChanged: (_) => setState(() { dirty = true; notice = null; }),
                      ),
                    ),
                ],
              ),
              if (_strings(user['directCompatibilityPermissions']).isNotEmpty)
                ExpansionTile(
                  title: Text(s.usersLegacy),
                  subtitle: Text(s.usersLegacyHint),
                  children: [
                    ..._strings(user['directCompatibilityPermissions']).map(
                      (permission) => ListTile(
                        title: Text(permission),
                        trailing: TextButton(
                          onPressed: conflicted != null
                              ? null
                              : () => _confirm(
                                  s.usersRevoke,
                                  s.usersRevokePrompt,
                                  {
                                    'revokeDirectPermissions': [permission],
                                  },
                                ),
                          child: Text(s.usersRevoke),
                        ),
                      ),
                    ),
                    Text(
                      '${s.usersRegistryResources}: ${_strings(user['legacyRegistryResources']).join(', ')}',
                    ),
                    Text(
                      '${s.usersDiscoveryResources}: ${_strings(user['legacyDiscoveryResources']).join(', ')}',
                    ),
                    Text(
                      '${s.usersReviewRevisions}: ${jsonEncode(user['legacyReviewRevisions'] ?? {})}',
                    ),
                  ],
                ),
              const SizedBox(height: 12),
              Wrap(
                spacing: 8,
                runSpacing: 8,
                children: [
                  FilledButton.icon(
                    onPressed: dirty && !saving && conflicted == null
                        ? () => _save()
                        : null,
                    icon: const Icon(Icons.save_outlined),
                    label: Text(s.usersSave),
                  ),
                  OutlinedButton(
                    onPressed: saving || conflicted != null
                        ? null
                        : () => _confirm(
                            user['state'] == 'DISABLED'
                                ? s.usersEnable
                                : s.usersDisable,
                            user['state'] == 'DISABLED'
                                ? s.usersEnablePrompt
                                : s.usersDisablePrompt,
                            {'disabled': user['state'] != 'DISABLED'},
                          ),
                    child: Text(
                      user['state'] == 'DISABLED'
                          ? s.usersEnable
                          : s.usersDisable,
                    ),
                  ),
                ],
              ),
              ExpansionTile(
                title: Text(s.usersTechnicalDetails),
                children: [
                  line(s.usersIssuer, 'issuer'),
                  line(s.usersSubject, 'subject'),
                  line(s.usersRegistered, 'registeredAt'),
                  line(s.usersLastLogin, 'lastLoginAt'),
                  line(s.usersChangedAt, 'changedAt'),
                  line(s.usersChangedBy, 'changedBy'),
                ],
              ),
            ],
          ],
        ),
      ),
    );
  }

  Widget _roles(AppLocalizations s) => LayoutBuilder(
    builder: (context, constraints) {
      final cards =
          constraints.maxWidth < MediaQuery.textScalerOf(context).scale(800);
      return Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          if (cards)
            for (final role in catalog)
              Card(
                child: Padding(
                  padding: const EdgeInsets.all(StudioLayout.section),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Wrap(
                        spacing: StudioLayout.gap,
                        crossAxisAlignment: WrapCrossAlignment.center,
                        children: [
                          Text(
                            _role('${role['id']}', s),
                            style: Theme.of(context).textTheme.titleSmall,
                          ),
                          _assignment(role, s),
                        ],
                      ),
                      Text(_description('${role['id']}', s)),
                      _permissions(role),
                    ],
                  ),
                ),
              )
          else
            _roleTable(s),
          const SizedBox(height: StudioLayout.gap),
          Text(s.usersRolesHint),
          Text(s.usersRoleScope),
        ],
      );
    },
  );

  Widget _assignment(Map<String, dynamic> role, AppLocalizations s) =>
      role['assignable'] == true
      ? _badge(s.usersAssignable, const Color(0xFF176B36))
      : _badge(s.usersReserved, const Color(0xFF46556B));

  Widget _permissions(Map<String, dynamic> role) {
    final values = role['permissions'];
    return PermissionDetails(
      key: ValueKey(role['id']),
      permissions:
          values is List && values.every((v) => v is String && v.isNotEmpty)
          ? _strings(values)
          : null,
    );
  }

  Widget _roleTable(AppLocalizations s) => Card(
    child: Padding(
      padding: const EdgeInsets.all(StudioLayout.section),
      child: _responsiveTable(
        minWidth: 760,
        table: DataTable(
          dataRowMaxHeight: double.infinity,
          columnSpacing: 16,
          horizontalMargin: 8,
          columns: [
            DataColumn(label: Text(s.usersRolesTab)),
            DataColumn(label: Text(s.usersRoleDescription)),
            DataColumn(label: Text(s.usersStatus)),
            DataColumn(label: Text(s.usersPermissions)),
          ],
          rows: catalog.map((role) {
            final id = '${role['id']}';
            return DataRow(
              key: ValueKey(id),
              cells: [
                DataCell(Text(_role(id, s))),
                DataCell(
                  ConstrainedBox(
                    constraints: const BoxConstraints(maxWidth: 380),
                    child: Text(_description(id, s)),
                  ),
                ),
                DataCell(_assignment(role, s)),
                DataCell(SizedBox(width: 212, child: _permissions(role))),
              ],
            );
          }).toList(),
        ),
      ),
    ),
  );

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    final narrow = MediaQuery.sizeOf(context).width < 1100;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(
          s.usersAndRoles,
          style: Theme.of(
            context,
          ).textTheme.headlineMedium?.copyWith(fontWeight: FontWeight.w700),
        ),
        const SizedBox(height: 6),
        Text(s.usersSubtitle),
        const SizedBox(height: StudioLayout.section),
        SegmentedButton<bool>(
          segments: [
            ButtonSegment(
              value: false,
              label: Text(s.usersUserTab),
              icon: const Icon(Icons.group_outlined),
            ),
            ButtonSegment(
              value: true,
              label: Text(s.usersRolesTab),
              icon: const Icon(Icons.shield_outlined),
            ),
          ],
          selected: {roleTab},
          onSelectionChanged: (value) => setState(() => roleTab = value.first),
        ),
        if (error != null)
          Padding(
            padding: const EdgeInsets.only(top: 12),
            child: Text(
              error!,
              style: TextStyle(color: Theme.of(context).colorScheme.error),
            ),
          ),
        if (conflicted != null)
          TextButton(
            onPressed: () async {
              if (await canLeave() && mounted && conflicted != null) {
                setState(() => _apply(conflicted!));
              }
            },
            child: Text(s.usersLoadCurrent),
          ),
        if (notice != null)
          Padding(
            padding: const EdgeInsets.only(top: 12),
            child: Text(notice!),
          ),
        const SizedBox(height: StudioLayout.section),
        if (roleTab)
          _roles(s)
        else if (selected == null)
          _list(s)
        else if (narrow)
          Column(children: [_list(s), const SizedBox(height: 12), _detail(s)])
        else
          Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Expanded(flex: 3, child: _list(s)),
              const SizedBox(width: 12),
              Expanded(flex: 2, child: _detail(s)),
            ],
          ),
      ],
    );
  }

  @override
  void dispose() {
    widget.authenticationService.removeListener(_sessionChanged);
    search.dispose();
    for (final field in resources) {
      field.dispose();
    }
    super.dispose();
  }
}

class _UsersFailure implements Exception {
  const _UsersFailure(this.code);
  final int code;
}

/// Displays server-reported operation names without changing assignments.
class PermissionDetails extends StatefulWidget {
  const PermissionDetails({super.key, required this.permissions});
  final List<String>? permissions;

  @override
  State<PermissionDetails> createState() => _PermissionDetailsState();
}

class _PermissionDetailsState extends State<PermissionDetails> {
  bool expanded = false;

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    final values = widget.permissions;
    if (values == null) return Text(s.usersPermissionMissing);
    if (values.isEmpty) return Text(s.grantNone);
    return Column(
      mainAxisSize: MainAxisSize.min,
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Semantics(
          expanded: expanded,
          child: TextButton.icon(
            onPressed: () => setState(() => expanded = !expanded),
            icon: Icon(expanded ? Icons.expand_less : Icons.expand_more),
            label: Text('${s.usersPermissionLabel} (${values.length})'),
          ),
        ),
        if (expanded)
          Padding(
            padding: const EdgeInsets.only(bottom: StudioLayout.gap),
            child: Wrap(
              spacing: StudioLayout.gap,
              runSpacing: StudioLayout.small,
              children: [
                for (final permission in values)
                  DecoratedBox(
                    decoration: BoxDecoration(
                      color: Theme.of(context).colorScheme.surfaceContainer,
                      borderRadius: BorderRadius.circular(4),
                    ),
                    child: Padding(
                      padding: const EdgeInsets.all(StudioLayout.small),
                      child: Text(permission),
                    ),
                  ),
              ],
            ),
          ),
      ],
    );
  }
}
