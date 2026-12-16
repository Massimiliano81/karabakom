// SPDX-License-Identifier: Apache-2.0
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:http/http.dart' as http;
import 'package:intl/intl.dart';

import '../auth/auth_service.dart';
import '../l10n/app_localizations.dart';
import 'provider_detail_models.dart';
import 'registry_models.dart';
import 'registry_presentation.dart';

class ProviderDetailScreen extends StatefulWidget {
  const ProviderDetailScreen({
    super.key,
    required this.authenticationService,
    required this.providerId,
    required this.visibility,
    required this.showDomains,
    required this.onBack,
    required this.onDenied,
  });

  final AuthenticationService authenticationService;
  final String providerId;
  final PublicationVisibility visibility;
  final bool showDomains;
  final VoidCallback onBack, onDenied;

  @override
  State<ProviderDetailScreen> createState() => _ProviderDetailScreenState();
}

class _ProviderDetailScreenState extends State<ProviderDetailScreen> {
  ProviderDetail? detail;
  ProviderSection? section;
  ProviderSectionPage? page;
  final cursors = <String?>[null];
  int firstPage = 1, pageSize = 16, generation = 0;
  bool loading = true;
  int? errorStatus;
  String? correlationId;
  late final VoidCallback _onDenied;

  String get visibility => widget.visibility.name.toUpperCase();

  @override
  void initState() {
    super.initState();
    _onDenied = widget.onDenied;
    _refresh();
  }

  bool _active(int request) =>
      mounted &&
      request == generation &&
      widget.authenticationService.canReadRegistry;

  void _start(bool resetPaging) {
    loading = true;
    page = null;
    errorStatus = null;
    correlationId = null;
    if (resetPaging) {
      firstPage = 1;
      cursors
        ..clear()
        ..add(null);
    }
  }

  Future<void> _refresh({http.Response? missingResponse}) async {
    final missing = missingResponse == null ? null : section;
    final request = ++generation;
    setState(() {
      detail = null;
      _start(true);
    });
    try {
      final response = await widget.authenticationService.readProvider(
        widget.providerId,
        visibility,
      );
      if (!_accept(request, response)) return;
      final summary = ProviderDetail.parse(
        response.body,
        widget.providerId,
        widget.visibility,
      );
      final selected = summary.sections.contains(section)
          ? section
          : summary.sections.firstOrNull;
      setState(() {
        detail = summary;
        section = selected;
        loading = false;
      });
      if (selected == missing && missingResponse != null) {
        _fail(404, missingResponse.headers['x-request-id']);
      }
      if (selected != null && selected != missing) await _loadSection();
    } on AuthenticationException catch (error) {
      _authenticationFailure(error);
    } catch (_) {
      if (_active(request)) _fail(503);
    }
  }

  Future<void> _loadSection({
    bool resetPaging = false,
    bool recovering = false,
  }) async {
    final selected = section!;
    final request = ++generation;
    setState(() => _start(resetPaging));
    final cursor = cursors.last;
    try {
      final response = await widget.authenticationService.registryRequest(
        '/api/v1/registry/providers/${widget.providerId}/${selected.route}/search',
        {'visibility': visibility, 'pageSize': pageSize, 'cursor': ?cursor},
      );
      if (_active(request)) {
        if (response.statusCode == 404) {
          await _refresh(missingResponse: response);
          return;
        }
        if (!recovering &&
            (response.statusCode == 409 ||
                (response.statusCode == 422 && cursor != null))) {
          await _loadSection(resetPaging: true, recovering: true);
          return;
        }
      }
      if (!_accept(request, response)) return;
      final result = ProviderSectionPage.parse(
        response.body,
        widget.providerId,
        selected,
      );
      setState(() {
        page = result;
        loading = false;
      });
    } on AuthenticationException catch (error) {
      _authenticationFailure(error);
    } catch (_) {
      if (_active(request)) _fail(503);
    }
  }

  bool _accept(int request, http.Response response) {
    // A Registry denial clears the workspace even if a newer read is pending.
    if (response.statusCode == 403) {
      _onDenied();
      return false;
    }
    if (!_active(request)) return false;
    if (response.statusCode == 200) return true;
    _fail(response.statusCode, response.headers['x-request-id']);
    return false;
  }

  void _authenticationFailure(AuthenticationException error) {
    // Cancellations and expiry are handled by the service's session listeners.
    if (error.reason == AuthFailure.forbidden) _onDenied();
  }

