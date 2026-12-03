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

## Documentation

[API specifications and coding conventions](docs/README.md)

## License

This project is distributed under the [MIT License](LICENSE).
