// SPDX-License-Identifier: Apache-2.0
import 'dart:convert';
import 'package:flutter/foundation.dart' show listEquals;
import 'package:flutter/material.dart';
import 'studio_theme.dart';
import 'package:flutter/services.dart';
import 'package:http/http.dart' as http;
import 'package:intl/intl.dart';

import '../auth/auth_service.dart';
import '../l10n/app_localizations.dart';
import 'validation_results.dart';
import 'provider_detail_models.dart';
import 'registry_models.dart';
import 'registry_presentation.dart';
import 'contract_functional_models.dart';
import 'contract_functional_view.dart';

class ProviderDetailScreen extends StatefulWidget {
  const ProviderDetailScreen({
    super.key,
    required this.authenticationService,
    required this.providerId,
    this.initialRevision,
    required this.visibility,
    required this.showDomains,
    required this.onBack,
    required this.onDenied,
  });

  final AuthenticationService authenticationService;
  final String providerId;
  final String? initialRevision;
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
  final sectionCursors = <String?>[null];
  final capabilityCursors = <String?>[null];
  final search = TextEditingController();
  String query = '';
  int capabilityFirst = 1;
  ProviderSectionPage? capabilities;
  ProviderSection contextual = ProviderSection.contracts;
  int? conceptIndex;
  bool showDetail = false;

  bool get nested =>
      section == ProviderSection.contracts ||
      section == ProviderSection.mapping;
  ProviderSection? get providerSection =>
      nested ? ProviderSection.capabilities : section;
  List<String?> get cursors => section == ProviderSection.capabilities
      ? capabilityCursors
      : sectionCursors;

  @override
  void dispose() {
    search.dispose();
    super.dispose();
  }

  int firstPage = 1, pageSize = 16, generation = 0;
  bool loading = true;
  int? errorStatus;
  String? correlationId;
  ContractFunctional? functionalContract;
  DetailRow? selectedContract;
  bool loadingContract = false;
  int? contractErrorStatus;
  int contractGeneration = 0;
  int rowGeneration = 0;
  String? revisionTag, selectedOfferingRevision;
  bool usingLightweight = false;
  List<Map<String, dynamic>> publications = const [];
  final publicationCursors = <String?>[null];
  String? publication, nextPublication;
  DetailRow? selectedCapability;
  bool filterOffering = false, filterCapability = false;
  String? wantedOffering, historyPublication, historyLabel;

  void _clearSelection() {
    if (nested) section = ProviderSection.capabilities;
    providerReferences = false;
    capabilities = null;
    capabilityCursors
      ..clear()
      ..add(null);
    capabilityFirst = 1;
    showDetail = false;
    wantedOffering = null;
    historyPublication = null;
    historyLabel = null;
    selectedCapability = null;
    selectedOfferingRevision = null;
    filterOffering = false;
    filterCapability = false;
  }

  String _publicationLabel(AppLocalizations s, Map<String, dynamic> item) {
    final kind = switch (item['origin']) {
      'OPENAPI' => s.detailApiVersion,
      'A2A' => s.contractAgentVersion,
      _ => s.detailContractVersion,
    };
    final version = item['declaredVersion'];
    final revision = item['registrationRevision'];
    final hashRevision = revision != null &&
        RegExp(r'^[a-fA-F0-9]{64}$').hasMatch(revision.toString());
    final duplicate =
        publications
            .where((other) => other['declaredVersion'] == version)
            .length >
        1;
    return [
      version == null ? s.detailVersionUnavailable : '$kind $version',
      if (item['origin'] != 'NATIVE' && revision != null && !hashRevision && revision != version)
        '${s.detailRegistrationRevision} $revision',
      if (version == null && !duplicate && publicationCursors.length == 1 && nextPublication == null)
        _time(s, DateTime.parse(item["at"])),
      if (duplicate ||
          publicationCursors.length > 1 ||
          nextPublication != null)
        '${s.detailPublished} ${_time(s, DateTime.parse(item["at"]))} · ${item["publicationId"].toString().substring(0, 8)}',
    ].join(' · ');
  }

  String _businessName(String? value, String unavailable) =>
      value == null || value.startsWith('Reference: ') ? unavailable : value;

  String _rowVersion(AppLocalizations s, DetailRow row) {
    final id =
        row.referenceFor(DetailField.publicationId) ??
        row.referenceFor(DetailField.eventId);
    final match = publications
        .where((item) => item['publicationId'] == id)
        .firstOrNull;
    if (match != null) {
      final label = _publicationLabel(s, match);
      final pin = row.referenceFor(DetailField.offeringRevision);
      if (pin != null &&
          providerSection == ProviderSection.capabilities &&
          (capabilities?.items
                      .where(
                        (other) =>
                            other.cells[2] == row.cells[2] &&
                            other.referenceFor(DetailField.publicationId) == id,
                      )
                      .length ??
                  0) >
              1) {
        return '$label · ${_compactReference(pin)}';
      }
      if (providerSection == ProviderSection.capabilities &&
          publications.length == 1 && nextPublication == null &&
          publicationCursors.length == 1) {
        return '';
      }
      return label;
    }
    final revision = row.referenceFor(DetailField.sourceRevision);
    return [
      if (revision != null && !RegExp(r'^[a-fA-F0-9]{64}$').hasMatch(revision))
        '${s.detailRegistrationRevision} $revision',
      if (id != null) id.substring(0, id.length.clamp(0, 8)),
    ].join(' · ');
  }

  Map<String, dynamic>? validationChecks;
  bool checkingPublication = false;

  String? get selectedPublication =>
      publication ??
      (publications.length == 1 &&
              nextPublication == null &&
              publicationCursors.length == 1
          ? publications.single['publicationId'] as String
          : null);

  Future<void> _validation(String id) async {
    if (validationChecks != null) {
      setState(() => validationChecks = null);
      return;
    }
    final request = generation;
    setState(() => checkingPublication = true);
    try {
      final response = await widget.authenticationService.registryRequest(
        '/api/v1/registry/providers/${widget.providerId}/publications-light/describe',
        {'publicationId': id},
        ifMatch: revisionTag,
      );
      if (!_accept(request, response)) return;
      final data = jsonDecode(response.body);
      if (revisionTag == null ||
          response.headers['etag'] != revisionTag ||
          data['providerId'] != widget.providerId ||
          data['publicationId'] != id ||
          selectedPublication != id) {
        throw const FormatException();
      }
      validationChecks = data['checks'] as Map<String, dynamic>;
    } on AuthenticationException catch (error) {
      _authenticationFailure(error);
    } catch (_) {
      if (_active(request)) _fail(503);
    } finally {
      if (_active(request)) setState(() => checkingPublication = false);
    }
  }

  Future<void> _publicationPage(
    int request,
    String? tag, [
    String? cursor,
  ]) async {
    final response = await widget.authenticationService.registryRequest(
      '/api/v1/registry/providers/${widget.providerId}/publications-light/search',
      {'pageSize': 16, 'cursor': ?cursor},
      ifMatch: tag,
    );
    if (_active(request) &&
        cursor != null &&
        (response.statusCode == 409 || response.statusCode == 422)) {
      await _refresh();
      return;
    }
    if (!_accept(request, response)) return;
    if (response.headers['etag'] != tag) throw const FormatException();
    final data = jsonDecode(response.body);
    if (data['providerId'] != widget.providerId) throw const FormatException();
    publications = List<Map<String, dynamic>>.from(data['items']);
    nextPublication = data['nextCursor'];
  }

  Future<void> _movePublications(bool forward) async {
    final request = ++generation;
    setState(() {
      _start(true);
      _clearSelection();
      publication = null;
    });
    final cursor = forward
        ? nextPublication
        : publicationCursors[publicationCursors.length - 2];
    try {
      await _publicationPage(request, revisionTag, cursor);
      if (_active(request) && errorStatus == null) {
        if (forward) {
          publicationCursors.add(cursor);
        } else {
          publicationCursors.removeLast();
        }
        await _loadSection();
      }
    } on AuthenticationException catch (error) {
      _authenticationFailure(error);
    } catch (_) {
      if (_active(request)) _fail(503);
    }
  }

  final loadedRows = <String>{};
  final loadingRows = <String>{};
  late final VoidCallback _onDenied;

  String get visibility => widget.visibility.name.toUpperCase();

  @override
  void initState() {
    super.initState();
    _onDenied = widget.onDenied;
    _refresh(initial: true);
  }

  bool _active(int request) =>
      mounted &&
      request == generation &&
      widget.authenticationService.canReadRegistry;

