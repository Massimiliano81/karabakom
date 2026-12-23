// SPDX-License-Identifier: Apache-2.0
import 'dart:convert';
import 'package:flutter/material.dart';
import '../auth/auth_service.dart';
import '../l10n/app_localizations.dart';

class ApprovalPolicy extends StatefulWidget {
  const ApprovalPolicy({super.key, required this.authentication});
  final AuthenticationService authentication;
  @override
  State<ApprovalPolicy> createState() => _ApprovalPolicyState();
}

class _ApprovalPolicyState extends State<ApprovalPolicy> {
  static const path = '/api/v1/admin/automatic-approvals';
  String? revision;
  bool current = false, draft = false, loading = false;
  int? failure;
  late final int session;

  @override
  void initState() {
    super.initState();
    session = widget.authentication.sessionGeneration;
    request(false);
  }

  Future<void> request(bool save) async {
    if (loading || session != widget.authentication.sessionGeneration) return;
    final expected = revision;
    if (save && (expected == null || draft == current)) return;
    setState(() {
      loading = true;
      failure = null;
      revision = null;
    });
    try {
      final result = await widget.authentication.administratorRequest(
        save ? 'POST' : 'GET',
        path,
        save ? {'revision': expected, 'automaticApprovals': draft} : null,
      );
      if (!mounted || session != widget.authentication.sessionGeneration) {
        return;
      }
      if (result.statusCode != 200) {
        failure = result.statusCode;
        return;
      }
      final data = jsonDecode(utf8.decode(result.bodyBytes));
      if (data['independentManualReview'] != true ||
          data['automaticApprovals'] is! bool ||
          data['revision'] is! String ||
          data['revision'].isEmpty ||
          save && data['automaticApprovals'] != draft) {
        throw const FormatException();
      }
      current = draft = data['automaticApprovals'];
      revision = data['revision'];
    } catch (_) {
      failure = 0;
    } finally {
      if (mounted) setState(() => loading = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    if (session != widget.authentication.sessionGeneration) {
      return Text(s.registryUnauthorized);
    }
    return ListView(
      padding: const EdgeInsets.all(24),
      children: [
        Text(s.policies, style: Theme.of(context).textTheme.headlineSmall),
        const SizedBox(height: 16),
        if (loading) const LinearProgressIndicator(),
        if (failure != null)
          Text(failure == 409 ? s.offChanged : s.approvalFailed),
        if (revision != null) ...[
          SwitchListTile(
            title: Text(s.offAutomatic),
            subtitle: Text(s.offPolicyInfo),
            value: draft,
            onChanged: (value) => setState(() => draft = value),
          ),
          ListTile(
            leading: const Icon(Icons.verified_user_outlined),
            title: Text(s.offIndependent),
            subtitle: Text(s.offLocked),
          ),
          if (draft && !current) Text(s.offPolicyWarning),
        ],
        Wrap(
          spacing: 12,
          children: [
            FilledButton(
              onPressed: revision != null && draft != current
                  ? () => request(true)
                  : null,
              child: Text(s.usersSave),
            ),
            TextButton(
              onPressed: loading ? null : () => request(false),
              child: Text(s.refresh),
            ),
          ],
        ),
      ],
    );
  }
}
