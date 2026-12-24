package com.hussainn7.equilibrium.core.ai

/** Lets a streamed answer onto the screen one checked sentence at a time. */
class AnswerGate(private val sources: List<String>) {
    private var shown = ""

    /**
     * @param text everything received so far.
     * @return the finished sentences, or null when nothing new can be shown.
     */
    fun feed(text: String): String? {
        val ready = text.take(lastSentenceEnd(text)).trim()
        if (ready == shown || OutputValidator.check(ready, sources) != OutputCheck.Ok) return null
        shown = ready
        return ready
    }

    fun finish(text: String): OutputCheck = OutputValidator.check(text, sources)

    /** A full stop inside a number has a digit after it, not a space. */
    private fun lastSentenceEnd(text: String): Int = 1 + text.indices.indexOfLast { i ->
        text[i] == '\n' || (text[i] in ".!?" && i + 1 < text.length && text[i + 1].isWhitespace())
    }
}
