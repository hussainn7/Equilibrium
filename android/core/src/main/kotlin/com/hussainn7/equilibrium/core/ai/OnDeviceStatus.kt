package com.hussainn7.equilibrium.core.ai

/**
 * Why the model on this phone can or can't be used right now. The words never promise that
 * nothing leaves the phone: Google's library reports diagnostics about itself to Google.
 */
enum class OnDeviceStatus(val message: String) {
    CHECKING("Looking for the model on this phone."),
    READY("Runs on this phone, and your health data stays here. Google’s library sends Google technical diagnostics."),
    CAN_DOWNLOAD("This phone can run it. The model has to be downloaded once and is large, so use Wi-Fi."),
    DOWNLOADING("The model is still downloading. Try again later."),
    NEEDS_UPDATE("Needs a newer version of Android first."),
    NOT_SUPPORTED(
        "Google’s model isn’t available on this phone. It needs a recent one, such as Pixel 9 or Galaxy S25. " +
            "On a new phone it can take a few hours to show up.",
    ),
}
