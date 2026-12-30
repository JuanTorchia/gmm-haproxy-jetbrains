# HAProxy Language Support for JetBrains IDEs

[![JetBrains Marketplace](https://img.shields.io/jetbrains/plugin/v/35273?label=JetBrains%20Marketplace&logo=jetbrains)](https://plugins.jetbrains.com/plugin/35273-haproxy-language-support)
[![Downloads](https://img.shields.io/jetbrains/plugin/d/35273?label=Downloads)](https://plugins.jetbrains.com/plugin/35273-haproxy-language-support)
[![Build](https://github.com/JuanTorchia/gmm-haproxy-jetbrains/actions/workflows/build.yml/badge.svg)](https://github.com/JuanTorchia/gmm-haproxy-jetbrains/actions/workflows/build.yml)
[![CodeQL](https://github.com/JuanTorchia/gmm-haproxy-jetbrains/actions/workflows/codeql.yml/badge.svg)](https://github.com/JuanTorchia/gmm-haproxy-jetbrains/actions/workflows/codeql.yml)
[![Bundled server drift](https://github.com/JuanTorchia/gmm-haproxy-jetbrains/actions/workflows/server-pin-check.yml/badge.svg)](https://github.com/JuanTorchia/gmm-haproxy-jetbrains/actions/workflows/server-pin-check.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)
[![GitHub stars](https://img.shields.io/github/stars/JuanTorchia/gmm-haproxy-jetbrains?style=social)](https://github.com/JuanTorchia/gmm-haproxy-jetbrains)

**Version-aware HAProxy configuration support for IntelliJ IDEA, PyCharm and other JetBrains IDEs.**
Catch config mistakes while editing instead of when HAProxy refuses to reload.

[Install from JetBrains Marketplace](https://plugins.jetbrains.com/plugin/35273-haproxy-language-support) ·
[Star on GitHub](https://github.com/JuanTorchia/gmm-haproxy-jetbrains) ·
[Report an issue](https://github.com/JuanTorchia/gmm-haproxy-jetbrains/issues/new/choose)

The plugin runs the same language server as the
[HAProxy Config extension for VS Code](https://marketplace.visualstudio.com/items?itemName=gmm.gmm-haproxy-vscode)
(also on [Open VSX](https://open-vsx.org/extension/gmm/gmm-haproxy-vscode)), so validation rules and
documentation are identical in both editors.

Built and maintained by [Juan Torchia](https://github.com/JuanTorchia) as part of
[GMM Software Solutions](https://gmmhub.net/). Guide: [gmmhub.net/haproxy-config-check](https://gmmhub.net/haproxy-config-check).

## Quality evidence and release cadence

Changes accumulate on [`main`](https://github.com/JuanTorchia/gmm-haproxy-jetbrains/commits/main) and stay under
[Unreleased](CHANGELOG.md#unreleased) until promotion. Pull requests run the [Build](.github/workflows/build.yml)
workflow, which builds and tests the plugin on Linux, runs Plugin Verifier, scans the resolved Maven inventory,
and smoke-tests Windows and macOS. [CodeQL](.github/workflows/codeql.yml) is a separate required check, and the
[bundled server drift](.github/workflows/server-pin-check.yml) workflow compares the pinned language server with
the latest Open VSX release.

Stable releases are limited to one per week, on Monday. The exact candidate from `main` must remain available in
the opt-in JetBrains Marketplace `eap` channel for at least 72 continuous hours with the same functional code,
green required checks, a current drift check, and no known regression. Selecting a later candidate restarts the
window. Only remediation for a disclosed CVE or a critical crash may bypass the cadence or shorten the window.

The [release policy](docs/RELEASE_POLICY.md) defines the evidence and supported commands. See [Install](#install)
to opt into EAP, the [release history](https://github.com/JuanTorchia/gmm-haproxy-jetbrains/releases),
[CONTRIBUTING](CONTRIBUTING.md), [dependency health](docs/DEPENDENCY_HEALTH.md), and the
[private vulnerability reporting policy](SECURITY.md).

## Features

- **Version-aware validation** for HAProxy 2.4 to 3.5: unknown or removed directives, directives in the wrong
  section, missing arguments, out-of-range ports, unitless timeouts, deprecated options and `use_backend`
  targets that do not exist.
- **Names HAProxy refuses**: a frontend and a backend with the same name (a warning in HAProxy 3.1 and 3.2, an error
  from 3.3 on), repeated backends or servers, and conditions that use an ACL the section does not declare.
- **Routing lint**: the config is valid, but it does not route the way it reads.
  - Rules written after ones HAProxy evaluates later (for example `http-request` below `use_backend`).
  - `use_backend` rules that can never match after an unconditional `use_backend`, and the `default_backend`
    it leaves unused.
  - ACLs defined but never used in a condition (shown faded).
  - Frontends, backends and listens without `timeout client`, `connect` or `server`, counting their defaults.
  - `acl -f` and `map()` files that are not next to the config or in the project.
- **TLS lint** against the [TLSRef Configurator](https://configurator.tlsref.org/) intermediate or modern
  profile (guideline 6.0): weak protocols, ciphers and DH parameters, HSTS, cipher order and session tickets.
- **Certificates** behind `crt`, `crt-list` and `ca-file`: hover with subject, SANs, issuer, expiry and whether
  the key matches, and diagnostics for expired or expiring certificates, mismatched keys and incomplete chains.
  Only files inside the project are read.
- **CertView**: with the [CertView X.509](https://plugins.jetbrains.com/plugin/30727-x-509-certificate-viewer)
  plugin installed, *Open in CertView* above every `crt` and `ca-file` opens the certificate in its viewer.
- **Quick fixes** (<kbd>Alt</kbd>+<kbd>Enter</kbd>) for TLS findings and for removed directives with a direct
  replacement: `option forceclose` becomes `option httpclose`, `redispatch` and `redisp` become `option redispatch`.
- **Completion** for directives and `option` variants, filtered by section.
- **Live templates** (the VS Code snippets): `global`, `defaults`, `frontend`, `frontend-ssl`, `backend`,
  `backend-ssl`, `listen`, `acl`, `use_backend`, `server`, `httpchk`. Type the name and press <kbd>Tab</kbd>.
- **Hover documentation** (<kbd>Ctrl</kbd>+<kbd>Q</kbd>) with signature, valid sections and the HAProxy version
  that introduced the directive.
- **Navigation** for backends, frontends, ACLs, servers and other named sections: go to definition, find usages and
  highlight usages.
- **Rename** (<kbd>Shift</kbd>+<kbd>F6</kbd>) updates the name and everything that refers to it, stick tables, `track`
  and sample fetches included, across the `*.cfg` files of a split config (`haproxy -f conf.d/`). It is refused when
  the new name is already taken or invalid, or when a reference could belong to two configs.
- **Reformat Code** (<kbd>Ctrl</kbd>+<kbd>Alt</kbd>+<kbd>L</kbd>) with the language server's formatter: one
  indent level (from the IDE's indent setting) inside sections, at most one blank line in a row.
  HAProxy does not continue a line after a trailing `\`, so a directive split that way is an error.
  A backslash protects a trailing space or tab. In `log-format foo\#bar` the hash is part of the value.
  Adjacent fragments such as `"one "'two'` form one argument, as in the
  [HAProxy quoting examples](https://docs.haproxy.org/3.5/configuration.html#2.2).
- **Structure view, breadcrumbs and folding** by section.
- **HAProxy Enterprise** `dynamic-update` sections and their `update` directive.
- **Syntax highlighting** for sections, directives, ACLs, addresses, ports and timeouts.
- **HAProxy Kubernetes Ingress Controller** intelligence in scoped YAML/Helm manifests: completion and hover
  for `haproxy.org/*` annotations and controller ConfigMap keys, value diagnostics, and HAProxy parser
  validation inside backend/frontend configuration snippets. Unrelated YAML is left to the IDE.

![Routing lint](screenshots/05-routing-lint.png)

![Validation](screenshots/01-validation.png)

![Hover documentation](screenshots/02-hover.png)

![Completion](screenshots/03-completion.png)

`demo/routing/haproxy.cfg` reproduces the routing lint screenshot in `./gradlew runIde`.

## Try each feature

The commented files in [`examples/`](examples/) are opened and asserted by CI through the bundled language server.

| Feature | Example |
|---|---|
| Validation, completion, hover, navigation and formatting | [`production-ready.cfg`](examples/production-ready.cfg) |
| Native ACME and other HAProxy 3.2 keywords | [`acme-haproxy-3.2.cfg`](examples/acme-haproxy-3.2.cfg) |
| Removed directives, undefined backends and timeout units | [`diagnostics.cfg`](examples/diagnostics.cfg) |
| TLS profile lint and quick fixes | [`tls-security.cfg`](examples/tls-security.cfg) |
| Certificate parsing and expiry checks | [`certificate-checks.cfg`](examples/certificate-checks.cfg) |
| Kubernetes Ingress annotations | [`kubernetes-ingress.yaml`](examples/kubernetes-ingress.yaml) |

## How it compares

There are other HAProxy plugins on JetBrains Marketplace, and two of them are full language plugins. This table
summarizes what each Marketplace listing says, as of December 2026. Pick the one that fits how you work.

| Plugin | What it covers | Needs | License | Latest release |
|---|---|---|---|---|
| **HAProxy Language Support** (this plugin) | Validation against HAProxy 2.4–3.5, routing lint, Mozilla TLS profile lint, certificate hover and expiry checks for `crt`/`ca-file`, HAProxy Kubernetes Ingress annotations, completion, hover, navigation, formatting. Same language server and rules as the VS Code extension. | Node.js (LTS) | MIT, open source | 0.10.7, 2026-12-20 |
| [HAProxy Config](https://plugins.jetbrains.com/plugin/34975-haproxy-config) (klardaten) | Native language support built from the HAProxy 2.6–3.5 manuals: highlighting, context-aware completion of actions, fetches and converters, navigation and rename for backends, ACLs, servers and more, inspections, target version check, quick documentation, formatting. Actively maintained. | No extra runtime listed | Proprietary EULA, free | 1.0.4, 2026-12-07 |
| [HAProxy Toolkit](https://plugins.jetbrains.com/plugin/35928-haproxy-toolkit) | Native language support: rule order, unitless and missing timeouts, undefined or unused ACLs and backends, removed directives with quick fixes, target version check (2.4–3.4), completion for 560 fetches and 170 converters, a gutter icon listing the rules that route to each backend, live templates. | Nothing besides the plugin | Proprietary, free | 1.1.0, 2026-11-09 |
| [HAProxy Config Security Linter](https://plugins.jetbrains.com/plugin/36133-haproxy-config-security-linter) | Eight offline security rules: backend certificate verification off, TLS below 1.2, weak ciphers, stats without auth, insecure fork/setuid, weak DH parameters, admin socket over TCP, cleartext passwords. | Nothing besides the plugin | Proprietary, free | 1.0.0, 2026-11-14 |
| [HAProxy Syntax Highlighting](https://plugins.jetbrains.com/plugin/32122-haproxy-syntax-highlighting) | Syntax highlighting with configurable colors for `.haproxy`, `haproxy.cfg` and `haproxy.conf`. | Nothing besides the plugin | MIT, [open source](https://github.com/Celtech/haproxy-jetbrains-syntax) | 1.1.0, 2026-06-11 |

Where this plugin is different: it shares one rule set with the VS Code and Open VSX extension, reads the
certificates your config references, and covers HAProxy Kubernetes Ingress manifests. The trade-off is that it
needs Node.js; the others run inside the IDE alone.

## Requirements

- A JetBrains IDE based on 2026.1.4 or later that includes the platform LSP support. JetBrains documents it
  for IntelliJ IDEA, WebStorm, PhpStorm, PyCharm, DataSpell, RubyMine, CLion, DataGrip, GoLand, Rider and
  RustRover. This release is verified on IntelliJ IDEA 2026.1.4 through 2026.3, the latest public preview,
  and PyCharm 2026.3.1.
- **Node.js** (current LTS) to run the language server. Everything except syntax highlighting comes from
  that server.

### Node.js

The plugin runs `node` from `PATH`, or the executable set in *Settings | Languages & Frameworks | HAProxy*.
Node.js is not bundled.

Without Node.js, HAProxy files still get syntax highlighting, but no validation, lint, completion, hover or
navigation. The first HAProxy file you open shows the warning *HAProxy language server unavailable* with a
*Configure Node.js…* link to the settings page. The same warning appears when the configured path does not
exist or is not executable.

To install it:

- **Windows / macOS**: the LTS installer from [nodejs.org](https://nodejs.org/), or
  `winget install OpenJS.NodeJS.LTS` / `brew install node`.
- **Linux**: your distribution's `nodejs` package, or a version manager such as
  [nvm](https://github.com/nvm-sh/nvm) (`nvm install --lts`).

Check it with `node --version`. If the IDE was started before Node.js was installed, or Node.js is only on
the `PATH` of your shell (common with nvm, or when the IDE is launched from the dock), set the full path in the
settings instead, for example `/home/me/.nvm/versions/node/v24.12.0/bin/node` or
`C:\Program Files\nodejs\node.exe`. Saving the settings restarts the language server.

## Settings

*Settings | Languages & Frameworks | HAProxy*

<!-- settings:start -->
| Setting | Default | Description |
|---|---|---|
| This project: HAProxy version | same as all projects | Overrides the version for the current project. Stored in `.idea/haproxy.xml`. |
| HAProxy version | 3.2 | Version used to decide which directives exist or are deprecated. |
| Node.js executable | empty | Path to `node`. Empty means `node` from `PATH`. |
| Validate HAProxy files | on | Errors, warnings and lint findings while editing. |
| Report missing acl -f and map files | on | Turn off when those files only exist on the load balancer. |
| Check TLS settings against the Mozilla profile | on, intermediate | TLS lint; `modern` allows only TLSv1.3. |
| Complete directives and options | on | Completion from the language server (live templates stay available). |
<!-- settings:end -->

This table is generated from the Kotlin settings model with `node scripts/generate-readme-settings.cjs`.

Changes restart the language server in every open project.

*Tools | HAProxy* has two actions, also in *Find Action*:

- **Select HAProxy Version…** sets the version for the current project and restarts the server.
- **Restart HAProxy Language Server**, for example after installing Node.js.

*Help | HAProxy Language Support: Star on GitHub / Report Issue* opens the repository, a new issue or Discussions.
After a couple of weeks of regular use, the plugin may ask once (twice at most) for a Marketplace rating or a
GitHub star; *Don't ask again* turns that off for good.

![Settings](screenshots/04-settings.png)

## Which files are HAProxy files

Matched by name, the same rules as the VS Code extension:

- `haproxy.cfg`, `haproxy.conf` and `haproxy*.cfg`
- any `.cfg` or `.conf` inside a directory named `haproxy`

Other `.cfg` and `.conf` files are checked for HAProxy section headers (`global`, `defaults`, `frontend`,
`backend`, `listen`, `userlist`, `peers`, `resolvers`, `mailers`, `ring`, `log-forward`, `program`,
`http-errors`, `cache`, `acme`) at the start of a line within the first 200 lines. A keyword followed by
`=` or `:` (for example `listen = 127.0.0.1:9000` in php-fpm) does not count. Detection only applies to
local files that the IDE treats as plain text, INI, Properties or TextMate, so files that another plugin
claims are left alone.

Every file recognized as HAProxy, by name or by its headers, gets the same syntax highlighting, validation,
completion, hover, navigation and formatting.

Kubernetes YAML is attached to the language server only when it contains a `haproxy.org/*` annotation, an
`Ingress` selecting `ingressClassName: haproxy`, or a named HAProxy controller ConfigMap. The plugin does not
replace YAML highlighting or formatting and ignores unrelated manifests.

## Install

| Channel | Install or learn more |
|---|---|
| JetBrains Marketplace | [Install HAProxy Language Support](https://plugins.jetbrains.com/plugin/35273-haproxy-language-support) from *Settings | Plugins | Marketplace*. |
| Early Access (`eap`) | In *Settings | Plugins*, open the gear menu, choose *Manage Plugin Repositories*, and add `https://plugins.jetbrains.com/plugins/eap/35273`. |
| GitHub release | [Download the signed ZIP](https://github.com/JuanTorchia/gmm-haproxy-jetbrains/releases) and choose *Install Plugin from Disk*. |
| GMM Hub | [Product page, setup guide and support](https://gmmhub.net/products/haproxy-jetbrains) |
| VS Code | [VS Code Marketplace](https://marketplace.visualstudio.com/items?itemName=gmm.gmm-haproxy-vscode) or [Open VSX](https://open-vsx.org/extension/gmm/gmm-haproxy-vscode) |

Early Access builds are opt-in candidates for improvements that benefit from testing before stable promotion. They
run the repository build, tests and Plugin Verifier matrix, but may contain unfinished changes. Remove the custom
repository to stop receiving future EAP updates. To return immediately to an older stable version, uninstall the EAP
build and reinstall the plugin from the normal Marketplace repository.

## FAQ and troubleshooting

**Why do I only get syntax highlighting?** The language server needs Node.js. Run `node --version`, then set the full executable path under *Settings | Languages & Frameworks | HAProxy* and restart the server from *Tools | HAProxy*.

**Why is a `.cfg` file not recognized?** Name it `haproxy.cfg`, use a `haproxy*.cfg` name, place it in a directory named `haproxy`, or include an HAProxy section header near the top. Files claimed by another language plugin are intentionally left alone.

**Why is `acl -f` or `map()` reported missing?** Referenced files are resolved inside the project. If they exist only on the load balancer, disable *Report missing acl -f and map files*.

**How do I report a false positive?** Open a [bug report](https://github.com/JuanTorchia/gmm-haproxy-jetbrains/issues/new/choose) with the smallest safe configuration and exact plugin, IDE, Node.js and HAProxy versions. Use [Discussions](https://github.com/JuanTorchia/gmm-haproxy-jetbrains/discussions) for setup questions.

**Which IDEs are compatible?** Any JetBrains IDE built on platform 2026.1.4 or later with LSP support. The release is continuously verified against the exact builds listed in [Requirements](#requirements).

## Development

Requirements: JDK 21 (Gradle toolchains can provision it).

```bash
./gradlew test          # unit and platform tests
./gradlew buildPlugin   # build/distributions/gmm-haproxy-jetbrains-<version>.zip
./gradlew runIde        # IntelliJ IDEA sandbox that opens demo/
./gradlew runPyCharm    # PyCharm sandbox that opens demo/
./gradlew corpusTest    # 126 pinned public configs/manifests through the bundled LSP
./gradlew verifyPlugin  # Plugin Verifier: IDEA 2026.1.4 through 2026.3 + latest preview, PyCharm 2026.3.1
```

Each IDE the verifier downloads takes about 3-4 GB once extracted. To reuse IDEs that are already on disk:

```bash
./gradlew verifyPlugin -PverifierLocalIdes=/path/to/idea-2026.1,/path/to/pycharm-2026.1
```

### Bundled language server

`server.js`, the TextMate grammar and the language configuration come from a released
`gmm-haproxy-vscode` VSIX on Open VSX. The version and the SHA-256 of the VSIX are pinned in
`gradle.properties`:

```properties
haproxyServerVersion=0.16.0
haproxyServerSha256=7ab0aabe3c00dc1abc838683031d093df72d6be975c78ee3c934c84945826b79
```

The build downloads the VSIX once into `build/haproxy-server/`, fails if the checksum differs, and copies the
three files into the plugin. To move to a new release:

1. Publish the VS Code extension release to Open VSX.
2. Compute the checksum:
   ```bash
   curl -sL https://open-vsx.org/api/gmm/gmm-haproxy-vscode/<version>/file/gmm.gmm-haproxy-vscode-<version>.vsix | sha256sum
   ```
3. Update `haproxyServerVersion` and `haproxyServerSha256`, run `./gradlew clean test buildPlugin`, check the
   demo in `./gradlew runIde`, and mention the server version in the change notes in `plugin.xml`.

### Release

Follow [the release policy](docs/RELEASE_POLICY.md) before creating any tag or publishing either channel.

1. Update `<change-notes>` in `src/main/resources/META-INF/plugin.xml`.
2. Create a GitHub release with a `vX.Y.Z` tag. The `JetBrains Marketplace Release` workflow builds, verifies and
   publishes that version, then attaches the ZIP to the release. It runs in the `jetbrains-marketplace` environment.

Stable releases remain on the Monday cadence and accept only `vX.Y.Z` tags. For an improvement already merged to
`main`, test the next EAP version without publishing or loading Marketplace secrets:

```bash
git fetch origin main --tags
commit_sha="$(git rev-parse origin/main)"
gh workflow run jetbrains-marketplace-eap.yml --ref main \
  -f version=0.10.8-eap.1 \
  -f commit_sha="$commit_sha"
```

Review the completed run and retained ZIP. To publish that exact source to JetBrains Marketplace's official `eap`
channel, create and push an annotated tag; the tag-triggered run repeats validation before requesting approval from
the protected `jetbrains-marketplace` environment:

```bash
git tag -a v0.10.8-eap.1 "$commit_sha" -m "HAProxy Language Support 0.10.8 EAP 1"
git push origin v0.10.8-eap.1
```

Do not create a GitHub Release for an EAP tag. The EAP base (`0.10.8` above) must be newer than the latest stable
tag, and only the `.N` counter is incremented for another candidate for the same intended stable release.

## License

[MIT](LICENSE)
