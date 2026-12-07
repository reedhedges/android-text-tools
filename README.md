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
