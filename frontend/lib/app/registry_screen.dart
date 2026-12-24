// SPDX-License-Identifier: Apache-2.0
import 'dart:async';
import 'package:flutter/services.dart';
import 'package:flutter/material.dart';
import 'studio_theme.dart';
import 'package:intl/intl.dart';
import '../auth/auth_service.dart';
import '../l10n/app_localizations.dart';
import 'approvals.dart';
import 'triage.dart';
import 'provider_detail_screen.dart';
import 'registry_models.dart';
import 'registry_presentation.dart';

String _registryTime(AppLocalizations s, DateTime value) {
  final local = value.toLocal();
  final offset = local.timeZoneOffset;
  final minutes = offset.inMinutes.abs();
  final zone =
      'UTC${offset.isNegative ? '-' : '+'}'
      '${(minutes ~/ 60).toString().padLeft(2, '0')}:'
      '${(minutes % 60).toString().padLeft(2, '0')}';
  return s.detailLocalTime(
    '${DateFormat.yMMMd(s.localeName).format(local)} '
    '${DateFormat.Hm(s.localeName).format(local)}',
    zone,
  );
}

class RegistryScreen extends StatefulWidget {
  const RegistryScreen({
    super.key,
    required this.authenticationService,
    this.onSectors,
  });
  final ValueChanged<List<String>>? onSectors;
  final AuthenticationService authenticationService;
  @override
  State<RegistryScreen> createState() => _RegistryScreenState();
}

class _RegistryScreenState extends State<RegistryScreen> {
  final search = TextEditingController();
  final scroll = ScrollController();
  final returnFocus = FocusNode();
  String? returnProviderId;
  bool restoreProviderFocus = false;
  Timer? debounce, poll;
  ProviderPage? page;
  InstallationComposition? composition;
  String? origin, domain, lease;
  PublicationVisibility visibility = PublicationVisibility.current;
  int pageSize = 16, pageIndex = 0, cursorBase = 0, epoch = 0, tab = 0;
  final cursors = <String?>[null];
  String? error, leaseError;
  String? pageRevision;
  ProviderSummary? selectedProvider;
  bool loading = true, polling = false;