  void _start(bool resetPaging) {
    checkingPublication = false;
    validationChecks = null;
    contractGeneration++;
    referencesFor = null;
    conceptIndex = null;
    rowGeneration++;
    loadingRows.clear();
    loadedRows.clear();
    functionalContract = null;
    selectedContract = null;
    loadingContract = false;
    contractErrorStatus = null;
    loading = true;
    page = null;
    errorStatus = null;
    correlationId = null;
    if (resetPaging) {
      if (section == ProviderSection.capabilities) {
        capabilityFirst = 1;
      } else {
        firstPage = 1;
      }
      cursors
        ..clear()
        ..add(null);
    }
  }

  Future<void> _refresh({
    http.Response? missingResponse,
    bool initial = false,
  }) async {
    final missing = missingResponse == null ? null : section;
    final request = ++generation;
    setState(() {
      detail = null;
      _clearSelection();
      publications = const [];
      nextPublication = null;
      publication = null;
      publicationCursors
        ..clear()
        ..add(null);
      revisionTag = null;
      loadedRows.clear();
      _start(true);
    });
    try {
      var lightweight = true;
      var response = await widget.authenticationService.readProviderLight(
        widget.providerId,
        visibility: visibility,
        ifMatch: initial ? widget.initialRevision : null,
      );
      if (lightweight && response.statusCode == 404 && _active(request)) {
        lightweight = false;
        response = await widget.authenticationService.readProvider(
          widget.providerId,
          visibility,
        );
      }
      if (initial && response.statusCode == 409 && _active(request)) {
        await _refresh();
        return;
      }
      if (!_accept(request, response)) return;
      final summary = lightweight
          ? ProviderDetail.parseLight(response.body, widget.providerId)
          : ProviderDetail.parse(
              response.body,
              widget.providerId,
              widget.visibility,
            );
      if (lightweight &&
          jsonDecode(response.body)['publicationSelector'] == true) {
        await _publicationPage(request, response.headers['etag']);
        if (!_active(request) || errorStatus != null) return;
      }
      final available = _providerTabs(summary);
      final selected = available.contains(section)
          ? section
          : available.firstOrNull;
      setState(() {
        detail = summary;
        usingLightweight = lightweight;
        revisionTag = response.headers['etag'];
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
    final lightweight = usingLightweight;
    final providerHistory = lightweight && selected == ProviderSection.history;
    if (lightweight &&
        selected != ProviderSection.capabilities &&
        selected != ProviderSection.instances &&
        !providerHistory &&
        selectedOfferingRevision == null) {
      setState(() => loading = false);
      return;
    }
    final cursor = cursors.last;
    try {
      final route = providerHistory
          ? 'history-events-light'
          : lightweight
          ? '${selected.route}-light'
          : selected.route;
      final response = await widget.authenticationService.registryRequest(
        '/api/v1/registry/providers/${widget.providerId}/$route/${lightweight
            ? 'search'
            : selected == ProviderSection.contracts
            ? 'functional-search'
            : 'search'}',
        providerHistory
            ? {
                'pageSize': pageSize,
                'cursor': ?cursor,
                'publicationId': ?(historyPublication ?? publication),
                if (filterCapability)
                  'capabilityIri': selectedCapability!.referenceFor(
                    DetailField.capability,
                  ),
              }
            : {
                'visibility': visibility,
                'language': 'en',
                if (lightweight &&
                    selected == ProviderSection.capabilities &&
                    query.isNotEmpty)
                  'query': query,
                'pageSize': pageSize,
                if (lightweight &&
                    (selected == ProviderSection.capabilities ||
                        selected == ProviderSection.instances))
                  'publicationId': ?publication,
                if (lightweight &&
                    selected != ProviderSection.capabilities &&
                    (selected != ProviderSection.instances || filterOffering))
                  'offeringRevisionIri': selectedOfferingRevision,
                'cursor': ?cursor,
              },
        ifMatch: revisionTag,
      );
      if (_active(request)) {
        final runtimeConflict =
            response.statusCode == 409 &&
            selected == ProviderSection.instances &&
            response.body.contains('"PROVIDER_RUNTIME_CHANGED"');
        if (runtimeConflict && !recovering) {
          await _loadSection(resetPaging: true, recovering: true);
          return;
        }
        if (response.statusCode == 404 ||
            response.statusCode == 409 && !runtimeConflict) {
          await _refresh(
            missingResponse: response.statusCode == 404 ? response : null,
          );
          return;
        }
        if (!recovering && response.statusCode == 422 && cursor != null) {
          await _loadSection(resetPaging: true, recovering: true);
          return;
        }
      }
      if (!_accept(request, response)) return;
      if (revisionTag != null && response.headers['etag'] != revisionTag) {
        await _refresh();
        return;
      }
      final result = lightweight
          ? ProviderSectionPage.parseLight(
              response.body,
              widget.providerId,
              selected,
            )
          : ProviderSectionPage.parse(
              response.body,
              widget.providerId,
              selected,
            );
      if (lightweight &&
          selected == ProviderSection.mapping &&
          result.items.any(
            (row) =>
                row.referenceFor(DetailField.offeringRevision) !=
                selectedOfferingRevision,
          )) {
        throw const FormatException();
      }
      setState(() {
        page = result;
        if (selected == ProviderSection.capabilities) capabilities = result;
        loading = false;
      });
      if (selected == ProviderSection.contracts &&
          result.items.length == 1 &&
          result.nextCursor == null &&
          cursors.length == 1) {
        _selectContract(result.items.first);
      }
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

  List<ProviderSection> _providerTabs(ProviderDetail? detail) => [
    for (final item in [
      ProviderSection.capabilities,
      ProviderSection.instances,
      ProviderSection.history,
    ])
      if (detail?.sections.contains(item) == true) item,
  ];

  void _select(ProviderSection selected) {
    if (selected == providerSection) return;
    wantedOffering = null;
    if (selectedCapability == null) showDetail = false;
    section = selected;
    if (selected == ProviderSection.capabilities && capabilities != null) {
      if (selectedCapability != null && showDetail) {
        _openContext(contextual);
      } else {
        _showMaster();
      }
      return;
    }
    _loadSection(resetPaging: selected != ProviderSection.capabilities);
  }

  void _showMaster() {
    generation++;
    setState(() {
      section = ProviderSection.capabilities;
      _start(false);
      wantedOffering = null;
      showDetail = false;
      page = capabilities;
      loading = false;
    });
  }

  void _openContext(ProviderSection tab) {
    contextual = tab;
    section = tab;
    _loadSection(resetPaging: true);
  }

  void _searchCapabilities(String value) {
    query = value.trim();
    _clearSelection();
    _loadSection(resetPaging: true);
  }

  void _moveCapabilities(String? cursor) {
    if (cursor == null) {
      capabilityCursors.removeLast();
    } else {
      capabilityCursors.add(cursor);
      if (capabilityCursors.length > 32) {
        capabilityCursors.removeAt(0);
        capabilityFirst++;
      }
    }
    section = ProviderSection.capabilities;
    selectedCapability = null;
    selectedOfferingRevision = null;
    wantedOffering = null;
    filterOffering = filterCapability = showDetail = false;
    capabilities = null;
    _loadSection();
  }

  Future<void> _selectCapability(DetailRow row) async {
    final offering = row.referenceFor(DetailField.offeringRevision);
    if (offering == null) return;
    if (selectedOfferingRevision == offering && errorStatus == null) {
      showDetail = true;
      if (!nested) {
        _openContext(contextual);
      } else {
        setState(() {});
      }
      return;
    }
    final request = ++generation;
    setState(() {
      section = ProviderSection.capabilities;
      _start(false);
      wantedOffering = offering;
      selectedCapability = null;
      selectedOfferingRevision = null;
      filterOffering = filterCapability = false;
      showDetail = true;
    });
    void display(DetailRow selected) {
      selectedOfferingRevision = offering;
      selectedCapability = selected;
      _openContext(contextual);
    }

    if (!usingLightweight) {
      display(row);
      return;
    }
    try {
      final response = await widget.authenticationService.registryRequest(
        '/api/v1/registry/providers/${widget.providerId}/capabilities-light/describe',
        {
          'visibility': 'CURRENT',
          'language': 'en',
          'offeringRevisionIri': offering,
        },
        ifMatch: revisionTag,
      );
      if (response.statusCode == 403) {
        _onDenied();
        return;
      }
      if (!_active(request)) return;
      if (response.statusCode == 409 ||
          response.statusCode == 404 ||
          response.headers['etag'] != revisionTag) {
        await _refresh();
        return;
      }
      if (response.statusCode != 200) {
        _fail(response.statusCode);
        return;
      }
      final detail = DetailRow.parse(
        ProviderSection.capabilities,
        jsonDecode(response.body) as Map<String, dynamic>,
      );
      for (final field in [
        DetailField.offeringRevision,
        DetailField.capability,
        DetailField.offering,
        DetailField.assetRevision,
      ]) {
        final expected = row.referenceFor(field);
        if (expected != null && detail.referenceFor(field) != expected) {
          throw const FormatException();
        }
      }
      final described = row.describedBy(detail);
      if (detail.cells[2]!.startsWith('Reference: ') && row.cells[2] != null) {
        described.cells[2] = row.cells[2];
      }
      described.cells[3] ??= row.cells[3];
      display(described);
    } on AuthenticationException catch (error) {
      _authenticationFailure(error);
    } catch (_) {
      if (_active(request)) _fail(503);
    }
  }

  Future<void> _selectDetailRow(DetailRow row) async {
    final selected = section!;
    final field = switch (selected) {
      ProviderSection.mapping => DetailField.evidence,
      ProviderSection.instances => DetailField.instance,
      ProviderSection.history => DetailField.eventId,
      _ => null,
    };
    final providerHistory = selected == ProviderSection.history;
    if (field == null ||
        selectedOfferingRevision == null &&
            selected == ProviderSection.mapping) {
      return;
    }
    final id = row.referenceFor(field);
    if (id == null) return;
    bool current() =>
        selected != ProviderSection.mapping ||
        (conceptIndex != null && page?.items[conceptIndex!] == row);
    final key = '${selected.route}:${row.selectionKey ?? id}';
    if (loadedRows.contains(key) || !loadingRows.add(key)) return;
    final request = rowGeneration;
    final parameter = switch (selected) {
      ProviderSection.mapping => 'evidenceId',
      ProviderSection.instances => 'instanceId',
      ProviderSection.history => 'eventId',
      _ => throw StateError('Unsupported section'),
    };
    try {
      final response = await widget.authenticationService.registryRequest(
        '/api/v1/registry/providers/${widget.providerId}/${providerHistory ? 'history-events-light' : '${selected.route}-light'}/describe',
        providerHistory
            ? {parameter: id}
            : {
                'visibility': 'CURRENT',
                'language': 'en',
                if (selected == ProviderSection.instances)
                  'publicationId': ?publication,
                if (selected != ProviderSection.instances || filterOffering)
                  'offeringRevisionIri': selectedOfferingRevision,
                parameter: id,
                if (row.selectionKey != null) 'selectionKey': row.selectionKey,
              },
        ifMatch: revisionTag,
      );
      if (response.statusCode == 403) {
        _onDenied();
        return;
      }
      if (!_active(generation) ||
          request != rowGeneration ||
          section != selected ||
          !current()) {
        return;
      }
      if (response.statusCode == 409 ||
          response.statusCode == 404 ||
          response.headers['etag'] != revisionTag) {
        await _refresh();
        return;
      }
      if (response.statusCode != 200) {
        _fail(response.statusCode);
        return;
      }
      final detail = DetailRow.parse(
        selected,
        jsonDecode(response.body) as Map<String, dynamic>,
        selectionKey: row.selectionKey,
      );
      if (selected == ProviderSection.mapping &&
          (detail.referenceFor(field) != id ||
              detail.referenceFor(DetailField.offeringRevision) !=
                  selectedOfferingRevision ||
              detail.referenceFor(DetailField.target) !=
                  row.referenceFor(DetailField.target) ||
              detail.referenceFor(DetailField.edition) !=
                  row.referenceFor(DetailField.edition) ||
              detail.cells[3] != row.cells[3] ||
              !listEquals(
                detail.references
                    .where((r) => r.$1 == DetailField.selector)
                    .toList(),
                row.references
                    .where((r) => r.$1 == DetailField.selector)
                    .toList(),
              ) ||
              detail.selectionKey != row.selectionKey)) {
        throw const FormatException();
      }
      _replaceRow(field, id, detail, selectionKey: row.selectionKey);
      loadedRows.add(key);
    } on AuthenticationException catch (error) {
      _authenticationFailure(error);
    } catch (_) {
      if (_active(generation) && request == rowGeneration && current()) {
        _fail(503);
      }
    } finally {
      if (request == rowGeneration) loadingRows.remove(key);
    }
  }

  void _replaceRow(
    DetailField field,
    String id,
    DetailRow detail, {
    String? selectionKey,
  }) {
    final old = page;
    if (old == null) return;
    final rows = [...old.items];
    final index = rows.indexWhere(
      (item) => selectionKey != null
          ? item.selectionKey == selectionKey
          : item.referenceFor(field) == id,
    );
    if (index < 0) return;
    rows[index] = rows[index].describedBy(detail);
    setState(
      () => page = ProviderSectionPage(
        rows,
        old.nextCursor,
        old.observation,
        old.observedAt,
      ),
    );
  }

  Future<void> _selectContract(DetailRow row) async {
    final revision = row.referenceFor(DetailField.contractRevision);
    if (revision == null) return;
    final request = ++contractGeneration;
    setState(() {
      selectedContract = row;
      functionalContract = null;
      loadingContract = true;
      contractErrorStatus = null;
    });
    try {
      final lightweight = usingLightweight;
      final response = await widget.authenticationService.registryRequest(
        '/api/v1/registry/providers/${widget.providerId}/${lightweight ? 'contracts-light' : 'contracts'}/describe',
        {
          'visibility': visibility,
          'language': 'en',
          if (lightweight) 'offeringRevisionIri': selectedOfferingRevision,
          'contractRevisionIri': revision,
          'bindingRevisionIri': ?row.referenceFor(DetailField.bindingRevision),
          if (lightweight && row.selectionKey != null)
            'selectionKey': row.selectionKey,
        },
        ifMatch: revisionTag,
      );
      if (response.statusCode == 403) {
        _onDenied();
        return;
      }
      if (!mounted ||
          request != contractGeneration ||
          !widget.authenticationService.canReadRegistry) {
        return;
      }
      if (response.statusCode == 409 ||
          response.headers['etag'] != revisionTag) {
        await _refresh();
        return;
      }
      setState(() {
        loadingContract = false;
        contractErrorStatus = response.statusCode == 200
            ? null
            : response.statusCode;
        if (response.statusCode == 200) {
          if (lightweight) {
            final contract = DetailRow.parse(
              ProviderSection.contracts,
              jsonDecode(response.body)['contract'],
            );
            for (final field in [
              DetailField.contract,
              DetailField.contractRevision,
              DetailField.bindingRevision,
            ]) {
              if (contract.referenceFor(field) != row.referenceFor(field)) {
                throw const FormatException();
              }
            }
            final described = row.describedBy(contract);
            for (var i = 0; i < row.cells.length; i++) {
              described.cells[i] ??= row.cells[i];
            }
            selectedContract = described;
          }
          functionalContract = ContractFunctional.parse(response.body);
        }
      });
    } on AuthenticationException catch (error) {
      _authenticationFailure(error);
    } catch (_) {
      if (mounted && request == contractGeneration) {
        setState(() {
          loadingContract = false;
          contractErrorStatus = 503;
        });
      }
    }
  }

  Widget _workspace(AppLocalizations s) => LayoutBuilder(
    builder: (context, box) {
      final wide = box.maxWidth >= 800;
      final list = capabilities;
      final master = Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          if (usingLightweight)
            TextField(
              controller: search,
              maxLength: 128,
              textInputAction: TextInputAction.search,
              onSubmitted: _searchCapabilities,
              decoration: InputDecoration(
                labelText: s.searchCapabilities,
                counterText: '',
                border: const OutlineInputBorder(),
                prefixIcon: IconButton(
                  tooltip: s.searchCapabilities,
                  icon: const Icon(Icons.search),
                  onPressed: () => _searchCapabilities(search.text),
                ),
                suffixIcon: IconButton(
                  tooltip: s.clearSearch,
                  icon: const Icon(Icons.clear),
                  onPressed: () {
                    search.clear();
                    _searchCapabilities('');
                  },
                ),
              ),
            ),
          if (list != null) ...[
            Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                IconButton(
                  tooltip: s.usersPrevious,
                  onPressed: capabilityCursors.length > 1
                      ? () => _moveCapabilities(null)
                      : null,
                  icon: const Icon(Icons.chevron_left),
                ),
                Text(
                  s.pageNumber(capabilityFirst + capabilityCursors.length - 1),
                ),
                IconButton(
                  tooltip: s.usersNext,
                  onPressed: list.nextCursor == null
                      ? null
                      : () => _moveCapabilities(list.nextCursor),
                  icon: const Icon(Icons.chevron_right),
                ),
              ],
            ),
            if (list.items.isEmpty)
              Text(
                query.isEmpty ? s.noProviderCapabilities : s.detailNoMatches,
              ),
            ConstrainedBox(
              constraints: BoxConstraints(
                maxHeight: MediaQuery.sizeOf(context).height * .65,
              ),
              child: SingleChildScrollView(
                primary: false,
                key: PageStorageKey((
                  widget.providerId,
                  publication,
                  query,
                  capabilityCursors.last,
                )),
                child: Column(
                  children: [
                    for (final row in list.items)
                      Builder(
                        builder: (context) {
                          final selected =
                              row.referenceFor(DetailField.offeringRevision) ==
                              (selectedOfferingRevision ?? wantedOffering);
                          final version = _rowVersion(s, row);
                          return Material(
                            color: selected
                                ? Theme.of(
                                    context,
                                  ).colorScheme.secondaryContainer
                                : Colors.transparent,
                            child: ListTile(
                              selected: selected,
                              title: Text(
                                _businessName(
                                  row.cells[2],
                                  _businessName(
                                    row.cells[0],
                                    s.detailUnnamedResource,
                                  ),
                                ),
                                style: TextStyle(
                                  fontWeight: selected
                                      ? FontWeight.bold
                                      : FontWeight.w500,
                                ),
                              ),
                              subtitle: version.isEmpty
                                  ? null
                                  : Text(
                                      version,
                                      style: Theme.of(
                                        context,
                                      ).textTheme.bodySmall,
                                    ),
                              trailing: selected
                                  ? const Icon(Icons.chevron_right)
                                  : null,
                              onTap: () => _selectCapability(row),
                            ),
                          );
                        },
                      ),
                  ],
                ),
              ),
            ),
          ] else if (loading)
            const LinearProgressIndicator()
          else
            _failure(s),
        ],
      );
      if (!wide && !showDetail) return master;
      final right = Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          if (!wide)
            Align(
              alignment: AlignmentDirectional.centerStart,
              child: TextButton.icon(
                icon: const Icon(Icons.arrow_back),
                label: Text(s.backToCapabilities),
                onPressed: _showMaster,
              ),
            ),
          if (selectedCapability case final row? when showDetail) ...[
            Row(
              children: [
                Expanded(
                  child: SelectableText(
                    _businessName(
                      row.cells[2],
                      _businessName(row.cells[0], s.detailUnnamedResource),
                    ),
                    style: Theme.of(context).textTheme.titleLarge,
                  ),
                ),
                _referencesButton(s, row),
              ],
            ),
            if (referencesFor == row)
              _References(references: row.references, metadata: row.metadata),
            if (_rowVersion(s, row).isNotEmpty)
              Text(
                _rowVersion(s, row),
                style: Theme.of(context).textTheme.labelLarge,
              ),
            if (row.cells[3] != null) ...[
              Text(s.reviewDescription, style: Theme.of(context).textTheme.labelLarge),
              SelectableText(row.cells[3]!),
            ],
            if (row.cells[0] != row.cells[2] ||
                (row.cells[1] != null && row.cells[1] != row.cells[3])) ...[
              const SizedBox(height: 8),
              Text(
                s.detailCanonicalDefinition,
                style: Theme.of(context).textTheme.labelLarge,
              ),
              SelectableText(
                _businessName(row.cells[0], s.detailCanonicalNameUnavailable),
              ),
              if (row.cells[1] != null && row.cells[1] != row.cells[3]) SelectableText(row.cells[1]!),
            ],
            DefaultTabController(
              length: 2,
              initialIndex: contextual == ProviderSection.contracts ? 0 : 1,
              child: TabBar(
                tabs: [
                  Tab(height: StudioLayout.tabHeight(context), text: s.detailContract),
                  Tab(height: StudioLayout.tabHeight(context), text: s.semanticView),
                ],
                onTap: (index) {
                  final tab = index == 0
                      ? ProviderSection.contracts
                      : ProviderSection.mapping;
                  if (tab != section || errorStatus != null) _openContext(tab);
                },
              ),
            ),
            const SizedBox(height: 12),
            if (loading)
              const LinearProgressIndicator()
            else if (errorStatus != null)
              _failure(s)
            else if (page case final result?) ...[
              if (!usingLightweight) Text(s.legacyProviderScope),
              if (contextual == ProviderSection.contracts)
                _contracts(s, result.items)
              else
                _mappings(s, result.items),
              if (cursors.length > 1 || result.nextCursor != null)
                Wrap(
                  children: [
                    if (cursors.length > 1)
                      TextButton(
                        onPressed: () {
                          cursors.removeLast();
                          _loadSection();
                        },
                        child: Text(s.usersPrevious),
                      ),
                    if (result.nextCursor != null)
                      TextButton(
                        onPressed: () {
                          cursors.add(result.nextCursor);
                          if (cursors.length > 32) cursors.removeAt(0);
                          _loadSection();
                        },
                        child: Text(s.usersNext),
                      ),
                  ],
                ),
            ],
          ] else if (list != null && wantedOffering != null)
            if (loading) const LinearProgressIndicator() else _failure(s)
          else if (list != null && list.items.isNotEmpty)
            Padding(
              padding: const EdgeInsets.all(StudioLayout.section),
              child: Text(s.detailSelectRow),
            ),
        ],
      );
      if (!wide) return right;
      return Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Expanded(child: master),
          const SizedBox(width: 24),
          Expanded(flex: 2, child: right),
        ],
      );
    },
  );

  Widget _failure(AppLocalizations s) => Column(
    children: [
      Text(switch (errorStatus) {
        404 => s.providerUnavailableInView,
        413 => s.registryResourceLimit,
        429 => s.registryBusy,
        504 => s.registryTimeout,
        _ => s.providerDetailLoadFailed,
      }),
      if (correlationId != null)
        SelectableText(s.detailCorrelationId(correlationId!)),
      TextButton(
        onPressed: () {
          final row = capabilities?.items
              .where(
                (r) =>
                    r.referenceFor(DetailField.offeringRevision) ==
                    wantedOffering,
              )
              .firstOrNull;
          if (row != null && !nested) {
            _selectCapability(row);
          } else {
            _loadSection();
          }
        },
        child: Text(s.idpRetry),
      ),
    ],
  );

  bool providerReferences = false;
  DetailRow? referencesFor;
  Widget _referencesButton(AppLocalizations s, DetailRow row) => IconButton(
    tooltip: s.detailTechnicalReferencesAndProvenance,
    icon: Icon(
      referencesFor == row ? Icons.close : Icons.info_outline,
      size: 20,
    ),
    onPressed: () =>
        setState(() => referencesFor = referencesFor == row ? null : row),
  );

  Widget _contracts(AppLocalizations s, List<DetailRow> rows) {
    final row = selectedContract;
    if (rows.isEmpty) return Text(s.noProviderContracts);
    String name(DetailRow r) => [
      r.cells[0] ?? s.detailUnnamedResource,
      if (r.cells[2] != null) originLabel(s, r.cells[2]!),
      r.cells[3] ?? s.detailVersionUnavailable,
    ].join(' · ');
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        if (rows.length > 1 || cursors.length > 1 || page?.nextCursor != null)
          Wrap(
            spacing: 8,
            children: [
              for (final (index, item) in rows.indexed)
                ChoiceChip(
                  label: Text('${index + 1} · ${name(item)}'),
                  selected: item.selectionKey != null
                      ? item.selectionKey == row?.selectionKey
                      : item.referenceFor(DetailField.contractRevision) ==
                                row?.referenceFor(
                                  DetailField.contractRevision,
                                ) &&
                            item.referenceFor(DetailField.bindingRevision) ==
                                row?.referenceFor(DetailField.bindingRevision),
                  onSelected: (_) => _selectContract(item),
                ),
            ],
          ),
        if (row != null) ...[
          Row(
            children: [
              Expanded(
                child: SelectableText(
                  name(row),
                  style: Theme.of(context).textTheme.titleMedium,
                ),
              ),
              _referencesButton(s, row),
            ],
          ),
          if (referencesFor == row)
            _References(references: row.references, metadata: row.metadata),
          if (row.cells[1] != null) SelectableText(row.cells[1]!),
          if (loadingContract)
            const LinearProgressIndicator()
          else if (functionalContract case final contract?)
            ContractFunctionalView(
              key: ObjectKey(contract),
              contract: contract,
              contractName: row.cells[0],
              contractDescription: row.cells[1],
            )
          else
            TextButton(
              onPressed: () => _selectContract(row),
              child: Text(switch (contractErrorStatus) {
                413 => s.registryResourceLimit,
                429 => s.registryBusy,
                504 => s.registryTimeout,
                _ => s.providerDetailLoadFailed,
              }),
            ),
        ],
      ],
    );
  }

  Widget _mappings(AppLocalizations s, List<DetailRow> rows) {
    if (rows.isEmpty) return Text(s.noProviderMappings);
    final selected = conceptIndex == null ? null : rows[conceptIndex!];
    String concept(DetailRow row) =>
        _businessName(row.cells[1], s.detailUnnamedResource);
    String direction(DetailRow row) => mappingDirection(
      s,
      row.cells[3],
      row.references
          .where((r) => r.$1 == DetailField.selector)
          .map((r) => r.$2)
          .toList(),
    );

    final labels = [s.reviewDeclaration, s.uxMeaningStatus, s.reviewSource];
    Widget line(
      List<String> cells, {
      String? kind,
      String? status,
      Color? sourceColor,
    }) => LayoutBuilder(
      builder: (context, box) {
        final narrow =
            box.maxWidth < MediaQuery.textScalerOf(context).scale(540);
        final header = kind == null;
        if (header && narrow) return const SizedBox.shrink();
        final style = Theme.of(context).textTheme;
        final fields = [
          for (final (i, value) in cells.indexed)
            Padding(
              padding: const EdgeInsets.all(6),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  if (i == 0 && kind != null)
                    Text(kind, style: style.labelSmall)
                  else if (narrow)
                    Text(labels[i], style: style.labelSmall),
                  if (value.isNotEmpty)
                    Text(
                      value,
                      style: header
                          ? style.labelLarge
                          : i == 2
                          ? TextStyle(color: sourceColor)
                          : null,
                    ),
                  if (i == 1 && status != null)
                    Text(status, style: style.labelMedium),
                ],
              ),
            ),
        ];
        return Row(
          children: [
            if (narrow)
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: fields,
                ),
              )
            else
              for (final (i, field) in fields.indexed)
                Expanded(flex: i == 2 ? 2 : 3, child: field),
            if (header)
              const SizedBox(width: 24)
            else
              Tooltip(
                message: s.uxReadDetails,
                child: const Icon(Icons.chevron_right),
              ),
          ],
        );
      },
    );
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Text(s.uxReadMapping),
        ColoredBox(
          color: Theme.of(context).colorScheme.surfaceContainer,
          child: line(labels),
        ),
        for (final (index, row) in rows.indexed) ...[
          Material(
            color: index == conceptIndex
                ? Theme.of(context).colorScheme.secondaryContainer
                : Colors.transparent,
            child: Semantics(
              selected: index == conceptIndex,
              button: true,
              child: InkWell(
                onTap: () {
                  setState(() => conceptIndex = index);
                  if (usingLightweight) _selectDetailRow(row);
                },
                child: line(
                  [
                    row.cells[3] == 'CAPABILITY'
                        ? _businessName(
                            selectedCapability?.cells[2],
                            s.reviewUnavailable,
                          )
                        : row.cells[3] == 'OUTPUT' &&
                              (row.cells[0] == r'$' || row.cells[0] == '')
                        ? s.reviewResult
                        : row.cells[0] ?? s.contractUnknown,
                    rows
                            .where(
                              (other) =>
                                  concept(other) == concept(row) &&
                                  (
                                        other.referenceFor(DetailField.target),
                                        other.referenceFor(DetailField.edition),
                                      ) !=
                                      (
                                        row.referenceFor(DetailField.target),
                                        row.referenceFor(DetailField.edition),
                                      ),
                            )
                            .isEmpty
                        ? concept(row)
                        : '${concept(row)} · ${index + 1}',
                    switch (row.matchSource) {
                      'AUTOMATIC' => s.reviewAutomatic,
                      'MANUAL' => s.offManual,
                      'ASSISTED' => s.reviewAssisted,
                      _ => s.reviewUnavailable,
                    },
                  ],
                  kind: direction(row),
                  status: row.humanConfirmed
                      ? s.uxConfirmed
                      : s.uxConfirmationMissing,
                  sourceColor: switch (row.matchSource) {
                    'AUTOMATIC' => const Color(0xff12665f),
                    'ASSISTED' => const Color(0xff634286),
                    _ => null,
                  },
                ),
              ),
            ),
          ),
          const Divider(height: 1),
        ],
        if (selected != null &&
            usingLightweight &&
            !loadedRows.contains(
              '${ProviderSection.mapping.route}:${selected.selectionKey ?? selected.referenceFor(DetailField.evidence)}',
            ))
          const LinearProgressIndicator()
        else if (selected != null) ...[
          const SizedBox(height: 12),
          Row(
            children: [
              Expanded(
                child: SelectableText(
                  concept(selected),
                  style: Theme.of(context).textTheme.titleMedium,
                ),
              ),
              _referencesButton(s, selected),
            ],
          ),
          if (selected.humanConfirmed) Text(s.publishedConfirmed),
          if (referencesFor == selected)
            _References(
              references: selected.references,
              metadata: selected.metadata,
            ),
          Text(
            selected.meaningIsDefinition
                ? s.detailConceptDefinition
                : s.detailDescription,
            style: Theme.of(context).textTheme.labelLarge,
          ),
          SelectableText(selected.cells[2] ?? s.contractUnknown),
          const SizedBox(height: 8),
          Text(s.semanticSource, style: Theme.of(context).textTheme.labelLarge),
          _cellValue(s, DetailField.businessSource, selected.cells[4]),
        ],
      ],
    );
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    final summary = detail?.provider;
    final sections = _providerTabs(detail);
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
        if (summary != null && section != null)
          Padding(
            padding: const EdgeInsets.only(bottom: 8),
            child: Text(
              '${s.registry} › ${summary.displayName == summary.providerId ? s.providerReference(summary.providerId) : summary.displayName} › ${_sectionLabel(s, providerSection!)}',
            ),
          ),
        Wrap(
          alignment: WrapAlignment.spaceBetween,
          crossAxisAlignment: WrapCrossAlignment.center,
          spacing: StudioLayout.section,
          runSpacing: 8,
          children: [
            if (summary != null)
              Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  SelectableText(
                    summary.displayName == summary.providerId
                        ? s.providerReference(summary.providerId)
                        : summary.displayName,
                    style: Theme.of(context).textTheme.headlineSmall,
                  ),
                  if (summary.description != null)
                    SelectableText(summary.description!),
                ],
              ),
            Row(
              mainAxisSize: MainAxisSize.min,
              children: [
                if (summary != null)
                  IconButton(
                    tooltip: s.detailTechnicalReferencesAndProvenance,
                    icon: Icon(
                      providerReferences ? Icons.close : Icons.info_outline,
                      size: 20,
                    ),
                    onPressed: () => setState(
                      () => providerReferences = !providerReferences,
                    ),
                  ),
                OutlinedButton.icon(
                  onPressed: detail == null && loading
                      ? null
                      : () => _refresh(),
                  icon: const Icon(Icons.refresh),
                  label: Text(s.refresh),
                ),
              ],
            ),
          ],
        ),
        if (summary != null) ...[
          if (providerReferences)
            _References(
              references: [
                (DetailField.providerId, summary.providerId),

                for (final item in publications)
                  if (publication == null ||
                      item['publicationId'] == publication) ...[
                    (
                      DetailField.publicationId,
                      item['publicationId'] as String,
                    ),
                    if (item['registrationRevision'] != null)
                      (
                        DetailField.sourceRevision,
                        item['registrationRevision'] as String,
                      ),
                  ],
              ],
              metadata: summary.provenance,
            ),
          const SizedBox(height: 12),
          Wrap(
            spacing: StudioLayout.section,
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
              if (widget.showDomains && !summary.lightweight)
                for (final domain
                    in summary.domains.isEmpty
                        ? ['UNCLASSIFIED']
                        : summary.domains)
                  registryBadge(domainLabel(s, domain)),
              if (widget.visibility == PublicationVisibility.current)
                Row(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    Text(s.detailRegistrationLease),
                    const SizedBox(width: 8),
                    leaseIndicator(s, summary.leaseStatus),
                  ],
                ),
              if (summary.lastUpdated != null)
                Text(s.providerLastUpdated(_time(s, summary.lastUpdated!))),
            ],
          ),
        ],
        if (publications.isNotEmpty)
          Padding(
            padding: const EdgeInsets.only(top: 12),
            child: Wrap(
              spacing: 12,
              crossAxisAlignment: WrapCrossAlignment.center,
              children: [
                if (publications.length == 1 &&
                    nextPublication == null &&
                    publicationCursors.length == 1)
                  Text(
                    '${s.detailPublished} · ${_publicationLabel(s, publications.single)}',
                    style: Theme.of(context).textTheme.titleMedium,
                  )
                else ...[
                  SizedBox(
                    width: 360,
                    child: DropdownButton<String>(
                      isExpanded: true,
                      value: publication ?? '',
                      items: [
                        DropdownMenuItem(
                          value: '',
                          child: Text(s.detailAllPublications),
                        ),
                        for (final item in publications)
                          DropdownMenuItem(
                            value: item['publicationId'],
                            child: Text(
                              _publicationLabel(s, item),
                              maxLines: 2,
                              overflow: TextOverflow.ellipsis,
                            ),
                          ),
                      ],
                      onChanged: (value) {
                        if (value == null || value == (publication ?? '')) {
                          return;
                        }
                        publication = value.isEmpty ? null : value;
                        _clearSelection();
                        _loadSection(resetPaging: true);
                      },
                    ),
                  ),
                  if (publicationCursors.length > 1)
                    TextButton(
                      onPressed: loading
                          ? null
                          : () => _movePublications(false),
                      child: Text(s.usersPrevious),
                    ),
                  if (nextPublication != null)
                    TextButton(
                      onPressed: loading ? null : () => _movePublications(true),
                      child: Text(s.usersNext),
                    ),
                  Text(s.detailConcurrent),
                ],
                if (selectedPublication case final String id)
                  TextButton.icon(
                    onPressed:
                        loading || checkingPublication || errorStatus != null
                        ? null
                        : () => _validation(id),
                    icon: Icon(
                      validationChecks == null
                          ? Icons.expand_more
                          : Icons.expand_less,
                    ),
                    label: Text(s.triageResults),
                  ),
              ],
            ),
          ),
        if (checkingPublication) const LinearProgressIndicator(),
        if (validationChecks != null && errorStatus == null) ...[
          if (selectedCapability case final row?
              when selectedPublication != null &&
                  row.referenceFor(DetailField.publicationId) ==
                      selectedPublication)
            Text(
              _businessName(
                row.cells[2],
                _businessName(row.cells[0], s.detailUnnamedResource),
              ),
              style: Theme.of(context).textTheme.titleMedium,
            ),
          Text(s.reviewScope),
          ValidationResults(
            validationChecks!,
            publication: widget.visibility == PublicationVisibility.current
                ? s.uxPublished
                : s.publicationWithdrawn,
          ),
        ],
        if (sections.isNotEmpty) ...[
          const SizedBox(height: StudioLayout.section),
          DefaultTabController(
            key: ValueKey(sections.map((section) => section.route).join('/')),
            length: sections.length,
            initialIndex: sections.indexOf(providerSection!),
            child: TabBar(
              isScrollable: true,
              tabAlignment: TabAlignment.start,
              onTap: (index) => _select(sections[index]),
              tabs: [
                for (final item in sections) Tab(height: StudioLayout.tabHeight(context), text: _sectionLabel(s, item)),
              ],
            ),
          ),
        ],
        const SizedBox(height: StudioLayout.section),
        if (section == ProviderSection.history && historyPublication != null)
          InputChip(
            label: Text(historyLabel!),
            onDeleted: () {
              historyPublication = null;
              historyLabel = null;
              _loadSection(resetPaging: true);
            },
          ),
        if (providerSection != ProviderSection.capabilities)
          if (selectedCapability case final row?) ...[
            Wrap(
              spacing: 12,
              crossAxisAlignment: WrapCrossAlignment.center,
              children: [
                Text(
                  [
                    '${s.detailCapability} · ${_businessName(row.cells[0], s.detailCanonicalNameUnavailable)}',
                    '${s.detailCurrentScope} · ${_businessName(row.cells[2], s.detailUnnamedResource)}',
                    if (_rowVersion(s, row).isNotEmpty) _rowVersion(s, row),
                  ].join(' · '),
                  style: Theme.of(context).textTheme.titleSmall,
                ),
                if (section == ProviderSection.instances)
                  FilterChip(
                    label: Text(s.detailFilterOffering),
                    selected: filterOffering,
                    onSelected: (value) {
                      filterOffering = value;
                      _loadSection(resetPaging: true);
                    },
                  ),
                if (section == ProviderSection.history)
                  FilterChip(
                    label: Text(s.detailFilterCapability),
                    selected: filterCapability,
                    onSelected: (value) {
                      filterCapability = value;
                      _loadSection(resetPaging: true);
                    },
                  ),
              ],
            ),
            const SizedBox(height: 8),
          ],
        if (detail != null && providerSection == ProviderSection.capabilities)
          _workspace(s)
        else if (loading)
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
              413 => s.registryResourceLimit,
              429 => s.registryBusy,
              504 => s.registryTimeout,
              _ => s.providerDetailLoadFailed,
            }),
          ),
          if (correlationId != null)
            SelectableText(s.detailCorrelationId(correlationId!)),
        ] else if (section == null)
          Text(s.noProviderSections)
        else if (result != null) ...[
          Padding(
            padding: const EdgeInsets.only(bottom: 12),
            child: Text(switch (section!) {
              ProviderSection.capabilities => s.detailCapabilitiesIntro,
              ProviderSection.contracts => s.detailContractsIntro,
              ProviderSection.mapping => s.detailMappingIntro,
              ProviderSection.instances => s.runtimeLeaseNotHealth,
              ProviderSection.history => s.detailHistoryIntro,
            }),
          ),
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
                      : filterOffering
                      ? s.detailNoMatches
                      : s.noVisibleInstances,
                ProviderSection.history => s.noProviderHistory,
              }),
            )
          else
            _SectionTable(
              key: ValueKey(generation),
              section: section!,
              rows: result.items,
              onSelected: (row) {
                if (usingLightweight) _selectDetailRow(row);
              },
              version: (row) => _rowVersion(s, row),
              filterHistory:
                  usingLightweight &&
                      section == ProviderSection.history &&
                      publication == null &&
                      historyPublication == null
                  ? (row) {
                      historyPublication = row.referenceFor(
                        DetailField.eventId,
                      );
                      historyLabel =
                          '${s.detailPublished} · ${_rowVersion(s, row)}';
                      _loadSection(resetPaging: true);
                    }
                  : null,
            ),
        ],
        if (providerSection != ProviderSection.capabilities &&
            section != null &&
            detail != null) ...[
          const SizedBox(height: StudioLayout.section),
          Wrap(
            spacing: StudioLayout.section,
            runSpacing: 8,
            crossAxisAlignment: WrapCrossAlignment.center,
            children: [
              Text(s.pageSize),
              Semantics(
                label: s.pageSize,
                child: DropdownButton<int>(
                  value: pageSize,
                  items: [
                    for (final size in usingLightweight ? [16] : [16, 32, 64])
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

String _time(AppLocalizations s, DateTime value) {
  final local = value.toLocal();
  final offset = local.timeZoneOffset;
  final minutes = offset.inMinutes.abs();
  final zone =
      'UTC${offset.isNegative ? '-' : '+'}'
      '${(minutes ~/ 60).toString().padLeft(2, '0')}:'
      '${(minutes % 60).toString().padLeft(2, '0')}';
  return s.detailLocalTime(
    DateFormat.yMMMd(s.localeName).add_Hms().format(local),
    zone,
  );
}

String _fieldLabel(AppLocalizations s, DetailField field) => switch (field) {
  DetailField.providerId => s.detailProviderId,
  DetailField.capability => s.detailCapability,
  DetailField.canonicalDefinition => s.detailCanonicalDefinition,
  DetailField.meaning => s.detailMeaning,
  DetailField.description => s.detailDescription,
  DetailField.providerDescription => s.detailOfferingDescription,
  DetailField.publicationId => s.detailPublicationId,
  DetailField.successorPublication => s.detailSuccessorPublication,
  DetailField.version => s.detailVersion,
  DetailField.capabilityRevision => s.detailCapabilityRevision,
  DetailField.offering => s.detailOffering,
  DetailField.offeringRevision => s.detailOfferingRevision,
  DetailField.assetRevision => s.detailAssetRevision,
  DetailField.contract => s.detailContract,
  DetailField.agent => s.detailAgent,
  DetailField.technicalName => s.detailTechnicalName,
  DetailField.contractRevision => s.detailContractRevision,
  DetailField.origin => s.columnOrigin,
  DetailField.sourceId => s.detailSourceId,
  DetailField.sourceRevision => s.detailRegistrationRevision,
  DetailField.bindingRevision => s.detailBindingRevision,
  DetailField.target => s.detailTarget,
  DetailField.providerField => s.detailProviderField,
  DetailField.businessSource => s.detailBusinessSource,
  DetailField.ontology => s.detailOntology,
  DetailField.edition => s.detailEdition,
  DetailField.category => s.detailCategory,
  DetailField.evidence => s.detailEvidence,
  DetailField.selector => s.detailSelector,
  DetailField.instance => s.detailInstance,
  DetailField.lease => s.columnLease,
  DetailField.authorizedCapabilities => s.detailAuthorizedCapabilities,
  DetailField.lastHeartbeat => s.detailLastHeartbeat,
  DetailField.expiration => s.detailExpiration,
  DetailField.event => s.detailEvent,
  DetailField.time => s.detailTime,
  DetailField.eventId => s.detailEventId,
  DetailField.affectedResource => s.detailAffectedResource,
  DetailField.affectedRevision => s.detailAffectedRevision,
  DetailField.registrationId => s.detailRegistrationId,
  DetailField.approvalMode => s.offMode,
};

class _SectionTable extends StatefulWidget {
  const _SectionTable({
    super.key,
    required this.section,
    required this.rows,
    required this.onSelected,
    required this.version,
    this.filterHistory,
  });
  final ProviderSection section;
  final List<DetailRow> rows;
  final ValueChanged<DetailRow> onSelected;
  final String Function(DetailRow) version;
  final ValueChanged<DetailRow>? filterHistory;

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
    final allFields = sectionColumns(widget.section);
    final visible = widget.section == ProviderSection.instances
        ? [0, 1, 2, 3, 4]
        : [0, 1, 2];
    final fields = [for (final index in visible) allFields[index]];
    return LayoutBuilder(
      builder: (context, constraints) {
        final split =
            constraints.maxWidth >= 1000 &&
            widget.section != ProviderSection.instances;
        final tableSpace = split
            ? constraints.maxWidth * 0.62
            : constraints.maxWidth;
        final minimum = fields.length == 5
            ? 850.0
            : fields.length == 4
            ? 720.0
            : 660.0;
        final scrolls = tableSpace < minimum;
        final width = scrolls ? minimum : tableSpace;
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
                        field == DetailField.authorizedCapabilities
                            ? s.detailLeaseScope
                            : _fieldLabel(s, field),
                        style: const TextStyle(fontWeight: FontWeight.w700),
                      ),
                    ),
                ]),
              ),
              for (final (index, row) in widget.rows.indexed) ...[
                Semantics(
                  button: true,
                  expanded: expanded.contains(index),
                  label: visible
                      .map((i) {
                        final value = row.cells[i];
                        if (value == null) return '';
                        if (allFields[i] == DetailField.instance) {
                          return s.detailInstanceReference(
                            _compactReference(value),
                          );
                        }
                        if (allFields[i] == DetailField.affectedResource &&
                            Uri.tryParse(value)?.hasScheme == true) {
                          return s.providerReference(_compactReference(value));
                        }
                        if (value.startsWith('Reference: ')) {
                          return s.detailUnnamedResource;
                        }
                        return value;
                      })
                      .where((value) => value.isNotEmpty)
                      .join(', '),
                  child: InkWell(
                    onTap: () => _toggle(index),
                    child: _cells(
                      [
                        for (final index in visible)
                          if (allFields[index] ==
                                  DetailField.authorizedCapabilities &&
                              row.assetOnly != null)
                            Text(
                              row.assetOnly!
                                  ? s.detailAssetOnly
                                  : s.detailOfferingRegistered,
                            )
                          else if (allFields[index] == DetailField.event &&
                              widget.version(row).isNotEmpty)
                            Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                _cellValue(
                                  s,
                                  DetailField.event,
                                  row.cells[index],
                                ),
                                Text(widget.version(row)),
                                if (widget.filterHistory != null &&
                                    [
                                      'PUBLICATION',
                                      'REVISION',
                                    ].contains(row.cells[0]))
                                  TextButton(
                                    onPressed: () => widget.filterHistory!(row),
                                    child: Text(s.filterPublication),
                                  ),
                              ],
                            )
                          else
                            _cellValue(
                              s,
                              allFields[index],
                              row.cells[index],
                              secondary: row.secondary.length > index
                                  ? row.secondary[index]
                                  : null,
                              meaningIsDefinition: row.meaningIsDefinition,
                            ),
                      ],
                      arrow: expanded.contains(index)
                          ? Icons.expand_less
                          : Icons.expand_more,
                      onToggle: () => _toggle(index),
                    ),
                  ),
                ),
                if (!split && expanded.contains(index))
                  Align(
                    alignment: AlignmentDirectional.centerStart,
                    child: SizedBox(
                      width: constraints.maxWidth,
                      child: Material(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.stretch,
                          children: [
                            Padding(
                              padding: const EdgeInsets.all(12),
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  for (final (i, field) in allFields.indexed)
                                    if (row.cells[i] != null) ...[
                                      Text(
                                        field == DetailField.meaning &&
                                                row.meaningIsDefinition
                                            ? s.detailConceptDefinition
                                            : _fieldLabel(s, field),
                                        style: const TextStyle(
                                          fontWeight: FontWeight.w700,
                                        ),
                                      ),
                                      _cellValue(
                                        s,
                                        field,
                                        row.cells[i],
                                        secondary: row.secondary.length > i
                                            ? row.secondary[i]
                                            : null,
                                        meaningIsDefinition:
                                            row.meaningIsDefinition,
                                      ),
                                      const SizedBox(height: 12),
                                    ],
                                ],
                              ),
                            ),
                            ExpansionTile(
                              title: Text(
                                s.detailTechnicalReferencesAndProvenance,
                              ),
                              children: [
                                _References(
                                  references: row.references,
                                  metadata: row.metadata,
                                ),
                              ],
                            ),
                          ],
                        ),
                      ),
                    ),
                  ),
                const Divider(height: 1),
              ],
            ],
          ),
        );
        final tableView = !scrolls
            ? table
            : Scrollbar(
                controller: horizontal,
                thumbVisibility: true,
                notificationPredicate: (notification) =>
                    notification.depth == 0,
                child: SingleChildScrollView(
                  controller: horizontal,
                  scrollDirection: Axis.horizontal,
                  padding: const EdgeInsets.only(bottom: 10),
                  child: table,
                ),
              );
        if (!split) return tableView;
        final selected = expanded.isEmpty ? null : expanded.first;
        return Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            SizedBox(width: tableSpace, child: tableView),
            const SizedBox(width: 16),
            Expanded(
              child: Material(
                color: const Color(0xFFF4F7F9),
                borderRadius: BorderRadius.circular(8),
                child: Padding(
                  padding: const EdgeInsets.all(StudioLayout.section),
                  child: selected == null
                      ? Text(s.detailSelectRow)
                      : Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text(
                              _sectionLabel(s, widget.section),
                              style: Theme.of(context).textTheme.titleMedium,
                            ),
                            const SizedBox(height: 12),
                            for (final (i, field) in allFields.indexed)
                              if (widget.rows[selected].cells[i] != null) ...[
                                Text(
                                  field == DetailField.meaning &&
                                          widget
                                              .rows[selected]
                                              .meaningIsDefinition
                                      ? s.detailConceptDefinition
                                      : _fieldLabel(s, field),
                                  style: const TextStyle(
                                    fontWeight: FontWeight.w700,
                                  ),
                                ),
                                _cellValue(
                                  s,
                                  field,
                                  widget.rows[selected].cells[i],
                                  secondary:
                                      widget.rows[selected].secondary.length > i
                                      ? widget.rows[selected].secondary[i]
                                      : null,
                                  meaningIsDefinition:
                                      widget.rows[selected].meaningIsDefinition,
                                ),
                                const SizedBox(height: 12),
                              ],
                            ExpansionTile(
                              title: Text(
                                s.detailTechnicalReferencesAndProvenance,
                              ),
                              children: [
                                _References(
                                  references: widget.rows[selected].references,
                                  metadata: widget.rows[selected].metadata,
                                ),
                              ],
                            ),
                          ],
                        ),
                ),
              ),
            ),
          ],
        );
      },
    );
  }

  void _toggle(int index) => setState(() {
    if (!expanded.remove(index)) {
      expanded.clear();
      expanded.add(index);
      if (horizontal.hasClients) horizontal.jumpTo(0);
      widget.onSelected(widget.rows[index]);
    }
  });

  Widget _cells(
    List<Widget> children, {
    IconData? arrow,
    VoidCallback? onToggle,
  }) => Row(
    children: [
      SizedBox(
        width: 36,
        child: arrow == null
            ? null
            : IconButton(
                onPressed: onToggle,
                tooltip: arrow == Icons.expand_more
                    ? AppLocalizations.of(context)!.detailShowTechnicalDetails
                    : AppLocalizations.of(context)!.detailHideTechnicalDetails,
                icon: Icon(arrow, size: 18),
              ),
      ),
      for (final child in children)
        Expanded(
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: 10, vertical: StudioLayout.gap),
            child: child,
          ),
        ),
    ],
  );
}

