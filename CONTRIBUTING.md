# Contributing

Thanks for helping improve HAProxy Language Support.

## Before opening an issue

- Search existing [issues](https://github.com/JuanTorchia/gmm-haproxy-jetbrains/issues) and [discussions](https://github.com/JuanTorchia/gmm-haproxy-jetbrains/discussions).
- Use Discussions for configuration questions and troubleshooting help.
- For a bug, include the plugin version, IDE and build number, operating system, Node.js version, selected HAProxy version and the smallest configuration that reproduces it.
- Report security vulnerabilities privately as described in [SECURITY.md](SECURITY.md).

## Development

Requirements: JDK 21 and Node.js 24.

```bash
./gradlew test corpusTest
./gradlew buildPlugin
```

Use `./gradlew runIde` to open the demo project in a sandbox IDE. Add tests for behavioral changes, keep public documentation in English and use imperative Conventional Commit messages such as `docs: clarify Node.js setup`.

Before submitting a pull request, run `./gradlew build buildPlugin`. For plugin metadata, IntelliJ extension or
compatibility changes, also run `./gradlew verifyPlugin`. The [Build workflow](.github/workflows/build.yml) runs the
full Plugin Verifier matrix and resolved-dependency security gate. See the [release policy](docs/RELEASE_POLICY.md)
for the checks maintainers record before promotion; merging a contribution does not publish it.
