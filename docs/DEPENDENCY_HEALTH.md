# Dependency health

This project tracks Gradle, GitHub Actions and the bundled HAProxy language server separately because each has a
different source of evidence.

## Current checks

- [Dependabot](../.github/dependabot.yml) checks Gradle and GitHub Actions dependencies weekly.
- The [Build workflow](../.github/workflows/build.yml) resolves exact Maven coordinates, packages an inventory of
  the plugin ZIP, tests the scanner contract, queries OSV, and retains the JSON evidence and ZIP for 30 days.
- [CodeQL](../.github/workflows/codeql.yml) analyzes Java and Kotlin pull requests, `main`, and a weekly schedule.
- [Bundled server drift](../.github/workflows/server-pin-check.yml) compares `haproxyServerVersion` with the latest
  `gmm-haproxy-vscode` release on Open VSX. The VSIX version and SHA-256 remain pinned in
  [`gradle.properties`](../gradle.properties).

The resolved-dependency scan and its coverage limits are documented in
[Resolved dependency advisory coverage](security/resolved-dependencies.md). A clean result means the recorded
coordinates had no unclassified match in the queried OSV data. It does not cover every IDE or JBR component,
Gradle itself, native code, shaded code without metadata, or the npm dependencies inside the bundled server.

## Supported commands

Run from the repository root with JDK 21, Node.js 24, Python 3, and network access:

```bash
./gradlew build buildPlugin verifyPlugin --no-daemon
./gradlew --init-script scripts/security/inventory.init.gradle securityInventory --no-daemon
python3 scripts/security/inventory_package.py
python3 -m unittest discover -s scripts/security -p 'test_*.py'
python3 scripts/security/scan_osv.py
```

The first command includes unit and platform tests, the pinned corpus, generated documentation checks, plugin
assembly, and Plugin Verifier. CI remains the evidence for the Windows and macOS smoke jobs and the exact candidate
commit. Report suspected vulnerabilities through the [private reporting path](../SECURITY.md).
