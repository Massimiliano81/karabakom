// SPDX-License-Identifier: Apache-2.0
import 'dart:convert';
import 'package:flutter/material.dart';
import '../auth/auth_service.dart';
import '../l10n/app_localizations.dart';

List<String> exactResources(String text) {
  final entries = text.split(RegExp(r'[,;\s]+')).where((v) => v.isNotEmpty).toSet();
  if (entries.length > 10000 ||
      entries.any((v) => !RegExp(r'^urn:[A-Za-z0-9:_-]{1,508}$').hasMatch(v))) {
    throw const FormatException();
  }
  return entries.toList()..sort();
}

bool sameAssignment(Object? expected, Object? actual) =>
    expected is List && actual is List && expected.length == actual.length &&
    actual.every((e) => e is String) && actual.toSet().length == actual.length &&
    actual.toSet().containsAll(expected);

class RegistryResourcePicker extends StatefulWidget {
  const RegistryResourcePicker({super.key, required this.auth, required this.assigned});
  final AuthenticationService auth;
  final Set<String> assigned;

  @override
  State<RegistryResourcePicker> createState() => _PickerState();
}

class _PickerState extends State<RegistryResourcePicker> {
  static const root = '/api/v1/registry/providers';
  final query = TextEditingController();
  late final int session;
  String? provider, providerName, domain, next, tag, selection;
  List<String> domains = [];
  List<Map<String, dynamic>> rows = [];
  final history = <String?>[];
  List<String> preview = [];
  bool loading = false, failed = false;

  @override
  void initState() {
    super.initState();
    session = widget.auth.sessionGeneration;
    widget.auth.addListener(checkSession);
    fetch();
  }

  bool get authorized => session == widget.auth.sessionGeneration && widget.auth.administrator;

  void checkSession() {
    if (!authorized && mounted) {
      setState(() {
        rows = [];
        preview = [];
        failed = true;
      });
    }
  }

  @override
  void dispose() {
    widget.auth.removeListener(checkSession);
    query.dispose();
    super.dispose();
  }

