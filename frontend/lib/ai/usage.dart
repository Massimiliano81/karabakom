// SPDX-License-Identifier: Apache-2.0
import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import '../l10n/app_localizations.dart';
import '../l10n/app_localizations_en.dart';
import 'api.dart';

class Usage extends StatefulWidget {
  const Usage({super.key, required this.api, required this.onProviders});
  final AiApi api;
  final VoidCallback onProviders;
  @override
  UsageState createState() => UsageState();
}

class UsageState extends State<Usage> {
  static const ranges = {
    'confidenceThreshold': (0.95, 1),
    'concurrency': (1, 10),
    'queueCapacity': (1, 64),
    'shortlist': (1, 10),
    'seconds': (1, 120),
    'tokens': (128, 8192),
    'retries': (0, 2),
  };
  Map<String, dynamic>? snapshot;
  Map<String, dynamic> draft = {};
  Map<String, dynamic>? get active => snapshot?['activeItem'];
  String get transport => active?['endpoint']?.startsWith('http:') == true
      ? s.aiHttpWarning
      : 'HTTPS';
  bool get eligible =>
      snapshot?['sharingEligible'] == true && active?['policyBlocked'] == false;
  bool busy = false, stale = false;
  String notice = '';
  int epoch = 0;
  bool get dirty =>
      snapshot != null &&
      !mapEquals<String, dynamic>(draft, snapshot!['usage']);
  AppLocalizations get s =>
      AppLocalizations.of(context) ?? AppLocalizationsEn();
  @override
  void initState() {
    super.initState();
    load();
  }

  Future<bool> canLeave() async {
    if (busy) return false;
    if (!dirty) return true;
    return await showDialog<bool>(
          context: context,
          builder: (ctx) => AlertDialog(
            title: Text(s.aiDiscardPrompt),
            actions: [
              TextButton(
                onPressed: () => Navigator.pop(ctx, false),
                child: Text(s.aiCancel),
              ),
              FilledButton(
                onPressed: () => Navigator.pop(ctx, true),
                child: Text(s.aiDiscardChanges),
              ),
            ],
          ),
        ) ??
        false;
  }

  bool valid(String key, dynamic value, {bool stored = false}) {
    final (min, max) = ranges[key]!;
    if (key == 'confidenceThreshold') {
      return value is num && value.isFinite && value >= (stored ? 0 : min) && value <= max;
    }
    return value is int && value >= min && value <= max;
  }

  void accept(Map<String, dynamic> data) {
    final policy = data['usage'], item = data['activeItem'];
    if (policy is Map<String, dynamic>) {
      policy.putIfAbsent('confidenceThreshold', () => 0.95);
    }
    if (data['revision'] is! int ||
        data['effective'] is! bool ||
        data['strategy'] != 'B' ||
        policy is! Map<String, dynamic> ||
        policy['authorized'] is! bool ||
        policy['enabled'] is! bool ||
        policy['adaptive'] is! bool ||
        policy['passes'] is! int ||
        data['sharingEligible'] is! bool ||
        policy['scope'] != (policy['authorized'] ? 'semantic-v2' : '') ||
        ranges.keys.any((key) => !valid(key, policy[key], stored: true)) ||
        (item == null
            ? data['active'] != null
            : item is! Map<String, dynamic> ||
                  item['id'] != data['active'] ||
                  item['policyBlocked'] is! bool ||
                  item['name'] is! String ||
                  item['endpoint'] is! String ||
                  item['zone'] is! String ||
                  item['model'] is! String)) {
      throw const AiFailure(0, 'invalid_response');
    }
    // A legacy subminimum decimal can round up to 0.95 in a double.
    // Keep the original text invalid until the operator explicitly repairs it.
    final legacy = data['legacyThreshold'];
    if (legacy is String) policy['confidenceThreshold'] = legacy;
    snapshot = data;
    reset();
  }

  String changes(Map<String, dynamic> before, Map<String, dynamic> after) {
    final labels = {
      'confidenceThreshold': s.reviewThreshold,
      'enabled': s.aiMatching,
      'authorized': s.aiPermission,
      'concurrency': s.aiConcurrency,
      'queueCapacity': s.aiQueue,
      'seconds': s.aiDeadline,
      'shortlist': s.aiShortlist,
      'tokens': s.aiTokens,
      'retries': s.aiRetries,
    };
    final changed = [
      if (!mapEquals<String, dynamic>(
            before['activeItem'],
            after['activeItem'],
          ) ||
          before['generation'] != after['generation'])
        s.aiCurrentDestination,
      for (final key in labels.keys)
        if (before['usage'][key] != after['usage'][key]) labels[key]!,
    ];
    return changed.isEmpty
        ? s.aiUpdatedUsage
        : '${s.aiChanges} · ${changed.join(", ")}';
  }

