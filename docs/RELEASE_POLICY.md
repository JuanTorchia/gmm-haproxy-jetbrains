# Release policy

Merging to `main` does not publish a plugin update. Completed changes accumulate on `main` and remain under
[Unreleased](../CHANGELOG.md#unreleased) until a maintainer selects a candidate.

## Stable cadence and observation window

Stable releases are scheduled for Monday, with at most one stable release per week. Skipping a Monday does not add
another release slot later in the same week.

Before stable promotion, one exact commit already merged to `main` must meet all of these conditions:

- the candidate is available from JetBrains Marketplace's opt-in `eap` channel for at least 72 continuous hours;
- the functional code, dependencies, build configuration and packaging do not change during that period;
- the required Build and CodeQL checks for that commit are green;
- a bundled-server drift run for that commit is green; and
- no regression is known from automated checks, EAP feedback, or repository reports.

The 72-hour window starts at the later of EAP availability and completion of all candidate checks. Selecting a later
commit or changing code, dependencies, build configuration, or packaging requires a new EAP candidate and restarts
the window. Version and release-note metadata needed for the stable promotion do not restart it only when the
candidate commit and functional plugin content remain unchanged. The stable tag must point to the observed commit.

Only remediation for a disclosed CVE or a critical crash that prevents normal use may bypass the Monday or
one-release-per-week cadence or shorten the observation window. The release notes must identify the exception,
affected versions, elapsed observation time, and reviewed evidence. The build, test, Plugin Verifier, security and
drift gates still apply.

## Early Access (`eap`)

EAP is an opt-in channel for meaningful changes that benefit from use before stable promotion. It is not a publishing
target for every merge. An EAP version has the form `X.Y.Z-eap.N`, uses a base newer than the latest stable version,
and points to an exact commit already merged to `main`.

A manual workflow run is a dry-run. It validates the candidate and retains the ZIP without publishing or loading the
Marketplace publishing environment:

```bash
git fetch origin main --tags
commit_sha="$(git rev-parse origin/main)"
gh workflow run jetbrains-marketplace-eap.yml --ref main \
  -f version=0.10.8-eap.1 \
  -f commit_sha="$commit_sha"
```

After the dry-run succeeds and the protected environment approval is available, pushing an annotated EAP tag runs
the validation again and publishes only to `eap`:

```bash
git tag -a v0.10.8-eap.1 "$commit_sha" -m "HAProxy Language Support 0.10.8 EAP 1"
git push origin v0.10.8-eap.1
```

Do not create a GitHub Release for an EAP tag. Increment only the EAP counter for another candidate of the same
intended stable version.

Users opt in by opening **Settings | Plugins**, selecting the gear icon, choosing **Manage Plugin Repositories**, and
adding:

```text
https://plugins.jetbrains.com/plugins/eap/35273
```

Removing the custom repository stops future EAP updates. Removing an installed EAP build and reinstalling from the
normal Marketplace repository returns to the available stable version.

## Evidence required for promotion

The stable release record must include:

1. The candidate commit SHA, EAP version, EAP tag, and the UTC time it became available.
2. Links to successful [Build](../.github/workflows/build.yml) and
   [CodeQL](../.github/workflows/codeql.yml) runs for the candidate commit.
3. A successful [bundled-server drift](../.github/workflows/server-pin-check.yml) run for the candidate commit.
4. The end of the 72-hour window and confirmation that the observed candidate is the stable tag target.
5. The regression review result, with links to reports when any were investigated.
6. For an emergency, the disclosed CVE or critical-crash report and the reason the normal timing cannot complete.

User-visible and release-process changes remain in the [changelog](../CHANGELOG.md#unreleased). Promoted versions
are recorded in [GitHub Releases](https://github.com/JuanTorchia/gmm-haproxy-jetbrains/releases). Contributor checks
are in [CONTRIBUTING](../CONTRIBUTING.md), dependency evidence and limits are in
[Dependency health](DEPENDENCY_HEALTH.md), and suspected vulnerabilities use the
[private reporting path](../SECURITY.md).

## What the workflows check

| Workflow | Candidate evidence | Publishing behavior |
| --- | --- | --- |
| [Build](../.github/workflows/build.yml) | Release-channel guard tests; Gradle build, tests, corpus, docs check, plugin assembly and Plugin Verifier on Linux; resolved Maven inventory and OSV scan; Windows and macOS smoke builds. | Never publishes. |
| [CodeQL](../.github/workflows/codeql.yml) | Java and Kotlin analysis after compilation. | Never publishes. |
| [Bundled server drift](../.github/workflows/server-pin-check.yml) | Manual or scheduled comparison of the pinned server version with the latest Open VSX release. | Never publishes. |
| [JetBrains Marketplace EAP](../.github/workflows/jetbrains-marketplace-eap.yml) | Manual dry-run of an exact `main` commit or repeated validation for an EAP tag. | Only an EAP tag can publish, and only to `eap`. |
| [JetBrains Marketplace Release](../.github/workflows/jetbrains-marketplace-release.yml) | Rebuild and Plugin Verifier for a stable `vX.Y.Z` tag. | Publishes a stable candidate only after explicit release intent. |

These checks are evidence about the selected candidate. They are not a guarantee of correctness, compatibility,
security, coverage, or reproducibility.

## Supported validation commands

Run from the repository root with JDK 21 and Node.js 24:

```bash
bash scripts/release/test-validate-channel-version.sh
./gradlew marketplaceLinksCheck --no-daemon
node --test scripts/fetch-haproxy-corpus.test.cjs
./gradlew build buildPlugin verifyPlugin --no-daemon
./gradlew --init-script scripts/security/inventory.init.gradle securityInventory --no-daemon
python3 scripts/security/inventory_package.py
python3 -m unittest discover -s scripts/security -p 'test_*.py'
python3 scripts/security/scan_osv.py
```

The Gradle build includes unit and platform tests, the pinned real-world corpus, generated documentation checks, and
decoded UTM validation on the final Marketplace `plugin.xml`. The same link gate runs before `publishPlugin`.
Plugin Verifier downloads several IDE builds and needs substantial disk space. The security inventory and OSV query
need network access. CI provides the cross-platform jobs and links each result to the exact commit.

## Stable release

After the evidence is complete, update the release notes without changing the observed functional content and create
a GitHub Release with a `vX.Y.Z` tag pointing to the candidate commit. The stable release workflow accepts only that
version form and re-runs the Gradle build and Plugin Verifier before publishing.

If validation fails or a regression appears, do not promote. Fix it on `main`, select a new EAP candidate, and restart
the observation window.
