# Build it yourself

## iPhone

You need a Mac with Xcode 26 and [XcodeGen](https://github.com/yonaskolb/XcodeGen) (`brew install xcodegen`).

```sh
cd ios
xcodegen generate
open Equilibrium.xcodeproj
```

Pick a simulator and run. The demo works without any account.

To run it on your own iPhone, sign it with your own identity:

```sh
cp Local.xcconfig.example Local.xcconfig   # then set your app ID and team
xcodegen generate
```

Widgets, app group and background refresh all follow from that one app ID. Local.xcconfig is ignored by git.

A free Apple ID is enough. The app then runs for 7 days before Xcode has to install it again; with a paid developer account it runs for a year.

### Sign in with Google

With a client ID in the build, the app offers a plain Google sign-in from the start. Make one as described in [Your own client ID](FITBIT.md#your-own-client-id), for the app ID you build with, and add it to `Local.xcconfig`:

```
GOOGLE_CLIENT_ID = 123-abc.apps.googleusercontent.com
```

Google shows a warning and allows 100 people in total until it has verified the app. For health data, verification includes a yearly security assessment that costs money.

`tools/release/ipa.sh` leaves this ID out, unless you pass `GOOGLE_CLIENT_ID` to it.

### The Apple Health icon

Apple doesn't allow its icon in a public repository, so a plain build shows a drawn heart. Members of the Apple Developer Program can download it from [Apple Design Resources](https://developer.apple.com/design/resources/#technologies), accept its license, and add it to `ios/App/Assets.xcassets` as an image set called `AppleHealth`. Git ignores it.

### Installing the .ipa instead

Every [release](https://github.com/hussainn7/Equilibrium/releases) has an unsigned `Equilibrium.ipa` for tools that sign apps with your own Apple ID, such as [AltStore](https://altstore.io) or [SideStore](https://sidestore.io).

One limit matters: these tools leave out the permission for Apple Health when they sign an app ([AltStore #1762](https://github.com/altstoreio/AltStore/pull/1762)). In a copy installed this way, the demo, the widgets and the [direct Google connection](FITBIT.md#iphone-add-hrv-and-skin-temperature) are the way to go. For Apple Health, install with Xcode.

### Tests

```sh
cd ios
swift test
```

This covers scoring, parsing and sync in a few seconds, without a simulator.

## Android

You need JDK 21 and the Android SDK. Android Studio brings both.

```sh
cd android
./gradlew :app:installDebug
./gradlew :core:test
```

## Test without a Fitbit

**Demo data** is built into both apps.

**Apple Health in the simulator:** run a debug build with the launch argument `-seedHealth YES`. It fills the Health app with a made-up month, and `-seedHealth NO` takes it out again.

**Google Health:** `tools/mock-google-health` is a local server that answers like Google and refuses anything the real API would refuse.

```sh
node tools/mock-google-health/server.mjs --flaky
```

Then run a debug build with `-mockGoogle http://127.0.0.1:8787`, or test the sync code against it:

```sh
cd ios
MOCK_GOOGLE_HEALTH=http://127.0.0.1:8787 swift test
```

**AI providers:** `tools/mock-ai` plays OpenRouter, OpenAI, the ChatGPT sign-in, Claude and Gemini. It also invents numbers on request, to test that the app catches them.

```sh
node tools/mock-ai/server.mjs
```

On iPhone, run a debug build with `-mockAI http://127.0.0.1:8788`. For Android, build the address in; an emulator reaches your computer at `10.0.2.2`:

```sh
cd android
./gradlew :app:installDebug -PmockAI=http://10.0.2.2:8788
```

The tests use it when `MOCK_AI` is set, and skip what needs it otherwise:

```sh
cd ios && MOCK_AI=http://127.0.0.1:8788 swift test
cd ../android && MOCK_AI=http://127.0.0.1:8788 ./gradlew :app:testDebugUnitTest
```

Apple's on-device model runs in the simulator only on a Mac with macOS 26 and Apple Intelligence.

## Changing a formula

Both platforms must agree. Change Swift and Kotlin together, then rewrite the shared expectations and run both test suites:

```sh
cd ios && UPDATE_FIXTURES=1 swift test
cd ../android && ./gradlew :core:test
```

## Making a release

Raise the version in `ios/project.yml` and `android/app/build.gradle.kts`, and describe it in `CHANGELOG.md`.

```sh
tools/release/ipa.sh   # build/Equilibrium.ipa, without a signature
tools/release/apk.sh   # build/Equilibrium.apk, signed
```

The APK needs a key, described in `android/keystore.properties` (never committed):

```
storeFile=/path/to/release.jks
storePassword=…
keyAlias=…
keyPassword=…
```

Keep that key. Android only installs an update that is signed with the same one.

Attach both files to a GitHub release under these exact names, because the website links to the latest ones.