  void reset() {
    draft = Map.of(snapshot!['usage'] as Map<String, dynamic>);
    stale = false;
    epoch++;
  }

  Future<void> load({bool save = false}) async {
    if (busy) return;
    setState(() {
      busy = true;
      notice = '';
    });
    try {
      final data = await widget.api.request(
        save ? 'PUT' : 'GET',
        '/usage',
        revision: save ? snapshot!['revision'] : null,
        body: save
            ? (Map<String, dynamic>.of(draft)
                ..removeWhere((key, value) =>
                    key == 'confidenceThreshold' &&
                    value == snapshot!['usage'][key]))
            : null,
      );
      if (!mounted) return;
      final before = snapshot;
      accept(data);
      notice = save
          ? s.aiSavedUsage
          : before == null
          ? ''
          : changes(before, data);
    } catch (error) {
      if (!mounted) return;
      final status = error is AiFailure ? error.status : 0;
      if (status == 401 || status == 403) {
        snapshot = null;
        draft = {};
        notice = s.aiAccessDeniedCheckTheSession;
      } else if (save && status == 400) {
        notice = s.aiInvalidUsage;
      } else {
        stale = true;
        notice = !save
            ? s.aiRetryUsage
            : const [409, 412, 428].contains(status)
            ? s.aiStaleUsage
            : s.aiUnknownUsage;
      }
    } finally {
      if (mounted) setState(() => busy = false);
    }
  }

  void edit(String key, dynamic value) => setState(() {
    draft[key] = value;
    if (key == 'authorized') draft['scope'] = value ? 'semantic-v2' : '';
    notice = '';
  });

  Widget limit(String key, String label) {
    final (min, max) = ranges[key]!;
    return SizedBox(
      width: 280,
      child: TextFormField(
        initialValue: draft[key].toString(),
        keyboardType: TextInputType.numberWithOptions(
          decimal: key == 'confidenceThreshold',
        ),
        decoration: InputDecoration(
          labelText: label,
          helperText: '$min–$max',
          errorText: valid(key, draft[key]) ? null : s.aiRangeError,
          border: const OutlineInputBorder(),
        ),
        onChanged: (v) => key == 'confidenceThreshold'
            ? edit(key, RegExp(r'^(0([.][0-9]{1,14})?|1([.]0{1,14})?)$')
                    .hasMatch(v)
                ? double.tryParse(v)
                : null)
            : edit(key, RegExp(r'^[0-9]+$').hasMatch(v) ? int.tryParse(v) : null),
      ),
    );
  }

