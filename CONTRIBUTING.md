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

Before submitting a pull request, run `./gradlew build buildPlugin`. The CI workflow also runs Plugin Verifier against the supported IDE range.
