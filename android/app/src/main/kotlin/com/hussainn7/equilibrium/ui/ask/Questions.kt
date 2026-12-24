package com.hussainn7.equilibrium.ui.ask

import com.hussainn7.equilibrium.ai.AssistantState
import com.hussainn7.equilibrium.core.ai.AiChoice
import com.hussainn7.equilibrium.core.ai.AiProblem
import com.hussainn7.equilibrium.core.ai.Exchange
import com.hussainn7.equilibrium.core.ai.RuleAnswers.Question
import com.hussainn7.equilibrium.ui.settings.SettingsPage
import com.hussainn7.equilibrium.ui.settings.assistant.whyNot
import com.hussainn7.equilibrium.ui.settings.assistant.writer
import com.hussainn7.equilibrium.ui.shell.Sheet

/** The answers about one day. A failed try goes once the same question was asked again. */
internal fun List<Exchange>.about(day: String): List<Exchange> {
    val all = filter { it.day == day }
    return all.filterIndexed { i, exchange ->
        exchange.state !is Exchange.State.Failed || all.drop(i + 1).none { it.question == exchange.question }
    }
}

/** The fixed questions that haven't been asked, the ones about [topic] first. */
internal fun openQuestions(topic: Sheet.Topic, isToday: Boolean, asked: List<Exchange>): List<Question> {
    val order = when (topic) {
        Sheet.Topic.TODAY -> listOf(Question.TODAY, Question.WHY_RECOVERY, Question.SLEEP, Question.WEEK)
        Sheet.Topic.SLEEP -> listOf(Question.SLEEP, Question.WHY_RECOVERY, Question.WEEK, Question.TODAY)
        Sheet.Topic.RECOVERY -> listOf(Question.WHY_RECOVERY, Question.SLEEP, Question.TODAY, Question.WEEK)
        Sheet.Topic.LOAD -> listOf(Question.TODAY, Question.WEEK, Question.WHY_RECOVERY, Question.SLEEP)
        Sheet.Topic.TRENDS -> listOf(Question.WEEK, Question.WHY_RECOVERY, Question.SLEEP, Question.TODAY)
    }
    // How hard to go is only worth asking while the day lasts.
    return order.filter { question -> asked.none { it.question == question.text } && (question != Question.TODAY || isToday) }
}

internal fun openingTitle(topic: Sheet.Topic, isToday: Boolean): String = when (topic) {
    Sheet.Topic.TODAY -> if (isToday) "What would you like to know?" else "What about this day?"
    Sheet.Topic.SLEEP -> "About your sleep"
    Sheet.Topic.RECOVERY -> "About your recovery"
    Sheet.Topic.LOAD -> "About your load"
    Sheet.Topic.TRENDS -> "About your last weeks"
}

/** Whether free questions can be asked, and if not, what is missing. */
internal val AssistantState.ownQuestion: String
    get() {
        val choice = settings.choice
        return when {
            isReady -> "Write it below. ${choice.writer} answers from your numbers, and each sentence is checked against them before you see it."
            choice == AiChoice.ON_DEVICE ->
                listOf("This needs a language model.", onDevice.whyNot, "There are other ways, also free ones.")
                    .filter { it.isNotEmpty() }.joinToString(" ")
            choice == AiChoice.OFF -> "This needs a language model, and you chose to use none."
            choice in connected ->
                "This needs a language model. Yours is connected, but you haven’t allowed sending your numbers to it."
            else -> "This needs a language model. None is connected yet."
        }
    }

/** Who answered, under the answer. */
internal val Exchange.signature: String
    get() = when (val writer = source) {
        null -> "By simple rules"
        AiChoice.ON_DEVICE -> "The model on this phone, checked against your numbers"
        else -> "${writer.writer}, checked against your numbers"
    }

/** Where a failed answer can be put right, besides asking again. */
internal class Fix(val label: String, val page: SettingsPage)

internal fun fix(problem: AiProblem, writer: AiChoice?): Fix? = when {
    writer == null -> null
    problem in passing -> null
    problem in aboutTheModel && writer != AiChoice.ON_DEVICE -> Fix("Pick another model", SettingsPage.Models)
    else -> Fix("Model settings", SettingsPage.Choice(writer))
}

/** Over by itself, or not a failure at all. */
private val passing = setOf(AiProblem.STOPPED, AiProblem.BROKE_OFF, AiProblem.NOT_IN_FRONT, AiProblem.RATE_LIMITED, AiProblem.PHONE_LIMIT)
private val aboutTheModel = setOf(AiProblem.MODEL_NOT_FOUND, AiProblem.REFUSED, AiProblem.UNRELIABLE)
