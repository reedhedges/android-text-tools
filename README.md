# android-text-tools

Android utilities for working with shared text.

- **[Calendar_Event_From_Text.md](Calendar_Event_From_Text.md)** — calendar event parser (in progress).
- **[Multi_Search.md](Multi_Search.md)** — planned separately.

## Project

Kotlin, Jetpack Compose (Material 3), Gradle Kotlin DSL, AGP 8.x, `minSdk` 26.

Dependencies wired for the calendar tool (not all used yet): `core-ktx` (HtmlCompat), `kotlinx-datetime`, `kotlinx-coroutines-android`, `kwhen`, DataStore.

Open the repo root in Android Studio and sync Gradle, or:

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

### Parser spec demo

`EventTextParser` and `CalendarEventIntentMapper` live under `app/src/main/java/.../parser/`. To print how each example in [Calendar_Event_From_Text.md](Calendar_Event_From_Text.md) maps to `Intent.ACTION_INSERT` extras (fixed reference clock `2026-11-22T15:00:00Z`, `America/New_York`):

```bash
./gradlew :app:printSpecExamples
```

That task runs the demo test and prints the full report to the terminal. It also writes `app/build/reports/spec-examples.txt`.

Alternate (JUnit only; stdout needs `showStandardStreams`, enabled in `app/build.gradle.kts`):

```bash
./gradlew :app:specExamplesTest
```
