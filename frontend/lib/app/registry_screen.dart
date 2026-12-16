// SPDX-License-Identifier: Apache-2.0
import 'dart:async';
import 'package:flutter/services.dart';
import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import '../auth/auth_service.dart';
import '../l10n/app_localizations.dart';
import 'registry_models.dart';

class RegistryScreen extends StatefulWidget {
  const RegistryScreen({super.key, required this.authenticationService});
  final AuthenticationService authenticationService;
  @override
  State<RegistryScreen> createState() => _RegistryScreenState();
}

class _RegistryScreenState extends State<RegistryScreen> {
  final search = TextEditingController();
  Timer? debounce, poll;
  ProviderPage? page;
  String? origin, domain, lease;
  PublicationVisibility visibility = PublicationVisibility.current;
  int pageSize = 16, pageIndex = 0, cursorBase = 0, epoch = 0, tab = 0;
  final cursors = <String?>[null];
  String? error, leaseError;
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

  bool get authorized =>
      widget.authenticationService.authenticated &&
      (widget.authenticationService.administrator
          ? !widget.authenticationService.administratorBootstrap &&
                widget.authenticationService.administratorNavigation.contains(
                  'registry',
                )
          : widget.authenticationService.accountState == 'ACTIVE' &&
                widget.authenticationService.registryRead);

  void _sessionChanged() {
    if (!authorized && mounted) _discardPage('unauthorized');
  }

