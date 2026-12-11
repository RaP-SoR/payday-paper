# Contributing to Payday Paper

Thanks for your interest. Payday Paper is intentionally small and stable; large feature roadmaps are out of scope unless discussed first in an issue.

## License

By contributing, you agree that your contributions are licensed under the [Apache License 2.0](LICENSE), the same as the project.

## Before you start

1. Open an [issue](https://github.com/RaP-SoR/payday-paper/issues) for bugs or feature ideas (see templates).
2. For **features**, describe the use case and why it fits a minimal playtime + Vault payout plugin. We may decline scope that duplicates AFK suites, complex economies, or multi-storage backends.
3. For **bugs**, include Paper version (e.g. 26.2), plugin JAR name (e.g. `payday-0.1.0-SNAPSHOT-paper-26.2.jar`), steps to reproduce, and relevant log lines.

## Pull requests

- Target the **`master`** branch (or **`dev`** if the maintainers ask you to base on it).
- Keep changes focused; match existing style (Java, English logs, player text in `messages/en.yml` / `de.yml`).
- Do not commit secrets or server-specific configs.
- Update `README.md` if behavior, commands, or config keys change.

## Build

```bash
./gradlew shadowJar
```

Requires Java 25. Output JAR name includes the Paper api line (`paper-26.2`, etc.) — see `paperApiLine` in `build.gradle.kts`.

## Releases

Maintainers cut releases from tagged versions. Download the JAR that matches your **Paper line** on [GitHub Releases](https://github.com/RaP-SoR/payday-paper/releases).

## Attribution

Do not publish a fork or derivative build as the official Payday Paper project. Say clearly that it is modified and point to this repository.