  @override
  void initState() {
    super.initState();
    widget.authenticationService.addListener(_sessionChanged);
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (mounted) _load();
    });
  }

  bool get authorized => widget.authenticationService.canReadRegistry;

  void _sessionChanged() {
    if (!authorized && mounted) _discardPage('unauthorized');
  }

  void _discardPage(String reason, {bool refreshRequired = false}) {
    widget.onSectors?.call(const []);
    epoch++;
    returnProviderId = null;
    restoreProviderFocus = false;
    debounce?.cancel();
    poll?.cancel();
    setState(() {
      page = null;
      composition = null;
      pageRevision = null;
      selectedProvider = null;
      cursors
        ..clear()
        ..add(null);
      pageIndex = 0;
      cursorBase = 0;
      loading = false;
      error = refreshRequired ? null : reason;
      leaseError = refreshRequired ? reason : null;
    });
  }

  void _reset() {
    debounce?.cancel();
    poll?.cancel();
    cursors
      ..clear()
      ..add(null);
    pageIndex = 0;
    cursorBase = 0;
    _load();
  }

  void _backToProviders() {
    if (scroll.hasClients) scroll.jumpTo(0);
    setState(() {
      returnProviderId = selectedProvider!.providerId;
      restoreProviderFocus = true;
      selectedProvider = null;
      page = null;
    });
    _load();
  }

  void _openProvider(ProviderSummary provider) {
    if (loading || error != null || debounce?.isActive == true) return;
    epoch++;
    poll?.cancel();
    debounce?.cancel();
    if (scroll.hasClients) scroll.jumpTo(0);
    setState(() => selectedProvider = provider);
  }

  Future<void> _load({bool retried = false}) async {
    if (!authorized || tab != 0 || selectedProvider != null) return;
    poll?.cancel();
    final requestEpoch = ++epoch;
    setState(() {
      loading = true;
      error = null;
      leaseError = null;
    });
    try {
      final criteria = ProviderSearchCriteria(
        query: search.text.trim(),
        origin: origin,
        domain: domain,
        leaseStatus: lease,
        visibility: visibility,
        pageSize: pageSize,
        cursor: cursors[pageIndex - cursorBase],
      ).toJson();
      var lightweight = true;
      var response = await widget.authenticationService.registryRequest(
        '/api/v1/registry/providers/search-light',
        criteria,
      );
      if (response.statusCode == 404 && requestEpoch == epoch) {
        lightweight = false;
        response = await widget.authenticationService.registryRequest(
          '/api/v1/registry/providers/search',
          criteria,
        );
      }
      if (!mounted) return;
      if (response.statusCode == 403) {
        _discardPage('unauthorized');
        return;
      }
      if (requestEpoch != epoch) return;
      if (response.statusCode != 200) {
        if (!retried &&
            (response.statusCode == 422 && pageIndex > 0 ||
                response.statusCode == 409 && lease != null)) {
          cursors
            ..clear()
            ..add(null);
          pageIndex = 0;
          cursorBase = 0;
          _load(retried: true);
          return;
        }
        setState(() {
          loading = false;
          error = switch (response.statusCode) {
            413 => 'resourceLimit',
            429 => 'busy',
            504 => 'timeout',
            _ => 'unavailable',
          };
        });
        return;
      }
      final result = lightweight
          ? ProviderPage.parseLight(response.body)
          : ProviderPage.parse(response.body);
      setState(() {
        page = result;
        pageRevision = response.headers['etag'];
        composition = result.composition;
        loading = false;
        if (!result.composition.showsDomains) domain = null;
      });
      widget.onSectors?.call(result.composition.installedSectors);
      if (restoreProviderFocus) {
        restoreProviderFocus = false;
        WidgetsBinding.instance.addPostFrameCallback((_) {
          if (!mounted || requestEpoch != epoch) return;
          if (returnFocus.context != null) {
            returnFocus.requestFocus();
            Scrollable.ensureVisible(returnFocus.context!);
          }
        });
      }
      if (result.leaseRefreshToken != null) {
        poll = Timer.periodic(
          const Duration(seconds: 30),
          (_) => _refreshLease(),
        );
      }
    } on AuthenticationException catch (e) {
      if (mounted && requestEpoch == epoch) {
        setState(() {
          loading = false;
          error = e.reason == AuthFailure.expired ? 'expired' : 'unauthorized';
          page = null;
        });
      }
    } catch (_) {
      if (mounted && requestEpoch == epoch) {
        setState(() {
          loading = false;
          error = 'unavailable';
        });
      }
    }
  }

  Future<void> _refreshLease() async {
    final token = page?.leaseRefreshToken;
    if (polling ||
        token == null ||
        !authorized ||
        tab != 0 ||
        selectedProvider != null) {
      return;
    }
    final requestEpoch = epoch;
    polling = true;
    try {
      final response = await widget.authenticationService.registryRequest(
        '/api/v1/registry/providers/lease-status',
        {'leaseRefreshToken': token},
      );
      if (!mounted) return;
      if (response.statusCode == 403) {
        _discardPage('unauthorized');
        return;
      }
      if (requestEpoch != epoch) return;
      if (response.statusCode == 200) {
        final refreshed = LeaseRefreshResponse.parse(response.body);
        final old = page!;
        final ids = old.items.map((e) => e.providerId).toSet();
        if (refreshed.statuses.keys.toSet().containsAll(ids) &&
            refreshed.statuses.length == ids.length) {
          setState(() {
            page = ProviderPage(
              old.composition,
              old.items
                  .map((e) => e.withLease(refreshed.statuses[e.providerId]!))
                  .toList(),
              old.nextCursor,
              old.leaseRefreshToken,
            );
            leaseError = null;
          });
        } else {
          setState(() => leaseError = 'unavailable');
        }
      } else if (response.statusCode == 409 || response.statusCode == 422) {
        // A conflict can mean the page's authorization scope changed.
        _discardPage('unavailable', refreshRequired: true);
      } else {
        setState(() => leaseError = 'unavailable');
        if (response.statusCode == 410 ||
            response.statusCode == 429 ||
            response.statusCode == 503) {
          poll?.cancel();
        }
      }
    } catch (_) {
      if (mounted && requestEpoch == epoch && authorized) {
        setState(() => leaseError = 'unavailable');
      }
    } finally {
      polling = false;
    }
  }

  String _message(AppLocalizations s, String? code) => switch (code) {
    'unauthorized' => s.registryUnauthorized,
    'expired' => s.sessionExpired,
    'resourceLimit' => s.registryResourceLimit,
    'busy' => s.registryBusy,
    'timeout' => s.registryTimeout,
    _ => s.registryUnavailable,
  };

  double get _filterWidth =>
      174 *
      (MediaQuery.textScalerOf(context).scale(16) / 16).clamp(
        1,
        double.infinity,
      );

  Widget _choice(
    String label,
    String? value,
    List<(String?, String)> choices,
    ValueChanged<String?> changed,
  ) => SizedBox(
    width: _filterWidth,
    child: DropdownButtonFormField<String?>(
      initialValue: value,
      isExpanded: true,
      decoration: InputDecoration(
        labelText: label,
        border: const OutlineInputBorder(),
        isDense: true,
      ),
      items: choices
          .map((e) => DropdownMenuItem<String?>(value: e.$1, child: Text(e.$2)))
          .toList(),
      onChanged: changed,
    ),
  );

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    final composition = this.composition;
    final showDomain = composition?.showsDomains == true;
    return LayoutBuilder(
      builder: (context, constraints) {
        final width = constraints.maxWidth - StudioLayout.margin * 2;
        final scale = MediaQuery.textScalerOf(context).scale(14) / 14;
        final useTable = width >= 820 * scale.clamp(1, double.infinity);
        final compact = StudioLayout.desktop(context);
        const actionWidth = 40.0;
        const widths = [0.38, 0.12, 0.14, 0.12, 0.24];
        final headers = [
          s.columnProvider,
          s.columnOrigin,
          s.columnPublication,
          s.columnLease,
          s.columnLastUpdated,
        ];
        Widget cell(int i, Widget child) => Container(
          width: (width - actionWidth) * widths[i],
          alignment: AlignmentDirectional.centerStart,
          padding: const EdgeInsets.symmetric(
            horizontal: StudioLayout.gap,
            vertical: StudioLayout.small,
          ),
          child: child,
        );
        final filterSpace =
            (showDomain ? 4 : 3) * (_filterWidth + StudioLayout.section) +
            132 +
            StudioLayout.section;
        return DefaultTabController(
          length: 3,
          child: SingleChildScrollView(
            controller: scroll,
            child: Padding(
              padding: const EdgeInsets.all(StudioLayout.margin),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    s.registry,
                    style: Theme.of(context).textTheme.headlineMedium,
                  ),
                  if (selectedProvider == null && tab != 2) ...[
                    const SizedBox(height: 4),
                    Text(tab == 1 ? s.approvalIntro : s.registryIntro),
                  ],
                  const SizedBox(height: StudioLayout.small),
                  TabBar(
                    isScrollable: true,
                    tabAlignment: TabAlignment.start,
                    onTap: (value) {
                      if (tab == value) return;
                      setState(() {
                        tab = value;
                        returnProviderId = null;
                        restoreProviderFocus = false;
                        selectedProvider = null;
                      });
                      if (value == 0) {
                        _load();
                      } else {
                        epoch++;
                        poll?.cancel();
                      }
                    },
                    tabs: [
                      Tab(
                        height: StudioLayout.tabHeight(context),
                        text: s.providers,
                      ),
                      Tab(
                        height: StudioLayout.tabHeight(context),
                        text: s.approvals,
                      ),
                      Tab(
                        height: StudioLayout.tabHeight(context),
                        text: s.triage,
                      ),
                    ],
                  ),
                  const SizedBox(height: StudioLayout.section),
                  if (tab == 1)
                    Approvals(authentication: widget.authenticationService)
                  else if (tab == 2)
                    Triage(authentication: widget.authenticationService)
                  else if (selectedProvider != null)
                    ProviderDetailScreen(
                      key: ValueKey(selectedProvider!.providerId),
                      authenticationService: widget.authenticationService,
                      providerId: selectedProvider!.providerId,
                      initialRevision: pageRevision,
                      visibility: visibility,
                      showDomains: showDomain,
                      onBack: _backToProviders,
                      onDenied: () {
                        if (mounted) _discardPage('unauthorized');
                      },
                    )
                  else ...[
                    Wrap(
                      spacing: StudioLayout.section,
                      runSpacing: StudioLayout.gap,
                      crossAxisAlignment: WrapCrossAlignment.center,
                      children: [
                        SizedBox(
                          width: width < 600 || scale > 1.2
                              ? width
                              : (width - filterSpace).clamp(240, width),
                          child: TextField(
                            controller: search,
                            inputFormatters: [
                              LengthLimitingTextInputFormatter(128),
                            ],
                            decoration: InputDecoration(
                              labelText: s.searchProviders,
                              prefixIcon: const Icon(Icons.search),
                              border: const OutlineInputBorder(),
                              isDense: true,
                            ),
                            onChanged: (_) {
                              epoch++;
                              poll?.cancel();
                              debounce?.cancel();
                              debounce = Timer(
                                const Duration(milliseconds: 350),
                                _reset,
                              );
                            },
                          ),
                        ),
                        _choice(
                          s.columnOrigin,
                          origin,
                          [
                            (null, s.allOrigins),
                            ('NATIVE', s.originNative),
                            ('OPENAPI', s.originOpenApi),
                            ('MCP', s.originMcp),
                            ('A2A', s.originA2a),
                          ],
                          (v) {
                            setState(() => origin = v);
                            _reset();
                          },
                        ),
                        if (showDomain)
                          _choice(
                            s.columnDomain,
                            domain,
                            [
                              (null, s.allDomains),
                              ...composition!.installedSectors.map(
                                (e) => (e, domainLabel(s, e)),
                              ),
                              ('UNCLASSIFIED', s.domainUnclassified),
                            ],
                            (v) {
                              setState(() => domain = v);
                              _reset();
                            },
                          ),
                        _choice(
                          s.columnLease,
                          lease,
                          [
                            (null, s.allStatuses),
                            ...LeaseStatus.values.map(
                              (e) => (e.name.toUpperCase(), leaseLabel(s, e)),
                            ),
                          ],
                          (v) {
                            setState(() => lease = v);
                            _reset();
                          },
                        ),
                        _choice(
                          s.visibility,
                          visibility.name.toUpperCase(),
                          [
                            ('CURRENT', s.publicationCurrent),
                            ('WITHDRAWN', s.publicationWithdrawn),
                          ],
                          (v) {
                            setState(
                              () => visibility = v == 'WITHDRAWN'
                                  ? PublicationVisibility.withdrawn
                                  : PublicationVisibility.current,
                            );
                            _reset();
                          },
                        ),
                        OutlinedButton.icon(
                          onPressed: _reset,
                          icon: const Icon(Icons.refresh),
                          label: Text(s.refresh),
                        ),
                      ],
                    ),
                    const SizedBox(height: StudioLayout.section),
                    if (loading && page == null)
                      Center(
                        child: CircularProgressIndicator(
                          semanticsLabel: s.loadingProviders,
                        ),
                      ),
                    if (error != null)
                      Padding(
                        padding: const EdgeInsets.only(bottom: 12),
                        child: Text(_message(s, error)),
                      ),
                    if (leaseError != null)
                      Padding(
                        padding: const EdgeInsets.only(bottom: 12),
                        child: Text(s.leaseRefreshUnavailable),
                      ),
                    if (page != null && page!.items.isEmpty && !loading)
                      Text(
                        search.text.isEmpty &&
                                origin == null &&
                                domain == null &&
                                lease == null &&
                                visibility == PublicationVisibility.current
                            ? (widget.authenticationService.administrator ? s.emptyProviders : s.grantEmpty)
                            : s.noMatchingProviders,
                      ),
                    if (page != null && page!.items.isEmpty && !loading &&
                        !widget.authenticationService.administrator &&
                        search.text.isEmpty && origin == null && domain == null &&
                        lease == null && visibility == PublicationVisibility.current)
                      TextButton.icon(
                        icon: const Icon(Icons.refresh),
                        label: Text(s.usersCheckAccess),
                        onPressed: () async {
                          try {
                            await widget.authenticationService.refreshOrdinarySession();
                            if (mounted && authorized) await _load();
                          } catch (_) {
                            if (mounted) {
                              _discardPage('unavailable', refreshRequired: true);
                            }
                          }
                        },
                      ),
                    if (page != null && page!.items.isNotEmpty && !useTable)
                      for (final provider in page!.items)
                        SizedBox(
                          width: double.infinity,
                          child: Card(
                            child: InkWell(
                              focusNode: provider.providerId == returnProviderId
                                  ? returnFocus
                                  : null,
                              onTap:
                                  loading ||
                                      error != null ||
                                      debounce?.isActive == true
                                  ? null
                                  : () => _openProvider(provider),
                              child: Semantics(
                                button: true,
                                label: s.openProvider(
                                  provider.displayName == provider.providerId
                                      ? s.providerReference(provider.providerId)
                                      : provider.displayName,
                                ),
                                child: Padding(
                                  padding: const EdgeInsets.all(
                                    StudioLayout.section,
                                  ),
                                  child: Column(
                                    crossAxisAlignment:
                                        CrossAxisAlignment.start,
                                    children: [
                                      Text(
                                        provider.displayName ==
                                                provider.providerId
                                            ? s.providerReference(
                                                provider.providerId,
                                              )
                                            : provider.displayName,
                                        style: Theme.of(
                                          context,
                                        ).textTheme.titleMedium,
                                      ),
                                      if (provider.description != null)
                                        Text(provider.description!),
                                      if (provider.origins.isNotEmpty)
                                        Text(
                                          provider.origins
                                              .map(
                                                (origin) =>
                                                    originLabel(s, origin),
                                              )
                                              .join(' · '),
                                        ),
                                      const SizedBox(height: 8),
                                      Wrap(
                                        spacing: StudioLayout.section,
                                        runSpacing: 8,
                                        children: [
                                          registryBadge(
                                            provider.publicationState ==
                                                    PublicationVisibility
                                                        .current
                                                ? s.publicationCurrent
                                                : s.publicationWithdrawn,
                                          ),
                                          leaseIndicator(
                                            s,
                                            provider.leaseStatus,
                                          ),
                                          if (provider.lastUpdated != null)
                                            Text(
                                              _registryTime(
                                                s,
                                                provider.lastUpdated!,
                                              ),
                                            ),
                                        ],
                                      ),
                                    ],
                                  ),
                                ),
                              ),
                            ),
                          ),
                        ),
                    if (page != null && page!.items.isNotEmpty && useTable)
                      Column(
                        children: [
                          Container(
                            constraints: const BoxConstraints(
                              minHeight: StudioLayout.heading,
                            ),
                            color: const Color(0xFFF4F7F9),
                            child: Row(
                              children: [
                                for (var i = 0; i < headers.length; i++)
                                  cell(
                                    i,
                                    Text(
                                      headers[i],
                                      style: const TextStyle(
                                        fontWeight: FontWeight.w700,
                                      ),
                                    ),
                                  ),
                                const SizedBox(width: actionWidth),
                              ],
                            ),
                          ),
                          for (final provider in page!.items)
                            Container(
                              constraints: BoxConstraints(
                                minHeight: compact
                                    ? StudioLayout.row
                                    : kMinInteractiveDimension,
                              ),
                              decoration: const BoxDecoration(
                                border: Border(
                                  bottom: BorderSide(color: Color(0xFFE0E5E8)),
                                ),
                              ),
                              child: InkWell(
                                focusNode:
                                    provider.providerId == returnProviderId
                                    ? returnFocus
                                    : null,
                                onTap:
                                    loading ||
                                        error != null ||
                                        debounce?.isActive == true
                                    ? null
                                    : () => _openProvider(provider),
                                child: Semantics(
                                  button: true,
                                  label: s.openProvider(
                                    provider.displayName == provider.providerId
                                        ? s.providerReference(
                                            provider.providerId,
                                          )
                                        : provider.displayName,
                                  ),
                                  child: Row(
                                    children: [
                                      cell(
                                        0,
                                        Column(
                                          crossAxisAlignment:
                                              CrossAxisAlignment.start,
                                          children: [
                                            Text(
                                              provider.displayName ==
                                                      provider.providerId
                                                  ? s.providerReference(
                                                      provider.providerId,
                                                    )
                                                  : provider.displayName,
                                              style: const TextStyle(
                                                fontWeight: FontWeight.w600,
                                              ),
                                            ),
                                            if (provider.description != null)
                                              Text(provider.description!),
                                          ],
                                        ),
                                      ),
                                      cell(
                                        1,
                                        Text(
                                          provider.origins
                                              .map(
                                                (origin) =>
                                                    originLabel(s, origin),
                                              )
                                              .join(' · '),
                                        ),
                                      ),
                                      cell(
                                        2,
                                        registryBadge(
                                          provider.publicationState ==
                                                  PublicationVisibility.current
                                              ? s.publicationCurrent
                                              : s.publicationWithdrawn,
                                        ),
                                      ),
                                      cell(
                                        3,
                                        leaseIndicator(s, provider.leaseStatus),
                                      ),
                                      cell(
                                        4,
                                        Tooltip(
                                          message:
                                              provider.lastUpdated
                                                  ?.toUtc()
                                                  .toIso8601String() ??
                                              s.usersUnavailable,
                                          child: Text(
                                            provider.lastUpdated == null
                                                ? s.usersUnavailable
                                                : _registryTime(
                                                    s,
                                                    provider.lastUpdated!,
                                                  ),
                                            softWrap: true,
                                          ),
                                        ),
                                      ),
                                      const SizedBox(
                                        width: actionWidth,
                                        child: Icon(Icons.chevron_right),
                                      ),
                                    ],
                                  ),
                                ),
                              ),
                            ),
                        ],
                      ),
                    const SizedBox(height: StudioLayout.section),
                    SizedBox(
                      width: double.infinity,
                      child: Wrap(
                        alignment: WrapAlignment.spaceBetween,
                        runSpacing: StudioLayout.gap,
                        crossAxisAlignment: WrapCrossAlignment.center,
                        children: [
                          Wrap(
                            spacing: StudioLayout.section,
                            crossAxisAlignment: WrapCrossAlignment.center,
                            children: [
                              Text(s.pageSize),
                              DropdownButton<int>(
                                isDense: compact,
                                value: pageSize,
                                items: [16, 32, 64]
                                    .map(
                                      (e) => DropdownMenuItem(
                                        value: e,
                                        child: Text('$e'),
                                      ),
                                    )
                                    .toList(),
                                onChanged: (v) {
                                  if (v != null) {
                                    setState(() => pageSize = v);
                                    _reset();
                                  }
                                },
                              ),
                            ],
                          ),
                          Wrap(
                            spacing: StudioLayout.section,
                            runSpacing: StudioLayout.gap,
                            crossAxisAlignment: WrapCrossAlignment.center,
                            children: [
                              OutlinedButton.icon(
                                onPressed: pageIndex > cursorBase
                                    ? () {
                                        setState(() => pageIndex--);
                                        _load();
                                      }
                                    : null,
                                icon: const Icon(Icons.chevron_left),
                                label: Text(s.usersPrevious),
                              ),
                              Text(s.pageNumber(pageIndex + 1)),
                              OutlinedButton.icon(
                                onPressed: page?.nextCursor != null && !loading
                                    ? () {
                                        if (cursors.length ==
                                            pageIndex - cursorBase + 1) {
                                          cursors.add(page!.nextCursor);
                                          if (cursors.length > 32) {
                                            cursors.removeAt(0);
                                            cursorBase++;
                                          }
                                        }
                                        setState(() => pageIndex++);
                                        _load();
                                      }
                                    : null,
                                iconAlignment: IconAlignment.end,
                                icon: const Icon(Icons.chevron_right),
                                label: Text(s.usersNext),
                              ),
                            ],
                          ),
                        ],
                      ),
                    ),
                  ],
                ],
              ),
            ),
          ),
        );
      },
    );
  }

  @override
  void dispose() {
    epoch++;
    debounce?.cancel();
    poll?.cancel();
    search.dispose();
    scroll.dispose();
    returnFocus.dispose();
    widget.authenticationService.removeListener(_sessionChanged);
    super.dispose();
  }
}