  Future<void> fetch({String? cursor, String? revision}) async {
    if (loading || !authorized) return;
    final providers = provider == null;
    setState(() {
      loading = true;
      failed = false;
      preview = [];
      selection = revision;
      if (revision == null) {
        rows = [];
        next = null;
        if (cursor == null) history.clear();
        history.add(cursor);
      }
    });
    try {
      final path = providers ? 'search-light'
          : '$provider/capabilities-light/${revision == null ? "search" : "describe"}';
      final response = await widget.auth.registryRequest('$root/$path', {
        'visibility': 'CURRENT',
        if (revision == null) ...{
          'pageSize': 12,
          'cursor': ?cursor,
          if (providers && domain != null) 'domain': domain,
          if (query.text.trim().isNotEmpty) 'query': query.text.trim(),
        } else ...{
          'offeringRevisionIri': revision,
          'resourcePreview': 'registration',
        },
      }, ifMatch: tag);
      if (!mounted || !authorized) return;
      final etag = response.headers['etag'];
      if (response.statusCode != 200 || etag == null || (tag != null && etag != tag)) {
        throw const FormatException();
      }
      tag = etag;
      final data = jsonDecode(utf8.decode(response.bodyBytes)) as Map<String, dynamic>;
      if (revision != null) {
        final values = (data['registryResources'] as List).cast<String>();
        final checked = exactResources(values.join('\n'));
        if (data['offeringRevisionIri'] != revision || checked.isEmpty ||
            checked.length != values.length || !checked.toSet().containsAll(values)) {
          throw const FormatException();
        }
        preview = checked;
      } else {
        if (providers) {
          domains = (data['composition']['installedSectors'] as List).cast<String>().toList();
        } else if (data['providerId'] != provider) {
          throw const FormatException();
        }
        final items = (data['items'] as List).cast<Map<String, dynamic>>();
        if (items.length > 12 || items.any((row) => providers
            ? !RegExp(r'^[A-Za-z0-9_-]{1,128}$').hasMatch(row['providerId'] as String)
            : row['offeringRevisionIri'] is! String)) {
          throw const FormatException();
        }
        rows = items;
        next = data['nextCursor'] as String?;
      }
    } catch (_) {
      failed = true;
      preview = [];
    } finally {
      if (mounted) setState(() => loading = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    final additions = preview.toSet().difference(widget.assigned);
    return AlertDialog(
      title: Text(s.grantBrowse),
      content: SizedBox(
        width: 580,
        child: !authorized || failed ? Text(s.grantRefresh) : SingleChildScrollView(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            mainAxisSize: MainAxisSize.min,
            children: [
              if (provider != null)
                TextButton.icon(
                  onPressed: loading ? null : () {
                    provider = providerName = null;
                    query.clear();
                    fetch();
                  },
                  icon: const Icon(Icons.arrow_back),
                  label: Text('${s.providers} · $providerName'),
                )
              else if (domains.length > 1)
                DropdownButton<String>(
                  isExpanded: true,
                  value: domain ?? '',
                  items: [
                    DropdownMenuItem(value: '', child: Text(s.allDomains)),
                    for (final d in domains) DropdownMenuItem(value: d, child: Text(d)),
                  ],
                  onChanged: loading ? null : (value) {
                    domain = value == '' ? null : value;
                    fetch();
                  },
                )
              else if (domains.isNotEmpty)
                Text('${s.columnDomain} · ${domains.first}'),
              TextField(
                controller: query,
                enabled: !loading,
                maxLength: 128,
                onChanged: (_) => setState(() {
                  rows = [];
                  preview = [];
                  next = selection = null;
                  history.clear();
                }),
                onSubmitted: (_) => fetch(),
                decoration: InputDecoration(
                  labelText: provider == null ? s.searchProviders : s.searchCapabilities,
                  suffixIcon: IconButton(
                    tooltip: s.uxSearch,
                    icon: const Icon(Icons.search),
                    onPressed: loading ? null : () => fetch(),
                  ),
                ),
              ),
              if (loading) const LinearProgressIndicator(),
              if (!loading && rows.isEmpty && history.isNotEmpty) Text(provider == null ? s.noMatchingProviders : s.noProviderCapabilities),
              for (final row in rows)
                ListTile(
                  selected: selection != null && selection == row['offeringRevisionIri'],
                  title: Text(provider == null ? row['displayName'] ?? row['providerId']
                      : row['name'] ?? row['capabilityIri']),
                  subtitle: Text(provider == null ? row['providerId'] : row['description'] ?? row['capabilityIri']),
                  trailing: const Icon(Icons.chevron_right),
                  onTap: loading ? null : () {
                    if (provider == null) {
                      provider = row['providerId'];
                      providerName = row['displayName'] ?? provider;
                      query.clear();
                      fetch();
                    } else {
                      fetch(revision: row['offeringRevisionIri']);
                    }
                  },
                ),
              if (next != null || history.length > 1)
                Row(children: [
                  IconButton(
                    tooltip: s.usersPrevious,
                    onPressed: loading || history.length < 2 ? null : () {
                      history.removeLast();
                      fetch(cursor: history.removeLast());
                    },
                    icon: const Icon(Icons.chevron_left),
                  ),
                  IconButton(
                    tooltip: s.usersNext,
                    onPressed: loading || next == null ? null : () => fetch(cursor: next),
                    icon: const Icon(Icons.chevron_right),
                  ),
                ]),
              if (preview.isNotEmpty) ...[
                Text(s.grantShared),
                ExpansionTile(
                  key: ValueKey(selection),
                  title: Text('${s.grantCount} · ${preview.length}   ${s.grantAdded} · ${additions.length}'),
                  children: [SelectableText(preview.join('\n'))],
                ),
              ],
            ],
          ),
        ),
      ),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context), child: Text(s.usersCloseDetails)),
        FilledButton(
          onPressed: !authorized || loading || additions.isEmpty ? null
              : () => Navigator.pop(context, additions),
          child: Text('${s.grantAdd} (+${additions.length})'),
        ),
      ],
    );
  }
}
