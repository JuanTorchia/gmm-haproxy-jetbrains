# Marketplace UTM link audit — 2027-01-02

This note records the read-only investigation behind the Marketplace UTM validation gate. No tracked link was opened
in a browser and no client-side analytics ran.

## Public evidence before the change

At 2027-01-02 06:15 UTC, the public [JetBrains plugin API](https://plugins.jetbrains.com/api/plugins/35273) returned
these decoded links from the current HAProxy Language Support description:

- `https://gmmhub.net/haproxy-config-check?utm_source=jetbrains-marketplace&utm_medium=listing&utm_campaign=listing-links-202611&utm_content=haproxy-jetbrains-guide`
- `https://gmmhub.net/work-with-gmm?utm_source=jetbrains-marketplace&utm_medium=listing&utm_campaign=listing-links-202611&utm_content=haproxy-jetbrains-work`

Their decoded parameters were identical except for the destination-specific `utm_content` value:

| Parameter | Guide | Work |
| --- | --- | --- |
| `utm_source` | `jetbrains-marketplace` | `jetbrains-marketplace` |
| `utm_medium` | `listing` | `listing` |
| `utm_campaign` | `listing-links-202611` | `listing-links-202611` |
| `utm_content` | `haproxy-jetbrains-guide` | `haproxy-jetbrains-work` |

`HEAD` requests with redirect following, a dedicated audit user agent and no referrer returned HTTP 200 directly for
both URLs: zero redirects and the same final URL in each case. This verifies the destinations without executing the
GMM Hub analytics client.

The official [stable updates API](https://plugins.jetbrains.com/api/plugins/35273/updates?size=20) identified update
1239761 as 0.10.7, and the [EAP updates API](https://plugins.jetbrains.com/api/plugins/35273/updates?channel=eap&size=20)
identified update 1244349 as 0.10.9-eap.3. The signed Marketplace ZIPs contained the same healthy links in their
packaged `META-INF/plugin.xml` files. Their downloaded archive SHA-256 values were:

- 0.10.7: `989ff339eb1f2b49c675cc78461b9043aedd8f60f3df263c8cdcc4e6adc503d0`
- 0.10.9-eap.3: `93c1cbb142c9f4b40a2af591579bac89ceffe730a5151d9e5da35c7c0bb680e9`

The repository source has used these healthy values since commit `929d9dc1`, which introduced the tracked links.
Repository history, current local/remote branches and open PRs contained no grave accent or `%60` in a UTM value.
PR 70 changes the backend live template and release notes only; its Marketplace description inherits the same healthy
links and does not reintroduce the reported character.

Release coordination remains unchanged: item 582's stable release candidate for 2027-01-04 stays frozen, item 588's
post-release marketing-link work is not modified, and PR 70 continues to wait until after that stable release. This
dedicated branch is based on the frozen candidate's `main` commit but is not merged into it.

## Finding

Atalaya item 656 reported eight guide visits and eleven work visits in the 2026-12-03–2026-12-30 aggregate window,
all filtered by a trailing grave accent in `utm_content`. The private verification used aggregate Umami filters, not
individual visits, and cannot prove that JetBrains emitted those requests. That character is not present in the current
JetBrains API, the stable or EAP published artifacts, repository history, or pending PRs. The observation is therefore
historical malformed traffic, not a current Marketplace/source defect. Atalaya's normal Umami reader does not rewrite
UTM values; it trims returned metric labels only. No Atalaya or GMM Hub change was made as part of this repository fix.

## Preventive control

The Gradle `check` gate now tests and runs `marketplaceLinksCheck` against the final `plugin.xml` produced by
`patchPluginXml`. It decodes XML entities and URL query values, then rejects either a literal grave accent or a `%60`
sequence in any `utm_*` value. `publishPlugin` also depends on this same gate. Ordinary links without UTM parameters
and healthy UTM links remain valid.

Because the public listing and persistent source were already correct, the change does not alter either tracked URL,
campaign attribution, release metadata, tags, publishing workflows or the frozen 2027-01-04 stable candidate. The
effective Marketplace date for the new preventive gate remains indeterminate until a future approved release; this
branch is not a release request.
