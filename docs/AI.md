# AI, for free or with what you already have

The app works fully without AI. Every score, every comparison and the four standard questions ("Why is my recovery what it is?") are answered by plain code.

A model can add two things: better wording on Today, and answers to your own questions.

| Option | Cost | Your numbers go to |
| --- | --- | --- |
| **On this phone** (default) | free | nobody, see the note on Android below |
| **ChatGPT plan** (preview) | included in the plan you have | OpenAI |
| **OpenRouter** | your credit, often cents per month | OpenRouter and the model you pick, zero-retention hosts only |
| **Claude, OpenAI or Gemini key** | your account | that company |
| **My computer** (Ollama, LM Studio) | free | your own computer |
| **Ask in ChatGPT or Claude** | any plan, also free ones | whoever you open it in |

## On this phone

iPhone: Apple's built-in model. It needs iOS 26 and an iPhone with Apple Intelligence (15 Pro or newer).

Android: Gemini Nano, on recent flagships such as Pixel 9 and Galaxy S25. Your health data stays on the phone, but Google's library sends Google technical diagnostics.

## Can I use my subscription?

- **ChatGPT:** yes. OpenAI lets open-source apps use your plan after you sign in. It is a preview and may change.
- **Claude and Gemini:** no. Anthropic and Google don't allow their subscriptions in other apps. Use a key, or the "Ask in Claude" button, which opens the app you already have with your question filled in.

For Gemini, use a key from a project with billing. Google's terms say not to send personal data through the free tier.

## What a model gets to see

A few finished sentences and one short line for each of the last seven days, about 250 tokens. Never raw heart rate, never your name, never your location. **Settings › Who writes the words › Show what is sent** shows the exact text.

The app asks once per company before anything is sent.

## Why you can trust the numbers

Language models make things up, so this one isn't allowed near the maths:

1. The app computes every number. The model only gets finished statements.
2. Every answer is checked before you see it. If it contains a number that isn't in your data, or names an illness or medicine, it is sent back once and then thrown away.
3. The headline, today's range and the advice always come from the app itself.

One gap remains: the check can't tell when a correct number is attached to the wrong thing. Answers are made by AI, can be wrong, and are not medical advice.

Code for iPhone: [`ios/Core/AI`](../ios/Core/AI) and [`ios/App/AI`](../ios/App/AI)

Code for Android: [`core/ai`](../android/core/src/main/kotlin/com/hussainn7/equilibrium/core/ai) and [`app/…/ai`](../android/app/src/main/kotlin/com/hussainn7/equilibrium/ai)