  void _fail(int status, [String? id]) {
    setState(() {
      loading = false;
      errorStatus = status;
      correlationId = id != null && RegExp(r'^[0-9a-fA-F-]{36}$').hasMatch(id)
          ? id
          : null;
    });
  }

  void _select(ProviderSection selected) {
    if (selected == section) return;
    section = selected;
    _loadSection(resetPaging: true);
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    final summary = detail?.provider;
    final sections = detail?.sections ?? const [];
    final result = page;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Align(
          alignment: AlignmentDirectional.centerStart,
          child: TextButton.icon(
            autofocus: true,
            onPressed: widget.onBack,
            icon: const Icon(Icons.arrow_back),
            label: Text(s.backToProviders),
          ),
        ),
        const SizedBox(height: 8),
        Wrap(
          alignment: WrapAlignment.spaceBetween,
          crossAxisAlignment: WrapCrossAlignment.center,
          spacing: 16,
          runSpacing: 8,
          children: [
            if (summary != null)
              Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  SelectableText(
                    summary.displayName,
                    style: Theme.of(context).textTheme.headlineSmall,
                  ),
                  if (summary.providerId != summary.displayName)
                    SelectableText(summary.providerId),
                ],
              ),
            OutlinedButton.icon(
              onPressed: detail == null && loading ? null : () => _refresh(),
              icon: const Icon(Icons.refresh),
              label: Text(s.refresh),
            ),
          ],
        ),
        if (summary != null) ...[
          const SizedBox(height: 12),
          Wrap(
            spacing: 16,
            runSpacing: 8,
            crossAxisAlignment: WrapCrossAlignment.center,
            children: [
              Chip(
                label: Text(
                  widget.visibility == PublicationVisibility.current
                      ? s.publicationCurrent
                      : s.publicationWithdrawn,
                ),
                visualDensity: VisualDensity.compact,
              ),
              for (final origin in summary.origins)
                registryBadge(originLabel(s, origin)),
              if (widget.showDomains)
                for (final domain
                    in summary.domains.isEmpty
                        ? ['UNCLASSIFIED']
                        : summary.domains)
                  registryBadge(domainLabel(s, domain)),
              if (widget.visibility == PublicationVisibility.current)
                Row(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    Text(s.columnLease),
                    const SizedBox(width: 8),
                    leaseIndicator(s, summary.leaseStatus),
                  ],
                ),
              if (summary.lastUpdated != null)
                Text(s.providerLastUpdated(_time(s, summary.lastUpdated!))),
            ],
          ),
        ],
        if (sections.isNotEmpty) ...[
          const SizedBox(height: 16),
          DefaultTabController(
            key: ValueKey(sections.map((section) => section.route).join('/')),
            length: sections.length,
            initialIndex: sections.indexOf(section!),
            child: TabBar(
              isScrollable: true,
              tabAlignment: TabAlignment.start,
              onTap: (index) => _select(sections[index]),
              tabs: [
                for (final item in sections) Tab(text: _sectionLabel(s, item)),
              ],
            ),
          ),
        ],
        const SizedBox(height: 16),
        if (loading)
          Center(
            child: CircularProgressIndicator(
              semanticsLabel: s.loadingProviderDetail,
            ),
          )
        else if (errorStatus != null) ...[
          Semantics(
            liveRegion: true,
            child: Text(switch (errorStatus) {
              404 => s.providerUnavailableInView,
              413 || 429 => s.registryLimited,
              _ => s.providerDetailLoadFailed,
            }),
          ),
          if (correlationId != null)
            SelectableText(s.detailCorrelationId(correlationId!)),
        ] else if (section == null)
          Text(s.noProviderSections)
        else if (result != null) ...[
          if (result.observedAt != null)
            Padding(
              padding: const EdgeInsets.only(bottom: 12),
              child: Text(
                result.observation == RuntimeObservation.unavailable
                    ? s.runtimeObservationAttempted(
                        _time(s, result.observedAt!),
                      )
                    : s.runtimeObservedAt(_time(s, result.observedAt!)),
              ),
            ),
          if (result.items.isEmpty)
            Semantics(
              liveRegion: true,
              child: Text(switch (section!) {
                ProviderSection.capabilities => s.noProviderCapabilities,
                ProviderSection.contracts => s.noProviderContracts,
                ProviderSection.mapping => s.noProviderMappings,
                ProviderSection.instances =>
                  result.observation == RuntimeObservation.unavailable
                      ? s.runtimeObservationUnavailable
                      : s.noVisibleInstances,
                ProviderSection.history => s.noProviderHistory,
              }),
            )
          else
            _SectionTable(
              key: ValueKey(generation),
              section: section!,
              rows: result.items,
            ),
        ],
        if (section != null && detail != null) ...[
          const SizedBox(height: 16),
          Wrap(
            spacing: 16,
            runSpacing: 8,
            crossAxisAlignment: WrapCrossAlignment.center,
            children: [
              Text(s.pageSize),
              Semantics(
                label: s.pageSize,
                child: DropdownButton<int>(
                  value: pageSize,
                  items: [
                    for (final size in [16, 32, 64])
                      DropdownMenuItem(value: size, child: Text('$size')),
                  ],
                  onChanged: loading
                      ? null
                      : (size) {
                          if (size == null || size == pageSize) return;
                          pageSize = size;
                          _loadSection(resetPaging: true);
                        },
                ),
              ),
              TextButton(
                onPressed: !loading && cursors.length > 1
                    ? () {
                        if (loading) return;
                        cursors.removeLast();
                        _loadSection();
                      }
                    : null,
                child: Text(s.usersPrevious),
              ),
              Text(s.pageNumber(firstPage + cursors.length - 1)),
              TextButton(
                onPressed: result?.nextCursor == null
                    ? null
                    : () {
                        if (loading) return;
                        cursors.add(result!.nextCursor);
                        if (cursors.length > 32) {
                          cursors.removeAt(0);
                          firstPage++;
                        }
                        _loadSection();
                      },
                child: Text(s.usersNext),
              ),
            ],
          ),
        ],
      ],
    );
  }
}

