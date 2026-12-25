# Contributing to OpenStore

- Report bugs and request features through the [issue tracker](https://github.com/PicciHud/openstore/issues) of this repository.
- Read [AGENTS.md](AGENTS.md) first: it holds the project rules, the code map, the build and test commands, the branch and commit conventions, and the list of files that must be verified before and after a change.
- Work on a dedicated `feature/` branch created from `custom` (the default and only permanent branch), and open a pull request against `custom` with a clear description of what changed.
- Use one focused Conventional Commit per step (e.g. `feat: ...`, `fix: ...`), and update the affected documentation (`README.md`, `CHANGELOG.md`, `docs/CHANGES.md`, `AGENTS.md`) in the same branch.
- Before submitting a code change, run from the project root:

  ```sh
  ./gradlew testDebugUnitTest lintDebug assembleDebug
  ```

- OpenStore is free software under GPL-3.0-or-later. Only add free/open-source dependencies with a compatible license, state the license in the pull request, and update `app/src/main/res/raw/third_party_notices.txt` when a bundled library is added, removed or changes license.
- Keep personal data out of tracked files: no names, e-mail addresses, home paths, device models or host names in docs, tests, fixtures or logs.
- By participating, you agree to abide by the [Code of Conduct](CODE_OF_CONDUCT.md).
