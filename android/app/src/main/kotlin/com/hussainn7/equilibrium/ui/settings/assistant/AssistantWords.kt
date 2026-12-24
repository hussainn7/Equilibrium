package com.hussainn7.equilibrium.ui.settings.assistant

import com.hussainn7.equilibrium.ai.AssistantState
import com.hussainn7.equilibrium.ai.ConnectFailure
import com.hussainn7.equilibrium.core.ai.AiChoice
import com.hussainn7.equilibrium.core.ai.AiModel
import com.hussainn7.equilibrium.core.ai.AiProblem
import com.hussainn7.equilibrium.core.ai.OnDeviceStatus
import com.hussainn7.equilibrium.core.ai.Provider
import java.net.URI

/** "Claude does the writing." */
val AiChoice.writer: String
    get() = when (this) {
        AiChoice.ON_DEVICE -> "This phone"
        AiChoice.CHATGPT -> "ChatGPT"
        AiChoice.LOCAL -> "Your computer"
        AiChoice.OFF -> "Simple rules"
        else -> label
    }

/** "Your computer is connected." */
val AiChoice.owned: String
    get() = when (this) {
        AiChoice.CHATGPT -> "Your ChatGPT plan"
        AiChoice.LOCAL -> "Your computer"
        else -> label
    }

/** The one company the numbers go to first. */
val AiChoice.firstCompany: String get() = if (this == AiChoice.OPENROUTER) "OpenRouter" else company

/** What choosing this means and what it costs. */
val AiChoice.pitch: String
    get() = when (this) {
        AiChoice.ON_DEVICE ->
            "Google’s own model, built into some newer phones. It costs nothing, needs no account and works without internet. " +
                "Your questions and your data stay on this phone. Google’s library sends Google technical diagnostics."
        AiChoice.CHATGPT ->
            "Sign in with ChatGPT, and questions count towards the plan you already have. No key, nothing extra to pay."
        AiChoice.OPENROUTER ->
            "One sign-in for models from many companies. You pay OpenRouter from your credit, usually cents per month."
        AiChoice.ANTHROPIC, AiChoice.OPENAI, AiChoice.GEMINI ->
            "You pay $company for what you use, on your own account. An API key is separate from a subscription."
        AiChoice.LOCAL ->
            "You run it with Ollama, LM Studio or something similar. The app talks only to the address you enter. If that one is at " +
                "home, your numbers never leave your own network."
        AiChoice.OFF ->
            "Every score, every comparison and the fixed questions keep working. They are worked out by plain code and never by AI. " +
                "Only questions of your own need a model."
    }

/** What to know before connecting. Honest about what doesn’t work. */
val AiChoice.caution: String?
    get() = when (this) {
        AiChoice.CHATGPT -> "This is a preview. OpenAI opened it for free, open-source apps like this one and may change it."
        AiChoice.OPENROUTER ->
            "Only hosts that promise not to store your text and not to train on it are used. A few models have none and won’t answer."
        AiChoice.ANTHROPIC ->
            "A Claude subscription doesn’t work here. Anthropic doesn’t allow it in other apps. If you have one, use “Ask in another " +
                "app” under your questions instead."
        AiChoice.GEMINI ->
            "Use a key from a project with billing turned on. Google asks people not to send personal data through its free keys. A " +
                "Gemini subscription doesn’t work here."
        AiChoice.OPENAI -> "Do you have a ChatGPT plan? Then “ChatGPT plan” is the simpler way, without a key."
        else -> null
    }

/** Who keeps what, said before anyone agrees. */
val AiChoice.whatHappensThere: String
    get() = when (this) {
        AiChoice.OPENROUTER ->
            "OpenRouter passes the text to the model you pick. The app only allows hosts that promise not to store it or train on it."
        AiChoice.LOCAL ->
            "It goes straight from this phone to that address and nowhere else. What happens with it there is up to whoever runs it."
        else -> "It goes straight from this phone to $company, under your own account and $company’s privacy terms."
    }

/** Why the app asks before it sends anything. */
val AiChoice.whyItAsks: String
    get() = when (this) {
        AiChoice.OPENROUTER ->
            "The models behind OpenRouter run on other companies’ computers, not on this phone. To answer, they have to see a short " +
                "summary of your days."
        AiChoice.LOCAL ->
            "This address can lie outside your home network. To answer, the model there has to see a short summary of your days."
        AiChoice.OPENAI ->
            "OpenAI’s models run on its own computers, not on this phone. To answer, they have to see a short summary of your days."
        else -> "$writer runs on $company’s computers, not on this phone. To answer, it has to see a short summary of your days."
    }

/** What is forgotten, said before it is. */
val AiChoice.goodbye: String
    get() = when (this) {
        AiChoice.LOCAL -> "The app forgets the address."
        AiChoice.CHATGPT -> "The app forgets the sign-in. Nothing more is sent to OpenAI."
        AiChoice.OPENROUTER -> "The app forgets the sign-in. To delete the key itself, go to openrouter.ai."
        else -> "The key is deleted from this phone. It stays valid at $company until you delete it there."
    }