String _sectionLabel(AppLocalizations s, ProviderSection section) =>
    switch (section) {
      ProviderSection.capabilities => s.detailCapabilities,
      ProviderSection.contracts => s.detailContracts,
      ProviderSection.mapping => s.detailSemanticMapping,
      ProviderSection.instances => s.detailInstances,
      ProviderSection.history => s.detailHistory,
    };

String _time(AppLocalizations s, DateTime value) => s.detailUtcTime(
  DateFormat.yMMMd(s.localeName).add_Hms().format(value.toUtc()),
);

String _fieldLabel(AppLocalizations s, DetailField field) => switch (field) {
  DetailField.capability => s.detailCapability,
  DetailField.capabilityRevision => s.detailCapabilityRevision,
  DetailField.offering => s.detailOffering,
  DetailField.offeringRevision => s.detailOfferingRevision,
  DetailField.assetRevision => s.detailAssetRevision,
  DetailField.contract => s.detailContract,
  DetailField.contractRevision => s.detailContractRevision,
  DetailField.origin => s.columnOrigin,
  DetailField.sourceId => s.detailSourceId,
  DetailField.sourceRevision => s.detailSourceRevision,
  DetailField.bindingRevision => s.detailBindingRevision,
  DetailField.target => s.detailTarget,
  DetailField.edition => s.detailEdition,
  DetailField.category => s.detailCategory,
  DetailField.evidence => s.detailEvidence,
  DetailField.selector => s.detailSelector,
  DetailField.instance => s.detailInstance,
  DetailField.lease => s.columnLease,
  DetailField.expiration => s.detailExpiration,
  DetailField.event => s.detailEvent,
  DetailField.time => s.detailTime,
  DetailField.eventId => s.detailEventId,
  DetailField.affectedResource => s.detailAffectedResource,
  DetailField.affectedRevision => s.detailAffectedRevision,
  DetailField.registrationId => s.detailRegistrationId,
};

class _SectionTable extends StatefulWidget {
  const _SectionTable({super.key, required this.section, required this.rows});
  final ProviderSection section;
  final List<DetailRow> rows;

  @override
  State<_SectionTable> createState() => _SectionTableState();
}

class _SectionTableState extends State<_SectionTable> {
  final horizontal = ScrollController();
  final expanded = <int>{};

