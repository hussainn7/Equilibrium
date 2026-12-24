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
    NEEDS_UPDATE("Needs an update of Android or of Google’s AICore app first."),
    NOT_SUPPORTED("This phone doesn’t offer Google’s model. Only some recent ones do, such as Pixel 9 and Galaxy S25."),
}
