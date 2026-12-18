// SPDX-License-Identifier: Apache-2.0
import 'package:flutter/material.dart';
import 'package:karabakom_studio/l10n/app_localizations.dart';

import '../auth/auth_service.dart';
import 'identity_provider_screen.dart';
import 'users_roles_screen.dart';
import 'registry_screen.dart';

/// Authenticated layout. Destination contents remain separately approved work.
class ApplicationShell extends StatefulWidget {
  const ApplicationShell({
    super.key,
    required this.authenticationService,
    required this.onLogout,
  });

  final AuthenticationService authenticationService;
  final Future<void> Function() onLogout;

  @override
  State<ApplicationShell> createState() => _ApplicationShellState();
}

class _ApplicationShellState extends State<ApplicationShell> {
  bool expanded = true;
  final Set<String> collapsedGroups = {};
  String selected = 'registry';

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
    final usersSelected = selected == 'users';
    final destination = selected == 'identity'
        ? s.identityProvider
        : selected == 'users'
        ? s.usersAndRoles
        : canRegistry
        ? s.registry
        : s.noAvailableDestinations;
    final identity = admin
        ? s.localAdministrator
        : widget.authenticationService.subject ?? s.authenticatedUser;

    Widget navigation({required bool compact}) {
      Widget item(
        String label,
        IconData icon, {
        bool selected = false,
        VoidCallback? onSelected,
      }) {
        return Padding(
          padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 3),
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
              onTap: onSelected == null
                  ? null
                  : () {
                      onSelected();
                      if (narrow) Navigator.of(context).pop();
                    },
            ),
          ),
        );
      }

      Widget group(String label, IconData icon, List<Widget> children) {
        final isExpanded = !collapsedGroups.contains(label);
        return Column(
          children: [
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 3),
              child: Tooltip(
                message: label,
                child: ListTile(
                  contentPadding: compact ? EdgeInsets.zero : null,
                  minLeadingWidth: compact ? 24 : null,
                  horizontalTitleGap: compact ? 0 : null,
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
                    if (isExpanded) {
                      collapsedGroups.add(label);
                    } else {
                      collapsedGroups.remove(label);
                    }
                  }),
                ),
              ),
            ),
            if (isExpanded && !compact)
              Padding(
                padding: const EdgeInsets.only(left: 20),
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
                onSelected: () => setState(() => selected = 'registry'),
              ),
            group(s.tools, Icons.build_outlined, [
              item(s.semanticEditor, Icons.edit_outlined),
              item(s.semanticExplorer, Icons.account_tree_outlined),
              item(s.validation, Icons.verified_outlined),
              item(s.semanticQuality, Icons.assessment_outlined),
            ]),
            group(s.playground, Icons.science_outlined, [
              item(s.discoveryLab, Icons.science_outlined),
              item(s.sparqlConsole, Icons.terminal_outlined),
            ]),
            item(s.systemHealth, Icons.monitor_heart_outlined),
            if (admin) ...[
              group(s.administration, Icons.admin_panel_settings_outlined, [
                item(
                  s.identityProvider,
                  Icons.vpn_key_outlined,
                  selected: selected == 'identity',
                  onSelected: () => setState(() => selected = 'identity'),
                ),
                if (usersAvailable)
                  item(
                    s.usersAndRoles,
                    Icons.group_outlined,
                    selected: usersSelected,
                    onSelected: () => setState(() => selected = 'users'),
                  ),
                item(s.policies, Icons.policy_outlined),
                item(s.auditTrail, Icons.history_outlined),
              ]),
            ],
          ],
        ),
      );
    }

    return Scaffold(
      drawer: narrow ? Drawer(child: navigation(compact: false)) : null,
      appBar: AppBar(
        toolbarHeight: 72,
        backgroundColor: const Color(0xFFFAFBFC),
        bottom: PreferredSize(
          preferredSize: const Size.fromHeight(1),
          child: Container(height: 1, color: const Color(0xFFE7EBEF)),
        ),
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
              width: 38,
              height: 38,
            ),
            const SizedBox(width: 10),
            Flexible(
              child: Text(
                s.productName,
                overflow: TextOverflow.ellipsis,
                style: Theme.of(
                  context,
                ).textTheme.titleLarge?.copyWith(fontWeight: FontWeight.w700),
              ),
            ),
          ],
        ),
        actions: [
          Padding(
            padding: const EdgeInsetsDirectional.only(end: 8),
            child: Tooltip(
              message: s.interfaceLanguage,
              child: DropdownButtonHideUnderline(
                child: DropdownButton<String>(
                  value: 'en',
                  items: [
                    DropdownMenuItem(
                      value: 'en',
                      child: Text(s.englishLanguage),
                    ),
                  ],
                  onChanged: (_) {},
                ),
              ),
            ),
          ),
          PopupMenuButton<String>(
            tooltip: s.userMenu,
            icon: const Icon(Icons.account_circle_outlined),
            onSelected: (value) {
              if (value == 'logout') widget.onLogout();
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
          ),
        ],
      ),
      body: Row(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          if (!narrow)
            SizedBox(
              width: expanded ? 296 : 76,
              child: Material(
                color: const Color(0xFFF4F7F9),
                child: navigation(compact: !expanded),
              ),
            ),
          Expanded(
            child: ColoredBox(
              color: Colors.white,
              child: canRegistry && selected == 'registry'
                  ? RegistryScreen(
                      authenticationService: widget.authenticationService,
                    )
                  : admin
                  ? SingleChildScrollView(
                      padding: const EdgeInsets.all(32),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            s.usersAdminStatus(
                              widget.authenticationService.administratorRoles
                                      .contains('ALL')
                                  ? s.usersRoleAll
                                  : s.usersUnavailable,
                              adminPermissions.isEmpty
                                  ? s.usersUnavailable
                                  : adminPermissions.join(', '),
                            ),
                            style: Theme.of(context).textTheme.bodySmall,
                          ),
                          const SizedBox(height: 12),
                          usersSelected && usersAvailable
                              ? UsersRolesScreen(
                                  authenticationService:
                                      widget.authenticationService,
                                )
                              : IdentityProviderScreen(
                                  authenticationService:
                                      widget.authenticationService,
                                ),
                        ],
                      ),
                    )
                  : SingleChildScrollView(
                      padding: const EdgeInsets.all(32),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          ...[
                            Text(
                              destination,
                              style: Theme.of(context).textTheme.headlineMedium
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
                                  : widget.authenticationService.accountState ==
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
    );
  }
}