Widget _cellValue(
  AppLocalizations s,
  DetailField field,
  String? value, {
  String? secondary,
  bool meaningIsDefinition = false,
  String? contractOrigin,
}) {
  if (value == null) {
    if (field == DetailField.affectedResource) {
      return Text(s.detailInspectRevisions);
    }
    if (field == DetailField.version) return Text(s.detailVersionUnavailable);
    if (field == DetailField.capability) {
      return Text(s.detailCanonicalNameUnavailable);
    }
    if (field == DetailField.contract) {
      return Text(switch (contractOrigin) {
        'MCP' => s.contractTools,
        'A2A' => s.contractSkills,
        _ => s.detailUnnamedResource,
      });
    }
    if (field == DetailField.businessSource) {
      return Text(s.detailSourceUnavailable);
    }
    return field == DetailField.ontology
        ? Text(s.detailOntologyNotDeclared)
        : const SizedBox.shrink();
  }
  if (value.startsWith('Reference: ')) return Text(s.detailUnnamedResource);
  if (field == DetailField.providerField && value == 'CAPABILITY') {
    return Text(s.detailCapability);
  }
  if (field == DetailField.meaning) {
    return SelectableText(value);
  }
  if (secondary != null) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        SelectableText(value),
        const SizedBox(height: 6),
        SelectableText(
          secondary,
          style: const TextStyle(color: Color(0xFF52606D)),
        ),
      ],
    );
  }
  switch (field) {
    case DetailField.origin:
      return Align(
        alignment: AlignmentDirectional.centerStart,
        child: registryBadge(originLabel(s, value)),
      );
    case DetailField.lease:
      return leaseIndicator(s, LeaseStatus.values.byName(value));
    case DetailField.time ||
        DetailField.lastHeartbeat ||
        DetailField.expiration:
      return Text(_time(s, DateTime.parse(value)));
    case DetailField.event:
      return Text(switch (value) {
        'PUBLICATION' => s.detailEventPublication,
        'REVISION' => s.detailEventRevision,
        'WITHDRAWAL' => s.detailEventWithdrawal,
        'SUPERSESSION' => s.detailEventSupersession,
        _ => value,
      });
    case DetailField.businessSource:
      return Text(switch (value) {
        'ENTERPRISE' => s.detailEnterpriseCatalog,
        'NATIVE' => s.detailKarabakomNative,
        _ => s.detailSourceUnavailable,
      });
    case DetailField.category:
      return Text(switch (value) {
        'CAPABILITY' => s.detailCapabilityAssociation,
        'PARAMETER' => s.detailFieldAssociationDirectionUnavailable,
        'INPUT' => s.detailInputAssociation,
        'OUTPUT' => s.detailOutputAssociation,
        _ => value,
      });
    case DetailField.affectedResource:
      if (Uri.tryParse(value)?.hasScheme == true) {
        return Text(s.providerReference(_compactReference(value)));
      }
      return SelectableText(
        value
            .split('\n')
            .map(
              (part) => part.startsWith('Reference: ')
                  ? s.detailUnnamedResource
                  : part,
            )
            .join('\n'),
      );
    case DetailField.instance:
      return Tooltip(
        message: value,
        child: Text(s.detailInstanceReference(_compactReference(value))),
      );
    case DetailField.providerField when value == 'CAPABILITY':
      return Text(s.detailCapability);
    case DetailField.capability ||
        DetailField.authorizedCapabilities ||
        DetailField.providerField ||
        DetailField.canonicalDefinition ||
        DetailField.offering ||
        DetailField.agent ||
        DetailField.contract ||
        DetailField.target ||
        DetailField.description ||
        DetailField.providerDescription ||
        DetailField.ontology ||
        DetailField.version ||
        DetailField.edition:
      return SelectableText(value);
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
  const _References({required this.references, required this.metadata});
  final List<(DetailField, String)> references;
  final Map<String, Map<String, String>> metadata;

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    return ColoredBox(
      color: const Color(0xFFF4F7F9),
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 12, vertical: StudioLayout.gap),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            for (final (index, reference) in references.indexed)
              Builder(
                builder: (context) {
                  final (field, value) = reference;
                  final startsAffectedResource =
                      field == DetailField.affectedResource;
                  final nextIsRevision =
                      index + 1 < references.length &&
                      references[index + 1].$1 == DetailField.affectedRevision;
                  return Padding(
                    padding: EdgeInsets.only(
                      top: startsAffectedResource ? 16 : 8,
                      bottom: nextIsRevision ? 0 : 8,
                    ),
                    child: _referenceValue(context, s, field, value),
                  );
                },
              ),
            for (final entry in metadata.entries) ...[
              Padding(
                padding: const EdgeInsets.only(top: 18, bottom: 4),
                child: Text(
                  _metadataTitle(s, entry.key),
                  style: Theme.of(context).textTheme.titleSmall,
                ),
              ),
              for (final fact in entry.value.entries)
                Padding(
                  padding: const EdgeInsets.symmetric(vertical: 5),
                  child: _referenceValue(
                    context,
                    s,
                    null,
                    fact.value,
                    label: _metadataField(s, fact.key),
                  ),
                ),
            ],
          ],
        ),
      ),
    );
  }

  Widget _referenceValue(
    BuildContext context,
    AppLocalizations s,
    DetailField? field,
    String value, {
    String? label,
  }) => Row(
    children: [
      Expanded(
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(
              label ?? _fieldLabel(s, field!),
              style: Theme.of(context).textTheme.labelMedium,
            ),
            SelectableText(
              value,
              style: const TextStyle(fontFamily: 'monospace'),
            ),
          ],
        ),
      ),
      IconButton(
        tooltip: s.copyTechnicalReference(label ?? _fieldLabel(s, field!)),
        onPressed: () async {
          await Clipboard.setData(ClipboardData(text: value));
          if (context.mounted) {
            ScaffoldMessenger.of(
              context,
            ).showSnackBar(SnackBar(content: Text(s.technicalReferenceCopied)));
          }
        },
        icon: const Icon(Icons.copy, size: 18),
      ),
    ],
  );
}

