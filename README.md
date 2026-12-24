<p align="center">
  <img src="shared/brand/icon.svg" width="112" alt="">
</p>

<h1 align="center">Equilibrium</h1>

<p align="center">
  Your Fitbit shows numbers. Equilibrium tells you what they mean for today.<br>
  Free, open source, no account. For iPhone and Android.
</p>

<p align="center">
  <a href="https://hussainn7.github.io/Equilibrium/">Website</a> ·
  <a href="https://github.com/hussainn7/Equilibrium/releases/latest">Download</a> ·
  <a href="docs/FITBIT.md">Connect your Fitbit</a> ·
  <a href="docs/SCORES.md">How the scores work</a>
</p>

<p align="center">
  <img src="docs/images/today.png" width="24%" alt="Today: Room to push, with the vial, recovery, sleep and load">
  <img src="docs/images/sleep.png" width="24%" alt="Sleep: the night drawn as a ruler">
  <img src="docs/images/trends.png" width="24%" alt="Trends: load against each day's range">
  <img src="docs/images/widgets.png" width="24%" alt="Widgets on the home screen">
</p>

## The idea

A spirit level for your day. Last night sets a range: how much your body can take today. The bubble is how much you have asked of it so far. Inside the marks, you are in balance.

Everything else explains that one picture.

- **Recovery**: how last night compares with your usual, from heart rate variability, resting heart rate, sleep and breathing.
- **Load**: how hard your heart has worked today, minute by minute.
- **Sleep**: what you got against what you needed.
- **Vitals**: five overnight values, each against your own usual range.
- **Trends and notes**: what late meals, alcohol or stress do to your recovery, counted and not guessed.
- **Widgets**: all of it on your home screen and lock screen.

## Free, including the AI

There is nothing to subscribe to. The scores are plain formulas that run on your phone, and every explanation works without any AI.

If you want to ask your own questions, pick who answers:

| | Cost | Where your numbers go |
| --- | --- | --- |
| The model on your phone | free | they stay on your phone |
| Your ChatGPT plan (preview) | what you already pay | OpenAI |
| OpenRouter, Claude, OpenAI or Gemini key | a fraction of a cent per question | the company you choose |
| A model on your own computer | free | your home network |

The app works out every number itself. A model only puts it into words, and an answer with a number that isn't yours is never shown. [More about the AI options](docs/AI.md)

## Private

There is no server, no account and no tracking. Your health data stays on your phone, except what you choose to send to an AI company, and the app shows you that text first. [Privacy](PRIVACY.md)

## Install

**Android 9 or later:** download [`Equilibrium.apk`](https://github.com/hussainn7/Equilibrium/releases/latest/download/Equilibrium.apk) and open it. Your phone asks once whether your browser may install apps.

**iPhone with iOS 17 or later:** the app isn't in the App Store yet. [Install it with Xcode](docs/BUILD.md) and a free Apple ID, or sign the [`.ipa`](https://github.com/hussainn7/Equilibrium/releases/latest) with AltStore, which leaves out Apple Health.

No Fitbit at hand? Both apps have built-in demo data.

## What is in here

```
ios/       SwiftUI app, widgets and core (Swift)
android/   Compose app, widgets and core (Kotlin)
shared/    test data both platforms must agree on, and the icon
tools/     local stand-ins for Google Health and the AI companies
site/      the website
docs/      how it works
```

Start with [Architecture](docs/ARCHITECTURE.md) and [Build it yourself](docs/BUILD.md). Ideas, bug reports and pull requests are welcome: [Contributing](CONTRIBUTING.md).

---

Equilibrium is not a medical device and gives no medical advice. It is not affiliated with Google, Fitbit or Apple. Set in [National Park](https://github.com/benhoepner/National-Park), SIL Open Font License.
