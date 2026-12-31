# Changelog

All notable changes to this project are documented here. Versions follow [Semantic Versioning](https://semver.org/).

## [Unreleased]

### Added

- Names HAProxy refuses to load are reported. A `frontend` and a `backend` with the same name (`listen` and `defaults`
  included) are a warning for HAProxy 3.1 and 3.2 and an error from 3.3 on. Repeated backends, frontends or servers and
  an ambiguous `from` are errors.
- Conditions that use an ACL the section does not declare are an error, such as `use_backend api if is_api` without
  `acl is_api`. Predefined ACLs such as `METH_GET` are accepted, and lines inside `.if` blocks are not checked.

### Changed

- The README and release policy now expose the Monday stable cadence, one-release-per-week limit, 72-hour unchanged
  EAP window, reset and emergency rules, and the repository evidence required before promotion.
- Bundled HAProxy Config language server 0.16.0, from the upstream pre-release channel.

### Fixed

- Rename no longer leaves a config HAProxy refuses to load. It follows every reference to the name (stick tables,
  `track <backend>/<server>`, `http_auth()`, `do-resolve()`, `default-server … resolvers`, sample fetches, SPOE agents),
  edits the other `*.cfg` files of the project that refer to it, and tells `api` from `API`. It is refused when the new
  name is invalid or already taken, or when a reference could belong to two configs.
- `no log` no longer reports "'log' requires an address or 'global'". A `log` line without a target is still an error.
- A frontend directive in a `backend`, or a backend directive in a `frontend`, is a warning instead of an error when
  HAProxy ignores it and loads the config: `option httplog`, `timeout client`, `bind`, `monitor-uri` or `use_backend`
  in a backend, `balance` in a frontend. `unique-id-header` in a backend is not reported. What HAProxy refuses is
  still an error: `server` in a frontend, `bind` in `defaults`, and, from HAProxy 3.2 on, on/off options such as
  `option dontlognull` in a backend.
- `tcp-request content capture` in a backend is an error, because HAProxy does not load it.
- A line that ends in `\` is an error, because HAProxy does not continue lines: `bind :443 ssl \` followed by
  `crt site.pem` does not load. When the backslash is part of a value HAProxy accepts, it is a warning.
- The TLS protocol quick fixes no longer leave a config HAProxy refuses to start when a lower `ssl-max-ver` applies, nor
  turn TLS 1.3 back on where `no-tlsv13` disabled it. The message names the option to change first.
- The quick fix for `option forceclose` appears with the default HAProxy version instead of only with 2.4, and
  `redispatch` / `redisp` have one too. The plugin page no longer lists a fix for `option httpclose`, which is current.
- `tune.vars.check-max-size` in `global` is no longer reported as an unknown directive. HAProxy accepts it since 2.2.
- The `backend` live template no longer writes `HTTP/1.1\r\nHost:` in `option httpchk`, which HAProxy refuses since 2.8.
  It sets the `Host` header with `http-check send`.

## [0.10.7] - 2026-12-20

### Changed

- Bundled HAProxy Config language server 0.15.4.

### Fixed

- The language server no longer stops when a config references an ACL or map file below a directory the user cannot
  read (`acl blocked src -f /etc/haproxy/private/blocked.lst`), or when the project holds configs it can list but not
  open (a project rooted at `/` or `/etc`). Such files are treated as not found, and diagnostics keep coming.

## [0.10.6] - 2026-12-20

### Changed

- Bundled HAProxy Config language server 0.15.3.

### Fixed

- Keywords HAProxy refuses to load are errors that name the release that removed them and what to use instead:
  `option forceclose`, `option http-tunnel`, `option http_proxy`, `nbproc` and `tune.chksize` (2.5), `bind-process`
  (2.7), `monitor-net` (2.3), the proxy-level `grace` (2.5) and the rest of HAProxy's removed-keyword list (`block`,
  `redispatch`, `reqallow`, `rspdeny`, `appsession`, ...). They used to be only "deprecated" warnings or a bare
  "Unknown directive".
- The `loggers` section of HAProxy 3.5 is recognized.
- `track-sc3` and higher are accepted when `tune.stick-counters` allocates them; a counter above that limit is an
  error that names the setting to raise.
- `http-after-response del-acl` is accepted from HAProxy 2.8.
- An HTTP-only `option` such as `option httpclose` in a TCP section is a warning instead of an error: HAProxy ignores
  it and loads the config.

## [0.10.5] - 2026-12-19

### Changed

- Bundled HAProxy Config language server 0.15.2.

### Fixed

- Unit-less timeouts of 100 or more (such as `timeout client 50000` in Debian's default `haproxy.cfg`) are valid
  millisecond values and no longer get a warning that suggested `50000s`. Values below 100, such as
  `timeout connect 5`, still warn and offer both `5s` and `5ms`.
- `option httpclose`, `errorloc`, `tune.ssl.default-dh-param` and the `npn` server option are no longer reported
  as deprecated. `option accept-invalid-http-request` / `-response` are deprecated since HAProxy 3.1 with a
  migration hint, and `compression direction` is deprecated from HAProxy 3.4.
- `# region` / `# endregion` comment pairs fold, nested pairs included.

## [0.10.4] - 2026-12-18

### Changed

- Bundled HAProxy Config language server 0.15.1.

### Fixed

- A proxy now takes its mode from the `defaults` section it actually inherits: the last one above it (named or
  not) or the one named with `from`, following `defaults child from base` chains. A config with an HTTP `defaults`
  and frontend followed by a TCP `defaults` and frontend no longer reports a false "requires HTTP mode" error.

## [0.10.3] - 2026-12-17

### Changed

- Bundled HAProxy Config language server 0.15.0.

### Added

- Warning when a named `defaults` section is used both through `from` and implicitly in the same file, as HAProxy
  2.6+ reports at startup.

### Fixed

- A named `defaults` section that a following `frontend`, `backend` or `listen` inherits implicitly is no longer
  reported as never referenced, including across split configs.
- `trace` inside a `traces` section (HAProxy 3.1+) is no longer marked as deprecated in diagnostics, hover and
  completion.

## [0.10.2] - 2026-12-16

### Changed

- Bundled HAProxy Config language server 0.14.2.

### Fixed

- Prefixed and mixed-quote dynamic backend and server names (such as `use_backend be_%[req.hdr(host),lower]`,
  `use_backend be_"${APP_ENV}"`, `default_backend be_"${APP_ENV}"`, and `use-server srv_%[var(txn.slot)]`) no
  longer trigger false undefined-reference diagnostics or offer invalid renames.
- Dynamic `table` and cross-backend `track` targets no longer cause defined backends to be reported as never
  referenced.

## [0.10.1] - 2026-12-14

### Changed

- Bundled HAProxy Config language server 0.14.1.

### Fixed

- Go to Definition and Structure view keep the backend after a `log-format` containing an escaped hash
  or literal backslash. Adjacent quoted and unquoted fragments now form a single argument.
- Reformat Code preserves escaped trailing spaces and tabs.

## [0.10.0] - 2026-12-13

### Added

- *Help | HAProxy Language Support: Star on GitHub / Report Issue* opens the GitHub repository, a new issue or
  Discussions.
- An occasional request to rate the plugin or star it on GitHub, after five days with a validated HAProxy file
  over at least two weeks: never in the first session or while the IDE starts, at most twice, with *Later* and
  *Don't ask again*. No telemetry or network requests; links open only when clicked.

### Changed

- The Marketplace listing and README link to the GitHub repository first, and the README compares the HAProxy
  plugins on JetBrains Marketplace.

## [0.9.0] - 2026-12-13

### Changed

- Bundled HAProxy Config language server 0.13.0.
- The Plugin Verifier checks the stable IntelliJ IDEA 2026.3.1 (263.8311.190) instead of a 2026.3.1 preview build.

### Fixed

- Configs split across files (`haproxy -f /etc/haproxy/conf.d/`) are validated together: `from`, `use_backend`,
  `default_backend` and cache references resolve against the other `*.cfg` files of the project, so a `conf.d` layout
  no longer shows false "not defined in this file" warnings or "never referenced" information.
- Backends used through `table` (`track-sc0 … table st`), `server … track`, sample fetches (`sc_*`, `src_*`,
  `table_*`, `nbsrv`, `be_conn`, `queue`, `connslots`, `srv_is_up`), `stats scope`, a dynamic `use_backend %[…]` or
  the `use-backend` of an SPOE agent config are no longer reported as never referenced.

## [0.8.0] - 2026-12-11

### Added

- "Open in CertView" above `crt` and `ca-file` references, and in certificate hovers, when the
  [CertView X.509](https://plugins.jetbrains.com/plugin/30727-x-509-certificate-viewer) plugin is installed. It opens
  the certificate in CertView's viewer and shows the expiry of `crt` certificates. A setting turns it off.

## [0.7.0] - 2026-12-10

### Added

- HAProxy 3.5 as a validation target.
- A native ACME example (`examples/acme-haproxy-3.2.cfg`), checked against the bundled server in CI.

### Changed

- Bundled HAProxy Config language server 0.12.0. Every keyword documented by the HAProxy 2.4–3.5 configuration
  manuals is known with the version that introduced it, including the `acme` section, `ssl-f-use`, `cpu-policy`,
  `http-request pause`, and the `healthcheck`, `http-hardening`, `crt-store` and `traces` sections. Keywords removed
  in 3.5 (`dispatch`, `transparent`, `option transparent`, `master-worker`, the renamed `tune.quic.*` settings) are
  reported with a migration hint.

### Fixed

- Valid HAProxy 3.2+ configurations no longer show false unknown-directive errors for ACME, `ssl-f-use`,
  `cpu-policy`, `tune.bufsize.large`, `healthcheck` or `http-request pause`.

## [0.6.2] - 2026-12-09

### Added

- Tested examples for validation, TLS lint, certificate checks and HAProxy Kubernetes Ingress manifests.
- Community health files, structured issue forms and a pull request template.
- Installation, compatibility, feature-to-example and troubleshooting guidance.

### Changed

- The corpus test now asserts the documented examples against the bundled language server.

## [0.6.1] - 2026-12-09

- Bundled HAProxy Config language server 0.11.1 and expanded compatibility verification.
- Added a pinned public configuration corpus and 5,001-line performance check.

Earlier release notes are available in [GitHub Releases](https://github.com/JuanTorchia/gmm-haproxy-jetbrains/releases).

[0.8.0]: https://github.com/JuanTorchia/gmm-haproxy-jetbrains/compare/v0.7.0...v0.8.0
[0.7.0]: https://github.com/JuanTorchia/gmm-haproxy-jetbrains/compare/v0.6.2...v0.7.0
[0.6.2]: https://github.com/JuanTorchia/gmm-haproxy-jetbrains/compare/v0.6.1...v0.6.2
[0.6.1]: https://github.com/JuanTorchia/gmm-haproxy-jetbrains/compare/v0.6.0...v0.6.1