  Widget section(String title, List<Widget> children) => Padding(
    padding: const EdgeInsets.only(bottom: 16),
    child: Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      spacing: 8,
      children: [
        Text(title, style: Theme.of(context).textTheme.titleMedium),
        ...children,
      ],
    ),
  );
  Widget toggle(
    String key,
    String label, {
    bool enabled = true,
  }) => SwitchListTile(
    contentPadding: EdgeInsets.zero,
    dense: true,
    title: Text(label),
    value: draft[key],
    onChanged: !enabled
        ? null
        : (value) async {
            if (key == 'authorized' && value) {
              final confirmed = await showDialog<bool>(
                context: context,
                builder: (ctx) => AlertDialog(
                  constraints: const BoxConstraints(maxWidth: 620),
                  scrollable: true,
                  title: Text(s.aiConfirmSharing),
                  content: Text(
                    "${active!['name']} · ${active!['model']} · ${active!['zone']}\n${active!['endpoint']}\n$transport\n\n${s.aiFuture}\n\n${s.aiProjection}\n\n${s.aiExcluded}\n\n${s.aiResponsibility}",
                  ),
                  actions: [
                    TextButton(
                      onPressed: () => Navigator.pop(ctx, false),
                      child: Text(s.aiCancel),
                    ),
                    FilledButton(
                      onPressed: () => Navigator.pop(ctx, true),
                      child: Text(s.aiAgree),
                    ),
                  ],
                ),
              );
              if (!mounted || confirmed != true) return;
            }
            edit(key, value);
          },
  );

  Widget form() {
    final saved = snapshot!['usage'] as Map<String, dynamic>;
    final colors = Theme.of(context).colorScheme;
    final (status, hint) = switch (saved['enabled']) {
      false => (s.aiDisabledStatus, ''),
      _ when active == null => (s.aiMissingProvider, s.aiSelectProvider),
      _ when !eligible => (s.aiIncomplete, s.aiBlockedProvider),
      _ when !saved['authorized'] => (s.aiApprovalNeeded, s.aiNeedConsent),
      _ when !stale && snapshot!['effective'] == true => (s.aiReadyStatus, ''),
      _ => (s.aiUnavailableStatus, ''),
    };
    final approved = draft['authorized'] as bool;
    return Column(
      key: ValueKey(epoch),
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Container(
          padding: const EdgeInsets.all(14),
          decoration: BoxDecoration(
            color: colors.surfaceContainerLow,
            borderRadius: BorderRadius.circular(8),
          ),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            spacing: 5,
            children: [
              Text(
                '${stale ? s.aiLastKnown : s.aiSavedStatus} · $status',
                style: Theme.of(context).textTheme.titleMedium,
              ),
              if (hint.isNotEmpty) Text(hint),
              if (snapshot!['effective'] == false) Text(s.aiLockedStatus),
            ],
          ),
        ),
        const SizedBox(height: 16),
        section(s.aiAssistance, [
          Text(s.aiMatchingHelp),
          if (active == null)
            Text(s.aiMissingProvider)
          else ...[
            Text(
              "${stale ? s.aiPrevious : s.aiCurrentDestination} · ${active!['name']} · ${s.aiModel} · ${active!['model']}",
              style: Theme.of(context).textTheme.titleSmall,
            ),

            if (!eligible) Text(s.aiBlockedProvider),
          ],
          if (!eligible)
            Align(
              alignment: Alignment.centerLeft,
              child: OutlinedButton(
                onPressed: widget.onProviders,
                child: Text(s.aiProvidersTab),
              ),
            ),
          toggle('enabled', s.aiMatching),
        ]),
        section(s.aiSharing, [
          if (active != null)
            SelectableText("${active!['endpoint']} · ${active!['zone']}"),
          if (active != null) Text(transport),
          Text(s.aiFuture),
          toggle('authorized', s.aiPermission, enabled: eligible || approved),
          Text(s.aiExcluded),
          ExpansionTile(
            tilePadding: EdgeInsets.zero,
            title: Text(s.aiWhatShared),
            expandedAlignment: Alignment.centerLeft,
            children: [Text(s.aiProjection), Text(s.aiResponsibility)],
          ),
        ]),
        section(s.aiLimits, [
          Text(s.aiTransportLimit),
          Wrap(
            spacing: 16,
            runSpacing: 12,
            children: [
              limit('concurrency', s.aiConcurrency),
              limit('queueCapacity', s.aiQueue),
            ],
          ),
          ExpansionTile(
            tilePadding: EdgeInsets.zero,
            title: Text(s.aiAdvanced),
            maintainState: true,
            childrenPadding: const EdgeInsets.symmetric(vertical: 12),
            children: [
              Wrap(
                spacing: 16,
                runSpacing: 12,
                children: [
                  limit('seconds', s.aiDeadline),
                  limit('shortlist', s.aiShortlist),
                  limit('confidenceThreshold', s.reviewThreshold),
                  limit('tokens', s.aiTokens),
                  limit('retries', s.aiRetries),
                ],
              ),
            ],
          ),
        ]),
      ],
    );
  }

  @override
  Widget build(BuildContext context) {
    final canSave =
        dirty &&
        !busy &&
        !stale &&
        ranges.keys.every((k) => valid(k, draft[k])) &&
        (!draft['authorized'] || eligible);
    return Column(
      children: [
        if (busy) const LinearProgressIndicator(),
        if (snapshot != null)
          Expanded(
            child: SingleChildScrollView(
              padding: const EdgeInsets.all(16),
              child: Center(
                child: ConstrainedBox(
                  constraints: const BoxConstraints(maxWidth: 840),
                  child: ExcludeFocus(
                    excluding: busy || stale,
                    child: AbsorbPointer(
                      absorbing: busy || stale,
                      child: form(),
                    ),
                  ),
                ),
              ),
            ),
          ),
        const Divider(height: 1),
        Padding(
          padding: const EdgeInsets.all(10),
          child: Column(
            children: [
              if (notice.isNotEmpty)
                Semantics(
                  liveRegion: true,
                  child: Text(
                    notice,
                    style: TextStyle(
                      color: stale || snapshot == null
                          ? Theme.of(context).colorScheme.error
                          : null,
                    ),
                  ),
                ),
              Wrap(
                spacing: 10,
                crossAxisAlignment: WrapCrossAlignment.center,
                children: [
                  if (dirty) Text(s.aiDraftUsage),
                  TextButton(
                    onPressed: busy
                        ? null
                        : () async {
                            if (await canLeave() && mounted) load();
                          },
                    child: Text(s.aiReload),
                  ),
                  if (snapshot != null) ...[
                    TextButton(
                      onPressed: dirty && !busy && !stale
                          ? () => setState(() {
                              reset();
                              notice = '';
                            })
                          : null,
                      child: Text(s.aiDiscardChanges),
                    ),
                    FilledButton(
                      onPressed: canSave ? () => load(save: true) : null,
                      child: Text(s.aiSaveUsage),
                    ),
                  ],
                ],
              ),
            ],
          ),
        ),
      ],
    );
  }
}
