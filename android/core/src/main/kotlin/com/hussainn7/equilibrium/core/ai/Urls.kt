package com.hussainn7.equilibrium.core.ai

import java.net.URLDecoder
import java.net.URLEncoder

/** Percent-encodes everything but letters, digits and `-._~`. */
internal fun String.urlEncoded(): String =
    URLEncoder.encode(this, "UTF-8").replace("+", "%20").replace("*", "%2A").replace("%7E", "~")

internal fun formEncoded(fields: List<Pair<String, String>>): String =
    fields.joinToString("&") { (name, value) -> "${name.urlEncoded()}=${value.urlEncoded()}" }

internal fun String.withQuery(vararg fields: Pair<String, String>): String = "$this?${formEncoded(fields.toList())}"

/** The fields after the question mark. A plus stays a plus, because sign-in codes can hold one. */
fun queryFields(url: String): Map<String, String> =
    url.substringAfter('?', "").split('&').filter { it.isNotEmpty() }.associate {
        it.substringBefore('=').urlDecoded() to it.substringAfter('=', "").urlDecoded()
    }

/** Any app on the phone can call the sign-in address, so broken escapes stay as they are. */
private fun String.urlDecoded(): String = try {
    URLDecoder.decode(replace("+", "%2B"), "UTF-8")
} catch (_: IllegalArgumentException) {
    this
}
