# Release checklist

## Release build / packaging

- [x] Create an upload keystore and wire `signingConfigs` for the release build
  - Keystore: `~/.android-keys/calendareventfromtext-upload.p12` (alias `calendareventfromtext-upload`)
  - Credentials: `RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD` in `local.properties` (or the same names as environment variables)
  - Keep a backup of the `.p12` and passwords outside this repo
- [ ] Enroll in Play App Signing (upload key → Google holds the app signing key)
- [ ] Build a signed AAB: `./gradlew :app:bundleRelease`
- [ ] Smoke-test the release build (install via bundletool / internal testing); confirm R8/ProGuard does not break KWhen / kotlinx-datetime
- [ ] Choose final `applicationId` / package name (hard to change later)
- [ ] Set production `versionCode` / `versionName` (currently `1` / `0.1.0`)
- [ ] Prepare store graphics: high-res icon, feature graphic, phone (± tablet) screenshots
- [ ] Finalize public app name, short/full descriptions, category. Support email: dogsbody@fastmail.com

## Play Console / policy

- [ ] Create / use a Google Play developer account
- [ ] Create the app listing in Play Console
- [ ] Publish a privacy policy URL (clipboard + shared text handling)
- [ ] Complete the Data Safety form (no account / no cloud sync if that remains true)
- [ ] Complete the content rating questionnaire
- [ ] Confirm `targetSdk` meets current Play requirements (you are on 35)
- [ ] Confirm permission declarations (you have none today; keep it that way unless needed)
- [ ] Set countries, pricing, free vs paid
- [ ] Upload AAB to an internal test track and verify install/launch/share → calendar
- [ ] Promote through closed/open testing as desired, then production
