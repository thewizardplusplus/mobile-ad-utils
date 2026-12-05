# mobile-ad-utils

[![Linters](https://github.com/thewizardplusplus/mobile-ad-utils/actions/workflows/lint.yml/badge.svg?event=pull_request)](https://github.com/thewizardplusplus/mobile-ad-utils/actions/workflows/lint.yml)
[![Tests](https://github.com/thewizardplusplus/mobile-ad-utils/actions/workflows/tests.yml/badge.svg?event=pull_request)](https://github.com/thewizardplusplus/mobile-ad-utils/actions/workflows/tests.yml)

A Java plugin for integrating Yandex Mobile Ads into Android applications.

**Disclaimer:** This project is independent and is not affiliated with Yandex.

## Build

Use JDK 21 and install Android SDK Platform 36 and Build Tools 36.0.0.
Run `./gradlew :library:assembleDebug` to build
`library/build/outputs/aar/library-debug.aar`.

The library supports Android 8.0 (API 26) and newer. Both
`java.util.Optional` and `java.time.Instant` are available on these devices.

## Linters

From the repository root, run `./gradlew :library:lintAll --continue` to check
Android Lint, Checkstyle, and Java formatting. The flag lets the other checks
finish if one fails. Run `./gradlew :library:spotlessApply` to apply Java formatting.

## Tests

With the build prerequisites installed, run `./gradlew :library:testDebugUnitTest`
from the repository root to run the plain JVM and Robolectric tests locally.
Both suites run without an emulator.

To run instrumented tests locally, start a virtual device in Android Studio's
Device Manager and wait for it to boot. The CI emulator uses the Android 15
(API 35) Google APIs image. Once `adb devices` lists the emulator as `device`,
run `./gradlew :library:connectedDebugAndroidTest` from the repository root.
The first instrumented smoke test is planned in [step 3](TODO.md#3-initialize-the-real-sdk).

## Documentation

[API specifications and coding conventions](docs/README.md)

## License

This project is distributed under the [MIT License](LICENSE).
