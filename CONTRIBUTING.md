# Contributing

GesundMe is a single-module Android weight tracker. Keep changes focused, and keep storage, tests, and docs aligned with the current code.

Setup, Gradle tasks, and package rules are in [`docs/development/setup-and-workflow.md`](docs/development/setup-and-workflow.md).

## Changes

- Prefer a small, reviewable change over a mixed refactor.
- Add or update tests when behaviour changes.
- Update docs when a contract or architecture decision changes, including Room schema, canonical units, time-range rules, reminder scheduling, or backup policy.
- Keep weight in kilograms, height in centimetres, and timestamps in Unix epoch milliseconds. Do not change those canonical units without a migration and compatibility analysis.
- Do not use destructive Room migrations or `fallbackToDestructiveMigration`. Export the new schema and add an explicit migration plus a preservation test.

## Local checks before a pull request

Unix:

```bash
./gradlew ktlintCheck testDebugUnitTest lintDebug assembleDebug assembleRelease
```

Windows PowerShell:

```powershell
.\gradlew.bat ktlintCheck testDebugUnitTest lintDebug assembleDebug assembleRelease
```

## Do not commit

- `local.properties` or SDK paths
- keystores, signing files, or passwords
- generated `build/` output or local IDE state

## License

License not yet specified. Owner decision required.
