// SPDX-License-Identifier: Apache-2.0
import 'package:flutter/material.dart';
import 'package:karabakom_studio/l10n/app_localizations.dart';

import '../auth/auth_service.dart';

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

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    final admin = widget.authenticationService.administrator;
    final registryRead = widget.authenticationService.registryRead;
    final narrow = MediaQuery.sizeOf(context).width < 700;
    final destination = admin
        ? s.identityProvider
        : registryRead
        ? s.registry
        : s.noAvailableDestinations;
    final identity = admin
        ? s.localAdministrator
        : widget.authenticationService.subject ?? s.authenticatedUser;

    Widget navigation({required bool compact}) {
      Widget item(String label, IconData icon, {bool selected = false}) {
        return Tooltip(
          message: label,
          child: ListTile(
            dense: true,
            selected: selected,
            leading: Icon(icon),
            title: compact ? null : Text(label),
            onTap: selected
                ? () {
                    if (narrow) Navigator.of(context).pop();
                  }
                : null,
          ),
        );
      }

      Widget group(
        String label,
        IconData icon,
        List<Widget> children, {
        bool selected = false,
      }) {
        final isExpanded = !collapsedGroups.contains(label);
        return Column(
          children: [
            Tooltip(
              message: label,
              child: ListTile(
                dense: true,
                selected:
                    selected || (admin && compact && label == s.administration),
                leading: Icon(icon),
                title: compact ? null : Text(label),
                trailing: compact
                    ? null
                    : Icon(isExpanded ? Icons.expand_less : Icons.expand_more),
                onTap: () => setState(() {
                  if (isExpanded) {
                    collapsedGroups.add(label);
                  } else {
                    collapsedGroups.remove(label);
                  }
                }),
              ),
            ),
            if (isExpanded && !compact) ...children,
          ],
        );
      }

      return SafeArea(
        child: ListView(
          children: admin
              ? [
                  group(s.administration, Icons.admin_panel_settings_outlined, [
                    item(
                      s.identityProvider,
                      Icons.vpn_key_outlined,
                      selected: true,
                    ),
                    item(s.usersAndRoles, Icons.people_outline),
                    item(s.policies, Icons.policy_outlined),
                    item(s.auditTrail, Icons.history_outlined),
                  ]),
                ]
              : registryRead
              ? [
                  group(s.registry, Icons.inventory_2_outlined, [
                    item(s.providers, Icons.business_outlined),
                    item(s.capabilities, Icons.extension_outlined),
                    item(s.approvals, Icons.fact_check_outlined),
                    item(s.triage, Icons.rule_outlined),
                  ], selected: true),
                  group(s.tools, Icons.build_outlined, [
                    item(s.semanticExplorer, Icons.account_tree_outlined),
                    item(s.semanticEditor, Icons.edit_outlined),
                    item(s.validation, Icons.verified_outlined),
                    item(s.semanticQuality, Icons.assessment_outlined),
                    item(s.discoveryLab, Icons.science_outlined),
                    item(s.sparqlConsole, Icons.terminal_outlined),
                  ]),
                  item(s.systemHealth, Icons.monitor_heart_outlined),
                ]
              : [],
        ),
      );
    }

    return Scaffold(
      drawer: narrow ? Drawer(child: navigation(compact: false)) : null,
      appBar: AppBar(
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
              width: 30,
              height: 30,
            ),
            const SizedBox(width: 10),
            Flexible(
              child: Text(s.productName, overflow: TextOverflow.ellipsis),
            ),
          ],
        ),
        actions: [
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
        children: [
          if (!narrow)
            SizedBox(
              width: expanded ? 240 : 72,
              child: Material(
                color: Theme.of(context).colorScheme.surfaceContainerLow,
                child: navigation(compact: !expanded),
              ),
            ),
          Expanded(
            child: Align(
              alignment: Alignment.topLeft,
              child: Padding(
                padding: const EdgeInsets.all(24),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      destination,
                      style: Theme.of(context).textTheme.headlineSmall,
                    ),
                    const SizedBox(height: 12),
                    Text(
                      registryRead || admin
                          ? s.destinationPending
                          : s.insufficientAuthorization,
                    ),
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