String _metadataTitle(AppLocalizations s, String key) => switch (key) {
  'providerName' => s.detailProviderName,
  'providerDescription' => s.detailProviderDescription,
  'canonicalLabel' => s.detailCapability,
  'canonicalDescription' => s.detailCanonicalDefinition,
  'offeringName' => s.detailOffering,
  'offeringDescription' => s.detailOfferingDescription,
  'technicalName' => s.detailTechnicalName,
  'title' => s.detailContract,
  'description' => s.detailDescription,
  'version' => s.detailVersion,
  'agentName' => s.detailAgent,
  'agentDescription' => s.detailAgentDescription,
  'conceptLabel' => s.detailTarget,
  'definition' => s.detailDefinition,
  'conceptDescription' => s.detailDescription,
  _ => s.detailHistoricalName,
};

String _metadataField(AppLocalizations s, String key) => switch (key) {
  'role' => s.detailMetadataRole,
  'source' => s.detailMetadataSource,
  'sourceRevision' => s.detailMetadataSourceRevision,
  'language' => s.detailMetadataLanguage,
  'predicate' => s.detailMetadataPredicate,
  'graphIri' => s.detailMetadataGraph,
  'ontologyIri' => s.detailMetadataOntology,
  'edition' => s.detailMetadataEdition,
  _ => key,
};