/** A few words behind the name in the list of choices. */
fun AssistantState.detail(choice: AiChoice): String = when (choice) {
    AiChoice.ON_DEVICE -> onDevice.short
    AiChoice.OFF -> "simple rules"
    AiChoice.LOCAL -> when {
        choice !in connected -> "Ollama, LM Studio"
        needsConsent(choice) -> "not allowed yet"
        else -> "connected"
    }
    AiChoice.CHATGPT -> if (isReady(choice)) "connected" else "no extra cost"
    AiChoice.OPENROUTER -> if (isReady(choice)) "connected" else "your credit"
    else -> if (isReady(choice)) "connected" else "your own key"
}

/** Where the one who writes now is, and what that costs. */
val AssistantState.writerDetail: String
    get() = when (writer) {
        AiChoice.OFF -> "no AI"
        AiChoice.ON_DEVICE -> "free and private"
        AiChoice.LOCAL -> hostOutsideHome?.let { "at $it" } ?: "in your own network"
        else -> "on your own account"
    }

/** Where "My computer" is, when its address can lie outside the home network. */
val AssistantState.hostOutsideHome: String?
    get() = Provider.local(settings.localAddress)?.takeIf { it.mayLeaveHome }?.let { URI(it.baseUrl).host }

/** The model used when none was picked. */
val AssistantState.standardModel: AiModel?
    get() = (if (settings.choice == AiChoice.LOCAL) Provider.local(settings.localAddress) else settings.choice.provider)?.defaultModel(models)

val AssistantState.modelName: String
    get() {
        val picked = settings.models[settings.choice] ?: return standardModel?.name ?: "chosen for you"
        return models.firstOrNull { it.id == picked }?.name ?: picked
    }

/** What the model in use does. */
val AssistantState.duties: String
    get() = if (settings.writesBrief) {
        "It words the explanation on Today and answers your own questions."
    } else {
        "It answers your own questions. The explanation on Today comes from simple rules."
    }

// The model on the phone

val OnDeviceStatus.title: String
    get() = when (this) {
        OnDeviceStatus.CHECKING -> "Looking for the model"
        OnDeviceStatus.READY -> "Ready on this phone"
        OnDeviceStatus.CAN_DOWNLOAD -> "One download away"
        OnDeviceStatus.DOWNLOADING -> "Still downloading"
        OnDeviceStatus.NEEDS_UPDATE -> "Needs a newer Android"
        OnDeviceStatus.NOT_SUPPORTED -> "Not on this phone"
    }

/** Why, and what to do about it. */
fun OnDeviceStatus.advice(duties: String): String = when (this) {
    OnDeviceStatus.CHECKING -> "This takes a moment."
    OnDeviceStatus.READY -> duties
    OnDeviceStatus.CAN_DOWNLOAD -> "This phone can run it. The model is fetched once and is large, so use Wi-Fi."
    OnDeviceStatus.DOWNLOADING ->
        "Android is fetching the model. That goes faster on Wi-Fi with the phone charging. Until then, simple rules do the writing."
    OnDeviceStatus.NEEDS_UPDATE -> "Look for an update in your phone’s settings. Until then, simple rules do the writing."
    OnDeviceStatus.NOT_SUPPORTED ->
        "It needs a recent phone, such as Pixel 9 or Galaxy S25. On a new one it can take a few hours to show up. Nothing is missing " +
            "without it: simple rules do the writing. For questions of your own, choose another model."
}

/** Inside a sentence elsewhere, where the title alone would say too little. */
val OnDeviceStatus.whyNot: String
    get() = when (this) {
        OnDeviceStatus.READY, OnDeviceStatus.CHECKING -> ""
        OnDeviceStatus.CAN_DOWNLOAD -> "The free one for this phone has to be downloaded first."
        OnDeviceStatus.DOWNLOADING -> "The free one on this phone is still downloading."
        OnDeviceStatus.NEEDS_UPDATE -> "The free one built into newer phones needs a newer Android."
        OnDeviceStatus.NOT_SUPPORTED -> "The free one built into some newer phones doesn’t run on this one."
    }

private val OnDeviceStatus.short: String
    get() = when (this) {
        OnDeviceStatus.CHECKING -> "free, on some newer phones"
        OnDeviceStatus.READY -> "free and private"
        OnDeviceStatus.CAN_DOWNLOAD -> "free, one download"
        OnDeviceStatus.DOWNLOADING -> "still downloading"
        OnDeviceStatus.NEEDS_UPDATE -> "needs a newer Android"
        OnDeviceStatus.NOT_SUPPORTED -> "not on this phone"
    }

// Connecting

/** What went wrong, and what to do next. */
val ConnectFailure.words: String
    get() = when (problem) {
        AiProblem.BAD_KEY -> if (choice.takesKey) {
            "${choice.company} didn’t accept this key. Copy it once more, from the first to the last character."
        } else {
            "${choice.firstCompany} didn’t accept the sign-in. Try again."
        }
        AiProblem.NO_CREDIT -> "The key works, but there is no credit left on this account."
        AiProblem.UNREACHABLE -> if (choice == AiChoice.LOCAL) {
            "No answer at this address. Is the computer on, and does the program accept other devices? At home, both have to be in " +
                "the same Wi-Fi."
        } else {
            "${choice.firstCompany} didn’t answer. Check your connection and try again in a moment."
        }
        else -> message
    }