  void _discardPage(String reason, {bool refreshRequired = false}) {
    epoch++;
    debounce?.cancel();
    poll?.cancel();
    setState(() {
      page = null;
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

  Future<void> _load() async {
    if (!authorized || tab != 0 || selectedProvider != null) return;
    poll?.cancel();
    final requestEpoch = ++epoch;
    setState(() {
      loading = true;
      error = null;
      leaseError = null;
    });
    try {
      final response = await widget.authenticationService.registryRequest(
        '/api/v1/registry/providers/search',
        ProviderSearchCriteria(
          query: search.text.trim(),
          origin: origin,
          domain: domain,
          leaseStatus: lease,
          visibility: visibility,
          pageSize: pageSize,
          cursor: cursors[pageIndex - cursorBase],
        ).toJson(),
      );
      if (!mounted) return;
      if (response.statusCode == 403) {
        _discardPage('unauthorized');
        return;
      }
      if (requestEpoch != epoch) return;
      if (response.statusCode != 200) {
        if (response.statusCode == 422 && pageIndex > 0) {
          cursors
            ..clear()
            ..add(null);
          pageIndex = 0;
          cursorBase = 0;
          _load();
          return;
        }
        setState(() {
          loading = false;
          error = switch (response.statusCode) {
            429 || 413 => 'limited',
            _ => 'unavailable',
          };
        });
        return;
      }
      final result = ProviderPage.parse(response.body);
      setState(() {
        page = result;
        loading = false;
        if (!result.composition.showsDomains) domain = null;
      });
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
    'limited' => s.registryLimited,
    _ => s.registryUnavailable,
  };

  String _leaseLabel(AppLocalizations s, LeaseStatus value) => switch (value) {
    LeaseStatus.active => s.leaseActive,
    LeaseStatus.expiring => s.leaseExpiring,
    LeaseStatus.expired => s.leaseExpired,
    LeaseStatus.unknown => s.leaseUnknown,
  };
  Color _leaseColor(LeaseStatus value) => switch (value) {
    LeaseStatus.active => Colors.green.shade700,
    LeaseStatus.expiring => Colors.orange.shade700,
    LeaseStatus.expired => Colors.red.shade700,
    LeaseStatus.unknown => Colors.grey.shade600,
  };
  String _origin(AppLocalizations s, String value) => switch (value) {
    'NATIVE' => s.originNative,
    'OPENAPI' => s.originOpenApi,
    'MCP' => s.originMcp,
    'A2A' => s.originA2a,
    _ => value,
  };
  String _domain(AppLocalizations s, String value) => switch (value) {
    'BANKING' => s.domainBanking,
    'INSURANCE' => s.domainInsurance,
    'MANUFACTURING' => s.domainManufacturing,
    _ => s.domainUnclassified,
  };

  Widget _badge(String label) => Container(
    padding: const EdgeInsets.symmetric(horizontal: 9, vertical: 4),
    decoration: BoxDecoration(
      color: const Color(0xFFE7F3F4),
      borderRadius: BorderRadius.circular(12),
    ),
    child: Text(label, style: const TextStyle(fontSize: 12)),
  );

  Widget _choice(
    String label,
    String? value,
    List<(String?, String)> choices,
    ValueChanged<String?> changed,
  ) => SizedBox(
    width: 174,
    child: DropdownButtonFormField<String?>(
      initialValue: value,
      isExpanded: true,
      decoration: InputDecoration(
        labelText: label,
        border: const OutlineInputBorder(),
        isDense: true,
      ),
      items: choices
          .map(
            (e) => DropdownMenuItem<String?>(
              value: e.$1,
              child: Text(e.$2, overflow: TextOverflow.ellipsis),
            ),
          )
          .toList(),
      onChanged: changed,
    ),
  );

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    final composition = page?.composition;
    final showDomain = composition?.showsDomains == true;
    return LayoutBuilder(
      builder: (context, constraints) {
        final width = constraints.maxWidth - 48;
        final minTable = showDomain ? 960.0 : 780.0;
        final tableWidth = width < minTable ? minTable : width;
        final widths = showDomain
            ? [0.14, 0.30, 0.22, 0.17, 0.17]
            : [0.17, 0.35, 0.27, 0.21];
        final contentWidth = tableWidth - 36;
        final headers = [
          s.columnLease,
          s.columnProvider,
          s.columnOrigin,
          if (showDomain) s.columnDomain,
          s.columnLastUpdated,
        ];
        Widget cell(int i, Widget child) => SizedBox(
          width: contentWidth * widths[i],
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 10),
            child: child,
          ),
        );
        return DefaultTabController(
          length: 3,
          child: SingleChildScrollView(
            child: Padding(
              padding: const EdgeInsets.all(24),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    s.registry,
                    style: Theme.of(context).textTheme.headlineMedium,
                  ),
                  const SizedBox(height: 12),
                  TabBar(
                    isScrollable: true,
                    tabAlignment: TabAlignment.start,
                    onTap: (value) {
                      setState(() {
                        tab = value;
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
                      Tab(text: s.providers),
                      Tab(text: s.approvals),
                      Tab(text: s.triage),
                    ],
                  ),
                  const SizedBox(height: 20),
                  if (tab != 0)
                    Text(s.destinationPending)
                  else if (selectedProvider != null)
                    Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        TextButton.icon(
                          onPressed: () {
                            setState(() => selectedProvider = null);
                            _load();
                          },
                          icon: const Icon(Icons.arrow_back),
                          label: Text(s.providers),
                        ),
                        Text(
                          selectedProvider!.providerId,
                          overflow: TextOverflow.ellipsis,
                        ),
                        Text(s.providerDetailsPending),
                      ],
                    )
                  else ...[
                    Wrap(
                      spacing: 16,
                      runSpacing: 16,
                      crossAxisAlignment: WrapCrossAlignment.center,
                      children: [
                        SizedBox(
                          width: width < 600
                              ? width
                              : width > 1300
                              ? width - 920
                              : 290,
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
                                (e) => (e, _domain(s, e)),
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
                              (e) => (e.name.toUpperCase(), _leaseLabel(s, e)),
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
                            ('CURRENT', s.currentProviders),
                            ('WITHDRAWN', s.withdrawnProviders),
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
                    const SizedBox(height: 24),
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
                            ? s.emptyProviders
                            : s.noMatchingProviders,
                      ),
                    if (page != null && page!.items.isNotEmpty)
                      SingleChildScrollView(
                        scrollDirection: Axis.horizontal,
                        child: SizedBox(
                          width: tableWidth,
                          child: Column(
                            children: [
                              Container(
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
                                    const SizedBox(width: 36),
                                  ],
                                ),
                              ),
                              for (final provider in page!.items)
                                InkWell(
                                  onTap: loading || error != null
                                      ? null
                                      : () {
                                          epoch++;
                                          poll?.cancel();
                                          setState(
                                            () => selectedProvider = provider,
                                          );
                                        },
                                  child: Semantics(
                                    button: true,
                                    label: s.openProvider(provider.displayName),
                                    child: Row(
                                      children: [
                                        cell(
                                          0,
                                          Tooltip(
                                            message: _leaseLabel(
                                              s,
                                              provider.leaseStatus,
                                            ),
                                            child: Row(
                                              children: [
                                                Icon(
                                                  Icons.circle,
                                                  size: 12,
                                                  color: _leaseColor(
                                                    provider.leaseStatus,
                                                  ),
                                                ),
                                                const SizedBox(width: 8),
                                                Flexible(
                                                  child: Text(
                                                    _leaseLabel(
                                                      s,
                                                      provider.leaseStatus,
                                                    ),
                                                  ),
                                                ),
                                              ],
                                            ),
                                          ),
                                        ),
                                        cell(
                                          1,
                                          Tooltip(
                                            message:
                                                '${provider.displayName}\n${provider.providerId}',
                                            child: Text(
                                              provider.displayName,
                                              overflow: TextOverflow.ellipsis,
                                            ),
                                          ),
                                        ),
                                        cell(
                                          2,
                                          Wrap(
                                            spacing: 4,
                                            runSpacing: 4,
                                            children: provider.origins
                                                .map(
                                                  (e) => _badge(_origin(s, e)),
                                                )
                                                .toList(),
                                          ),
                                        ),
                                        if (showDomain)
                                          cell(
                                            3,
                                            Wrap(
                                              spacing: 4,
                                              runSpacing: 4,
                                              children:
                                                  (provider.domains.isEmpty
                                                          ? ['UNCLASSIFIED']
                                                          : provider.domains)
                                                      .map(
                                                        (e) => _badge(
                                                          _domain(s, e),
                                                        ),
                                                      )
                                                      .toList(),
                                            ),
                                          ),
                                        cell(
                                          showDomain ? 4 : 3,
                                          Tooltip(
                                            message:
                                                provider.lastUpdated
                                                    ?.toIso8601String() ??
                                                s.usersUnavailable,
                                            child: Text(
                                              provider.lastUpdated == null
                                                  ? s.usersUnavailable
                                                  : DateFormat.yMMMd()
                                                        .add_jm()
                                                        .format(
                                                          provider.lastUpdated!
                                                              .toLocal(),
                                                        ),
                                              overflow: TextOverflow.ellipsis,
                                            ),
                                          ),
                                        ),
                                        const SizedBox(
                                          width: 36,
                                          child: Icon(Icons.chevron_right),
                                        ),
                                      ],
                                    ),
                                  ),
                                ),
                            ],
                          ),
                        ),
                      ),
                    const SizedBox(height: 16),
                    Wrap(
                      spacing: 16,
                      runSpacing: 8,
                      crossAxisAlignment: WrapCrossAlignment.center,
                      children: [
                        Text(s.pageSize),
                        const SizedBox(width: 8),
                        DropdownButton<int>(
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
                        TextButton(
                          onPressed: pageIndex > cursorBase
                              ? () {
                                  setState(() => pageIndex--);
                                  _load();
                                }
                              : null,
                          child: Text(s.usersPrevious),
                        ),
                        Text(s.pageNumber(pageIndex + 1)),
                        TextButton(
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
                          child: Text(s.usersNext),
                        ),
                      ],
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
    widget.authenticationService.removeListener(_sessionChanged);
    super.dispose();
  }
}
