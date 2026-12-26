// SPDX-License-Identifier: Apache-2.0
import 'package:flutter/material.dart';
import 'studio_theme.dart';
import 'semantic_editor.dart';
import 'semantic_explorer.dart';
import 'semantic_quality.dart';
import 'discovery_lab.dart';
import 'search_statistics.dart';
import 'package:karabakom_studio/l10n/app_localizations.dart';

import '../auth/auth_service.dart';
import '../ai/api.dart';
import '../ontologies/screen.dart';
import '../ai/workspace.dart';
import 'identity_provider_screen.dart';
import 'users_roles_screen.dart';
import 'approval_policy.dart';
import 'registry_screen.dart';
import 'registry_presentation.dart';

/// Authenticated layout. Destination contents remain separately approved work.
class ApplicationShell extends StatefulWidget {
  const ApplicationShell({
    super.key,
    required this.authenticationService,
    required this.onLogout,
    this.onLanguage,
  });

  final AuthenticationService authenticationService;
  final Future<void> Function() onLogout;
  final ValueChanged<Locale>? onLanguage;

  @override
  State<ApplicationShell> createState() => _ApplicationShellState();
}

class _ApplicationShellState extends State<ApplicationShell> {
  List<String> sectors = const [];
  bool expanded = true;
  final Set<String> collapsedGroups = {};
  String selected = 'registry';
  final _ai = GlobalKey<AiWorkspaceState>();

  final _users = GlobalKey<UsersRolesScreenState>();
  final _identity = GlobalKey<IdentityProviderScreenState>();

  Future<bool> _canLeave() =>
      _ai.currentState?.canLeave() ??
      _users.currentState?.canLeave() ??
      _identity.currentState?.canLeave() ??
      Future.value(true);

  Future<void> _select(String value) async {
    if (value == selected) return;
    if (!await _canLeave()) return;
    if (mounted) setState(() => selected = value);
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    final admin = widget.authenticationService.administrator;
    final registryRead = widget.authenticationService.registryRead;
    final bootstrap = widget.authenticationService.administratorBootstrap;
    final adminNavigation =
        widget.authenticationService.administratorNavigation;
    final adminPermissions =
        widget.authenticationService.administratorPermissions.toList()..sort();
    final usersAvailable =
        admin && !bootstrap && adminNavigation.contains('administration');
    final narrow = MediaQuery.sizeOf(context).width < 700;
    final canRegistry = admin
        ? !bootstrap && adminNavigation.contains('registry')
        : widget.authenticationService.accountState == 'ACTIVE' && registryRead;
    final canExplore = widget.authenticationService.canExploreConcepts;
    final canDiscover = widget.authenticationService.canDiscover;
    final fallback = !canRegistry && selected == 'registry';
    final lab = canDiscover && (selected == 'lab' || fallback);
    final statistics = widget.authenticationService.canReadStatistics;
    final explorer =
        canExplore && (selected == 'explorer' || fallback && !canDiscover);
    final showStatistics = statistics &&
        (selected == 'statistics' || fallback && !canDiscover && !canExplore);
    final usersSelected = selected == 'users';
    final destination = selected == 'identity'
        ? s.identityProvider
        : selected == 'policies'
        ? s.policies
        : selected == 'users'
        ? s.usersAndRoles
        : showStatistics
        ? s.statsTitle
        : lab
        ? s.discoveryLab
        : canRegistry && selected == 'quality'
        ? s.semanticQuality
        : explorer
        ? s.semanticExplorer
        : canRegistry && selected == 'editor'
        ? s.semanticEditor
        : canRegistry
        ? s.registry
        : s.noAvailableDestinations;
    final identity = admin
        ? s.localAdministrator
        : widget.authenticationService.displayName ?? s.authenticatedUser;
    final domains = canRegistry
        ? sectors.map((code) => domainLabel(s, code)).join(' · ')
        : '';
    final initials = identity
        .split(RegExp(r'[\s._@-]+'))
        .where((word) => word.isNotEmpty)
        .take(2)
        .map((word) => word.characters.first)
        .join()
        .toUpperCase();
    final scaler = MediaQuery.textScalerOf(context);
    final available =
        MediaQuery.sizeOf(context).width /
        (scaler.scale(14) / 14).clamp(1, double.infinity);
    final desktop = StudioLayout.desktop(context);
    final menuStyle = desktop
        ? null
        : const ButtonStyle(tapTargetSize: MaterialTapTargetSize.padded);

    Widget navigation({required bool compact}) {
      Widget item(
        String label,
        IconData icon, {
        bool selected = false,
        required VoidCallback onSelected,
      }) {
        return Padding(
          padding: const EdgeInsets.symmetric(horizontal: StudioLayout.gap),
          child: Tooltip(
            message: label,
            child: ListTile(
              contentPadding: compact ? EdgeInsets.zero : null,
              minLeadingWidth: compact ? 24 : null,
              horizontalTitleGap: compact ? 0 : null,
              selected: selected,
              selectedTileColor: const Color(0xFFD9F0F2),
              shape: RoundedRectangleBorder(
                borderRadius: BorderRadius.circular(12),
              ),
              leading: Icon(icon),
              title: compact
                  ? null
                  : Text(
                      label,
                      style: selected
                          ? const TextStyle(fontWeight: FontWeight.w700)
                          : null,
                    ),
              onTap: () {
                if (narrow) Navigator.of(context).pop();
                onSelected();
              },
            ),
          ),
        );
      }

      Widget group(
        String id,
        String label,
        IconData icon,
        List<Widget> children,
      ) {
        final isExpanded = !collapsedGroups.contains(id);
        return Column(
          children: [
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: StudioLayout.gap),
              child: Tooltip(
                message: label,
                child: ListTile(
                  contentPadding: compact
                      ? EdgeInsets.zero
                      : const EdgeInsets.symmetric(
                          horizontal: StudioLayout.gap,
                        ),
                  minLeadingWidth: 24,
                  horizontalTitleGap: compact ? 0 : StudioLayout.gap,
                  selected: false,
                  selectedTileColor: const Color(0xFFD9F0F2),
                  shape: RoundedRectangleBorder(
                    borderRadius: BorderRadius.circular(12),
                  ),
                  leading: Icon(icon),
                  title: compact
                      ? null
                      : Text(
                          label,
                          style: const TextStyle(fontWeight: FontWeight.w600),
                        ),
                  trailing: compact
                      ? null
                      : Icon(
                          isExpanded ? Icons.expand_less : Icons.expand_more,
                        ),
                  onTap: () => setState(() {
                    if (compact) {
                      expanded = true;
                      collapsedGroups.remove(id);
                    } else if (isExpanded) {
                      collapsedGroups.add(id);
                    } else {
                      collapsedGroups.remove(id);
                    }
                  }),
                ),
              ),
            ),
            if (isExpanded && !compact)
              Padding(
                padding: const EdgeInsets.only(left: StudioLayout.margin),
                child: Column(children: children),
              ),
          ],
        );
      }