  @override
  void dispose() {
    horizontal.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    final fields = sectionColumns(widget.section);
    return LayoutBuilder(
      builder: (context, constraints) {
        final minimum = fields.length == 4 ? 780.0 : 660.0;
        final scrolls = constraints.maxWidth < minimum;
        final width = scrolls ? minimum : constraints.maxWidth;
        final table = SizedBox(
          width: width,
          child: Column(
            children: [
              Container(
                color: const Color(0xFFF4F7F9),
                child: _cells([
                  for (final field in fields)
                    Semantics(
                      header: true,
                      child: Text(
                        _fieldLabel(s, field),
                        style: const TextStyle(fontWeight: FontWeight.w700),
                      ),
                    ),
                ]),
              ),
              for (final (index, row) in widget.rows.indexed) ...[
                Semantics(
                  button: true,
                  expanded: expanded.contains(index),
                  child: InkWell(
                    onTap: () => setState(() {
                      if (!expanded.remove(index)) {
                        expanded.add(index);
                        if (horizontal.hasClients) horizontal.jumpTo(0);
                      }
                    }),
                    child: _cells(
                      [
                        for (final (i, field) in fields.indexed)
                          _cellValue(s, field, row.cells[i]),
                      ],
                      arrow: expanded.contains(index)
                          ? Icons.expand_less
                          : Icons.expand_more,
                    ),
                  ),
                ),
                if (expanded.contains(index))
                  Align(
                    alignment: AlignmentDirectional.centerStart,
                    child: SizedBox(
                      width: constraints.maxWidth,
                      child: _References(references: row.references),
                    ),
                  ),
                const Divider(height: 1),
              ],
            ],
          ),
        );
        if (!scrolls) return table;
        return Scrollbar(
          controller: horizontal,
          thumbVisibility: true,
          notificationPredicate: (notification) => notification.depth == 0,
          child: SingleChildScrollView(
            controller: horizontal,
            scrollDirection: Axis.horizontal,
            padding: const EdgeInsets.only(bottom: 10),
            child: table,
          ),
        );
      },
    );
  }

  Widget _cells(List<Widget> children, {IconData? arrow}) => Row(
    children: [
      SizedBox(width: 36, child: arrow == null ? null : Icon(arrow)),
      for (final child in children)
        Expanded(
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 12),
            child: child,
          ),
        ),
    ],
  );
}

Widget _cellValue(AppLocalizations s, DetailField field, String? value) {
  if (value == null) return const SizedBox.shrink();
  switch (field) {
    case DetailField.origin:
      return Align(
        alignment: AlignmentDirectional.centerStart,
        child: registryBadge(originLabel(s, value)),
      );
    case DetailField.lease:
      return leaseIndicator(s, LeaseStatus.values.byName(value));
    case DetailField.time || DetailField.expiration:
      return Text(_time(s, DateTime.parse(value)));
    case DetailField.event:
      return Text(switch (value) {
        'PUBLICATION' => s.detailEventPublication,
        'REVISION' => s.detailEventRevision,
        'WITHDRAWAL' => s.detailEventWithdrawal,
        _ => value,
      });
    default:
      return Tooltip(
        message: value,
        child: Text(
          _compactReference(value),
          maxLines: 2,
          overflow: TextOverflow.ellipsis,
        ),
      );
  }
}

String _compactReference(String value) {
  if (value.length < 42) return value;
  final uri = Uri.tryParse(value);
  if (uri == null || !uri.hasScheme) return value;
  if (uri.fragment.isNotEmpty) return '…#${uri.fragment}';
  final parts = uri.path.split('/').where((part) => part.isNotEmpty).toList();
  if (parts.length > 1) return '…/${parts.skip(parts.length - 2).join('/')}';
  if (uri.scheme == 'urn') {
    final segments = uri.path.split(':');
    final tail = segments.skip(segments.length > 2 ? segments.length - 2 : 0);
    return '…:${tail.map((segment) => segment.length > 28 ? '${segment.substring(0, 14)}…${segment.substring(segment.length - 8)}' : segment).join(':')}';
  }
  return value;
}

class _References extends StatelessWidget {
  const _References({required this.references});
  final List<(DetailField, String)> references;

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    return ColoredBox(
      color: const Color(0xFFF4F7F9),
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            for (final (field, value) in references)
              Row(
                children: [
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          _fieldLabel(s, field),
                          style: Theme.of(context).textTheme.labelMedium,
                        ),
                        SelectableText(value),
                      ],
                    ),
                  ),
                  IconButton(
                    tooltip: s.copyTechnicalReference(_fieldLabel(s, field)),
                    onPressed: () async {
                      await Clipboard.setData(ClipboardData(text: value));
                      if (context.mounted) {
                        ScaffoldMessenger.of(context).showSnackBar(
                          SnackBar(content: Text(s.technicalReferenceCopied)),
                        );
                      }
                    },
                    icon: const Icon(Icons.copy, size: 18),
                  ),
                ],
              ),
          ],
        ),
      ),
    );
  }
}
