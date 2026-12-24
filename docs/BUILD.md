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

**Apple Health in the simulator:** run a debug build with the launch argument `-seedHealth YES`. It fills the Health app with a made-up month.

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

Run a debug build with `-mockAI http://127.0.0.1:8788`, or set `MOCK_AI` for `swift test`.

Apple's on-device model runs in the simulator only on a Mac with macOS 26 and Apple Intelligence.

## Changing a formula

Both platforms must agree. Change Swift and Kotlin together, then rewrite the shared expectations and run both test suites:

```sh
cd ios && UPDATE_FIXTURES=1 swift test
cd ../android && ./gradlew :core:test
```
