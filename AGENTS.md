# Project specification

Start with the [documentation index](docs/README.md) to find the API specification for the feature you are working on. Use the shared API contract alongside the relevant format and event specifications. Follow the [Java coding conventions](docs/coding_conventions.md) for public APIs and internal implementation.

## Development plan

Consult the [development plan](TODO.md) before implementing a planned step. Update the relevant step in the same pull request as the implementation. Mark it complete once its verification criteria pass. For partial progress, record what is done and what still needs implementation or verification.

## Running linters

Before completing each task, run `./gradlew :library:lintAll --continue` to check Android Lint, the bundled Google Checks profile for Checkstyle, and Java formatting. The flag lets independent checks finish even if one fails. Fix all warnings and errors, then rerun the checks until they pass. To apply google-java-format with Spotless, run `./gradlew :library:spotlessApply` separately.

## Running tests

Before completing each task, run `./gradlew :library:testDebugUnitTest` locally to check for regressions with the JVM and Robolectric tests. Investigate any failures, fix their causes, and rerun the suite until all tests pass.
