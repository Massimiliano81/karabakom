# R1.10.B.2 Users & Roles Studio qualification

## Scope and baseline

The maintainer formally accepted the R1.10.B.1 backend qualification at `e835ff94846f3a62e958a6021a65fdcc240240f2`. This increment implements only the approved Flutter Users & Roles workspace and related Application Shell account-state presentation. The administrative REST architecture and backend are unchanged. R1.10.B.3 remains the live packaged Web and Windows workflow qualification; full R1.10.B acceptance also requires maintainer visual acceptance.

## Implemented behavior

Initialized Local Administrator navigation uses `/api/v1/admin/status` and exposes Users & Roles only when the server reports administrative navigation. The shell displays the server-reported ALL role and application permissions. Restricted bootstrap retains only the Identity Provider destination. Registry remains one unavailable destination. Ordinary session state and effective Registry permission come from `/api/v1/auth/session`: pending and disabled accounts get dedicated messages without protected navigation, and active accounts with no usable permission get a distinct restricted message. Check access refreshes the same authenticated session; sign-out uses the existing shell control.

The Users tab uses server `offset`, `limit`, `search` and `state`, with a selected detail and a stacked narrow layout. The reserved Local Administrator is read only. The fixed Roles tab is read only and uses the backend permission matrix; AUDITOR explicitly has no implemented audit-read operation. Ordinary role selections and managed exact jurisdictions remain drafts until Save sends complete replacement values for changed fields with the current version. Legacy direct permissions remain separate and may only be explicitly revoked after confirmation. Disabling requires confirmation. Committed responses update displayed state. A 409 preserves the draft, fetches the latest detail and blocks further mutations until the administrator explicitly loads it. Session and selection generations reject stale responses. No credentials or session tokens are persisted by this increment.

The review jurisdiction editor is an advanced JSON field for the existing exact revision-to-jurisdiction map. It validates the current backend structure and exact resource identifiers before PATCH; the backend remains the final authority. No lookup subsystem or dependencies were added.

## Visual evidence

The supplied `roles.png` mockup was available and inspected. Widget screenshots use synthetic users and no live account data:

- [Wide users list](evidence/r1-10-b-2/users-wide.png), [pending user detail](evidence/r1-10-b-2/pending-detail-wide.png), [role assignment](evidence/r1-10-b-2/role-assignment-wide.png).
- [Read-only Local Administrator](evidence/r1-10-b-2/local-administrator-wide.png), [Roles catalog](evidence/r1-10-b-2/roles-wide.png).
- [Narrow users layout](evidence/r1-10-b-2/users-narrow.png), [pending access message](evidence/r1-10-b-2/pending-access-narrow.png).

Compared with the mockup, the implementation retains the official K logo, light Material 3 shell, teal navigation selection, neutral sidebar and master-detail direction. It uses existing Material segmented buttons, cards and table spacing. The mockup's illustrative Add User and broad audit wording were omitted because the backend does not support those actions. The reserved administrator is shown with protected status rather than the mockup's ordinary Active badge. Review jurisdictions use a compact expandable exact-contract editor. Narrow windows stack the detail beneath the list.

## Verification and review

| Check | State | Evidence |
| --- | --- | --- |
| Flutter analysis | PASS | `flutter analyze` on the changed frontend. |
| Affected Flutter tests | PASS | `flutter test test/users_roles_screen_test.dart test/studio_app_test.dart test/auth_service_test.dart test/identity_provider_screen_test.dart`. Synthetic REST fixtures cover navigation, restricted bootstrap, reserved account, multiple roles, versioned save, paging/search/filter, jurisdictions, conflict, legacy revocation, disable/enable, expired session, stale selection response, pending/disabled presentation and visual goldens. |
| Web release build | PASS | `flutter build web --release --base-href /studio/ --no-web-resources-cdn`. |
| Windows release build | PASS | `flutter build windows --release`. |
| Live packaged Web/Windows workflow | NOT_RUN | Reserved for R1.10.B.3; this increment verifies Flutter against qualified contract fixtures. |
| Linux/macOS builds | NOT_RUN | Host is Windows; project compatibility is preserved but native builds require those hosts. |
| Backend campaign | REUSED | R1.10.B.1 acceptance at the baseline commit; backend sources and contracts were not changed. |

An independent critical implementation review identified six material issues: lost save confirmation, post-conflict mutation, incomplete jurisdiction validation, missing ALL presentation, stale selection response and pagination beyond the API offset bound. These were corrected within this increment. The independent reviewer verified all six corrections and reported PASS; `git diff --check` found no whitespace errors. No package dependency changed.