      return SafeArea(
        child: ListView(
          children: [
            if (canRegistry)
              item(
                s.registry,
                Icons.inventory_2_outlined,
                selected: selected == 'registry',
                onSelected: () => _select('registry'),
              ),
            if (canExplore || canRegistry)
              group('tools', s.tools, Icons.build_outlined, [
                if (canExplore)
                  item(
                    s.semanticExplorer,
                    Icons.account_tree_outlined,
                    selected: explorer,
                    onSelected: () => _select('explorer'),
                  ),
                if (canRegistry) ...[
                  item(
                    s.semanticEditor,
                    Icons.edit_outlined,
                    selected: selected == 'editor',
                    onSelected: () => _select('editor'),
                  ),
                  item(
                    s.semanticQuality,
                    Icons.assessment_outlined,
                    selected: selected == 'quality',
                    onSelected: () => _select('quality'),
                  ),
                ],
              ]),
            if (canDiscover)
              item(
                s.discoveryLab,
                Icons.science_outlined,
                selected: lab,
                onSelected: () => _select('lab'),
              ),
            if (statistics)
              item(
                s.statsTitle,
                Icons.bar_chart_outlined,
                selected: showStatistics,
                onSelected: () => _select('statistics'),
              ),
            if (admin) ...[
              group(
                'administration',
                s.administration,
                Icons.admin_panel_settings_outlined,
                [
                  item(
                    s.identityProvider,
                    Icons.vpn_key_outlined,
                    selected: selected == 'identity',
                    onSelected: () => _select('identity'),
                  ),
                  if (usersAvailable)
                    item(
                      s.usersAndRoles,
                      Icons.group_outlined,
                      selected: usersSelected,
                      onSelected: () => _select('users'),
                    ),
                  if (widget.authenticationService.canManageOntologies)
                    item(
                      s.ontTitle,
                      Icons.account_tree_outlined,
                      selected: selected == 'ontologies',
                      onSelected: () => _select('ontologies'),
                    ),
                  if (widget.authenticationService.canManageAiProviders)
                    item(
                      s.aiAdministration,
                      Icons.hub_outlined,
                      selected: selected == 'ai',
                      onSelected: () => _select('ai'),
                    ),
                  if (usersAvailable)
                    item(
                      s.policies,
                      Icons.policy_outlined,
                      selected: selected == 'policies',
                      onSelected: () => _select('policies'),
                    ),
                ],
              ),
            ],
          ],
        ),
      );
    }

    return Theme(
      data: desktop ? studioCompactTheme(Theme.of(context)) : Theme.of(context),
      child: Scaffold(
        drawer: narrow ? Drawer(child: navigation(compact: false)) : null,
        appBar: AppBar(
          toolbarHeight: desktop ? StudioLayout.toolbar : kToolbarHeight,
          backgroundColor: StudioLayout.header,
          foregroundColor: Colors.white,
          elevation: 0,
          scrolledUnderElevation: 0,
          centerTitle: false,
          leading: narrow
              ? null
              : IconButton(
                  tooltip: expanded ? s.collapseNavigation : s.expandNavigation,
                  icon: Icon(expanded ? Icons.menu_open : Icons.menu),
                  onPressed: () => setState(() => expanded = !expanded),
                ),
          titleSpacing: narrow ? 0 : 8,
          title: Row(
            mainAxisSize: MainAxisSize.min,
            children: [
              Image.asset(
                'assets/branding/karabakom-k.png',
                width: 32,
                height: 32,
              ),
              if (available >= 380) ...[
                const SizedBox(width: StudioLayout.gap),
                if (available >= 740)
                  Text(s.productName, style: StudioLayout.brand)
                else
                  Flexible(
                    child: Text(
                      s.productName,
                      style: StudioLayout.brand,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                    ),
                  ),
              ],
              if (available >= 740 && domains.isNotEmpty) ...[
                StudioLayout.separator,
                const Icon(Icons.domain_outlined, size: 20),
                const SizedBox(width: StudioLayout.gap),
                Flexible(
                  child: Tooltip(
                    message: domains,
                    child: Text(
                      domains,
                      style: StudioLayout.headerLabel,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                    ),
                  ),
                ),
              ],
            ],
          ),
          actions: [
            PopupMenuButton<String>(
              style: menuStyle,
              tooltip: s.interfaceLanguage,
              initialValue: s.localeName,
              onSelected: (value) => widget.onLanguage?.call(Locale(value)),
              itemBuilder: (_) => [
                PopupMenuItem(value: 'en', child: Text(s.englishLanguage)),
                if (widget.onLanguage != null)
                  const PopupMenuItem(value: 'it', child: Text('Italiano')),
              ],
              child: Row(
                children: [
                  const Icon(Icons.language, size: 20),
                  if (available >= 580) ...[
                    const SizedBox(width: StudioLayout.gap),
                    Text(
                      s.localeName == 'it' ? 'Italiano' : s.englishLanguage,
                      style: StudioLayout.headerLabel,
                    ),
                  ],
                  const Icon(Icons.arrow_drop_down),
                ],
              ),
            ),
            StudioLayout.separator,
            PopupMenuButton<String>(
              style: menuStyle,
              tooltip: s.userMenu,
              onSelected: (value) async {
                if (value == 'logout' && await _canLeave() && mounted) {
                  await widget.onLogout();
                }
              },
              itemBuilder: (_) => [
                PopupMenuItem(
                  enabled: false,
                  child: Text(
                    identity,
                    style: Theme.of(context).textTheme.bodyMedium,
                  ),
                ),
                const PopupMenuDivider(),
                PopupMenuItem(value: 'logout', child: Text(s.logout)),
              ],
              child: Padding(
                padding: const EdgeInsetsDirectional.only(
                  end: StudioLayout.gap,
                ),
                child: Row(
                  children: [
                    CircleAvatar(
                      radius: StudioLayout.margin,
                      backgroundColor: StudioLayout.avatar,
                      foregroundColor: StudioLayout.header,
                      child: scaler.scale(14) > 18 || initials.isEmpty
                          ? const Icon(Icons.person_outline, size: 20)
                          : Text(
                              initials,
                              style: const TextStyle(fontSize: 12),
                            ),
                    ),
                    if (available >= 900) ...[
                      const SizedBox(width: StudioLayout.gap),
                      ConstrainedBox(
                        constraints: const BoxConstraints(maxWidth: 240),
                        child: Text(
                          identity,
                          style: StudioLayout.headerLabel,
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                        ),
                      ),
                    ],
                    const Icon(Icons.arrow_drop_down),
                  ],
                ),
              ),
            ),
          ],
        ),
        body: Row(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            if (!narrow)
              SizedBox(
                width: expanded ? StudioLayout.sidebar : 64,
                child: Material(
                  color: const Color(0xFFF4F7F9),
                  child: navigation(compact: !expanded),
                ),
              ),
            Expanded(
              child: ColoredBox(
                color: Colors.white,
                child: showStatistics
                    ? SearchStatistics(
                        key: ValueKey(widget.authenticationService.sessionGeneration),
                        authentication: widget.authenticationService,
                      )
                    : lab
                    ? DiscoveryLab(
                        key: ValueKey(widget.authenticationService.sessionGeneration),
                        authentication: widget.authenticationService,
                      )
                    : canRegistry && selected == 'registry'
                    ? RegistryScreen(
                        onSectors: (values) => setState(() => sectors = values),
                        authenticationService: widget.authenticationService,
                      )
                    : canRegistry && selected == 'quality'
                    ? SemanticQuality(
                        key: ValueKey(widget.authenticationService.sessionGeneration),
                        authentication: widget.authenticationService,
                      )
                    : explorer
                    ? SemanticExplorer(
                        key: ValueKey(widget.authenticationService.sessionGeneration),
                        authentication: widget.authenticationService,
                      )
                    : canRegistry && selected == 'editor'
                    ? SemanticEditor(
                        key: ValueKey(widget.authenticationService.sessionGeneration),
                        authentication: widget.authenticationService,
                      )
                    : selected == 'ontologies' &&
                          widget.authenticationService.canManageOntologies
                    ? OntologyScreen(
                        key: ValueKey(widget.authenticationService.sessionGeneration),
                        authentication: widget.authenticationService,
                      )
                    : selected == 'policies' && usersAvailable
                    ? ApprovalPolicy(
                        authentication: widget.authenticationService,
                      )
                    : selected == 'ai' &&
                          widget.authenticationService.canManageAiProviders
                    ? Material(
                        color: Colors.white,
                        child: AiWorkspace(
                          key: _ai,
                          api: AdministratorAiApi(widget.authenticationService),
                        ),
                      )
                    : admin
                    ? SingleChildScrollView(
                        padding: const EdgeInsets.all(StudioLayout.margin),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Wrap(
                              crossAxisAlignment: WrapCrossAlignment.center,
                              spacing: StudioLayout.section,
                              children: [
                                Text(
                                  '${s.usersAdminRole} · ${widget.authenticationService.administratorRoles.contains("ALL") ? s.usersRoleAll : s.usersUnavailable}',
                                ),
                                PermissionDetails(
                                  key: ValueKey(usersSelected),
                                  permissions:
                                      widget
                                          .authenticationService
                                          .administratorPermissionsReported
                                      ? adminPermissions
                                      : null,
                                ),
                              ],
                            ),
                            const SizedBox(height: 12),
                            usersSelected && usersAvailable
                                ? UsersRolesScreen(
                                    key: _users,
                                    authenticationService:
                                        widget.authenticationService,
                                  )
                                : IdentityProviderScreen(
                                    key: _identity,
                                    authenticationService:
                                        widget.authenticationService,
                                  ),
                          ],
                        ),
                      )
                    : SingleChildScrollView(
                        padding: const EdgeInsets.all(StudioLayout.margin),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            ...[
                              Text(
                                destination,
                                style: Theme.of(context)
                                    .textTheme
                                    .headlineMedium
                                    ?.copyWith(fontWeight: FontWeight.w700),
                              ),
                              const SizedBox(height: 8),
                              if (widget.authenticationService.accountState !=
                                  null)
                                Chip(
                                  label: Text(
                                    '${s.usersStatus}: ${switch (widget.authenticationService.accountState) {
                                      'PENDING' => s.usersPending,
                                      'DISABLED' => s.usersDisabled,
                                      'ACTIVE' => s.usersActive,
                                      _ => s.usersUnavailable,
                                    }}',
                                  ),
                                ),
                              Text(
                                widget.authenticationService.accountState ==
                                        'PENDING'
                                    ? s.usersPendingMessage
                                    : widget
                                              .authenticationService
                                              .accountState ==
                                          'DISABLED'
                                    ? s.usersDisabledMessage
                                    : registryRead
                                    ? s.destinationPending
                                    : s.usersRestrictedMessage,
                              ),
                              if (widget.authenticationService.accountState ==
                                      'PENDING' ||
                                  widget.authenticationService.accountState ==
                                      'ACTIVE')
                                TextButton.icon(
                                  onPressed: () async {
                                    try {
                                      await widget.authenticationService
                                          .refreshOrdinarySession();
                                      if (mounted) setState(() {});
                                    } catch (_) {
                                      if (context.mounted) {
                                        ScaffoldMessenger.of(
                                          context,
                                        ).showSnackBar(
                                          SnackBar(
                                            content: Text(s.usersRequestFailed),
                                          ),
                                        );
                                      }
                                    }
                                  },
                                  icon: const Icon(Icons.refresh),
                                  label: Text(s.usersCheckAccess),
                                ),
                            ],
                          ],
                        ),
                      ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}
