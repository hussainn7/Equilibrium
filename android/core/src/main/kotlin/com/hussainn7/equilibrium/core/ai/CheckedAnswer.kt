package com.hussainn7.equilibrium.core.ai

import kotlinx.coroutines.flow.Flow

private const val TRIES = 2

/**
 * Lets a model answer and checks every sentence before anyone sees it. An answer that
 * fails gets one more try with the reason; after that it counts as unreliable.
 *
 * @param sources everything the answer may take numbers from.
 * @param onText gets the checked sentences so far, each time there are more.
 * @param write asks the model and emits its answer piece by piece.
 */
suspend fun checkedAnswer(
    messages: List<ChatMessage>,
    sources: List<String>,
    onText: (String) -> Unit = {},
    write: suspend (List<ChatMessage>) -> Flow<String>,
): String {
    var conversation = messages
    repeat(TRIES) {
        val gate = AnswerGate(sources)
        val received = StringBuilder()
        write(conversation).collect { piece ->
            received.append(piece)
            gate.feed(received.toString())?.let(onText)
        }
        val answer = received.trim().toString()
        val check = gate.finish(answer)
        if (check == OutputCheck.Ok) return answer
        conversation = conversation +
            ChatMessage.assistant(answer.ifEmpty { "-" }) + ChatMessage.user(Prompts.correction(check))
    }
    throw AiException(AiProblem.UNRELIABLE)
}
