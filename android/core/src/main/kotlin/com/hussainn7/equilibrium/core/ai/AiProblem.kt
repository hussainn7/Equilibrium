package com.hussainn7.equilibrium.core.ai

/** Why there is no answer or no connection, in words for the person using the app. */
enum class AiProblem(val message: String) {
    // From a provider
    BAD_KEY("The key or sign-in was not accepted. Connect again."),
    NO_CREDIT("There is no credit left on this account."),
    PLAN_LIMIT("Your ChatGPT plan has reached its limit for now."),
    RATE_LIMITED("Too many requests. Try again in a minute."),
    MODEL_NOT_FOUND("This model is no longer available. Pick another one in Settings."),
    REFUSED("The model declined to answer this."),
    BROKE_OFF("The answer broke off. Try again."),
    SERVER("The provider had a problem."),
    UNREACHABLE("There was no answer. Check your connection and try again."),
    NOT_PRIVATE("Use an https address. Plain http only works inside your own network."),

    // While signing in
    SIGN_IN_CANCELLED("Sign-in was cancelled."),
    SIGN_IN_FAILED("The sign-in didn’t finish. Try again."),
    NO_PLAN_ACCESS("ChatGPT didn’t allow this app to use your plan."),
    NOT_STORED("This phone couldn’t store the sign-in safely. Try again."),
    NO_BROWSER("Signing in needs a browser, and none was found on this phone."),

    // From the model on the phone
    NOT_IN_FRONT("The model on this phone only answers while the app is open. Try again."),
    PHONE_LIMIT("The model on this phone has done enough for now. Try again later."),
    NO_SPACE("There is not enough free space for the model."),
    DOWNLOAD_FAILED("The model could not be downloaded. Try again on Wi-Fi."),

    // From the app itself
    NOT_CONNECTED("No model is connected yet."),
    NEEDS_CONSENT("Allow sending your numbers first."),
    UNRELIABLE("The answer didn’t match your data, so it isn’t shown. Try asking differently."),
    BAD_ADDRESS("Enter an address like 192.168.1.20:11434."),
    STOPPED("Stopped."),
}

/** @param message replaces the general words when a provider explains itself. */
class AiException(
    val problem: AiProblem,
    override val message: String = problem.message,
    cause: Throwable? = null,
) : Exception(message, cause)
