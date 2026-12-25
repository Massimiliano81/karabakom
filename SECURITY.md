# Reporting a security issue

Karabakom is in development. Include the exact commit or package version
in your report. No public release support window has been announced.

## Report privately

Open [Security](https://github.com/Massimiliano81/karabakom/security)
and choose **Report a vulnerability** if available. If you cannot see that
option, open a public issue asking only for a private security contact.
Wait for a private channel before sharing any details. For a private
installation, also contact your own incident response team.

Please keep reports, reproductions and patches out of public issues,
discussions and pull requests until coordinated disclosure. See
[GitHub's private reporting instructions](https://docs.github.com/en/code-security/how-tos/report-and-fix-vulnerabilities/report-privately).

## What to include privately

- Affected component, revision, installation type and relevant settings.
- Required permissions, expected behavior, observed behavior and impact.
- Minimal steps using synthetic data on an installation you control.
- Redacted diagnostics and a safe way to contact you.

Omit tokens, cookies, passwords, private keys, provider credentials, customer
data, registration documents, database copies and unfiltered logs. If a
credential was exposed, ask the installation owner to revoke or rotate it.
Stop testing if you encounter someone else's information.

## Operating an installation

Use [deployment guidance](docs/platform-deployment.md) for trusted TLS,
bootstrap, identity configuration, logging and isolated restoration.
Keep Local Administrator access separate from provider and reader identities.
Review destination permissions before enabling any external communication.
Report unexpected access to private registrations or disclosures to a model
through the same private channel.
