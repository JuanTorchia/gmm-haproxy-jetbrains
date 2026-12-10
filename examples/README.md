# HAProxy examples

Open this directory as a project after installing the plugin. The files are deliberately small so each editor feature is easy to find.

| Example | What it demonstrates |
|---|---|
| [`production-ready.cfg`](production-ready.cfg) | A clean HTTP frontend/backend, completion, hover, navigation and formatting |
| [`acme-haproxy-3.2.cfg`](acme-haproxy-3.2.cfg) | Native ACME, `ssl-f-use`, `cpu-policy` and `http-request pause` validated against HAProxy 3.2 |
| [`diagnostics.cfg`](diagnostics.cfg) | Removed directives, undefined backends and unitless timeouts |
| [`tls-security.cfg`](tls-security.cfg) | TLS profile lint for obsolete protocols |
| [`certificate-checks.cfg`](certificate-checks.cfg) | Certificate parsing and expiry diagnostics |
| [`kubernetes-ingress.yaml`](kubernetes-ingress.yaml) | HAProxy Kubernetes Ingress annotation validation |

The CI corpus test opens every file through the bundled language server and asserts the expected diagnostics. Some files are intentionally invalid; do not use them unchanged in production.
