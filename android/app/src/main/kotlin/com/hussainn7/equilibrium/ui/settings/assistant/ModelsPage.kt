package com.hussainn7.equilibrium.ui.settings.assistant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ai.AssistantState
import com.hussainn7.equilibrium.core.ai.AiChoice
import com.hussainn7.equilibrium.core.ai.AiModel
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.Icon
import com.hussainn7.equilibrium.ui.design.IconKind
import com.hussainn7.equilibrium.ui.design.QuietButton
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.design.pressable
import com.hussainn7.equilibrium.ui.design.tick
import com.hussainn7.equilibrium.ui.settings.controls.Entry
import com.hussainn7.equilibrium.ui.settings.controls.EntryField
import com.hussainn7.equilibrium.ui.settings.controls.Hairline
import com.hussainn7.equilibrium.ui.settings.controls.Opening
import com.hussainn7.equilibrium.ui.settings.controls.WorkingMark
import com.hussainn7.equilibrium.ui.shell.DetailFrame
import com.hussainn7.equilibrium.ui.shell.HeaderRule
import com.hussainn7.equilibrium.ui.shell.page

/** The live list of the chosen provider. Lazy, because OpenRouter has hundreds. */
@Composable
fun ModelsPage() {
    val assistant = currentAssistant()
    val state by assistant.current()
    val view = LocalView.current
    val choice = state.settings.choice
    val picked = state.settings.models[choice]
    val search = rememberTextFieldState()
    val shown by remember { derivedStateOf { matching(state.models, search.text.toString()) } }
    var attempt by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(state.models.isEmpty()) }
    LaunchedEffect(attempt) {
        if (state.models.isEmpty()) {
            isLoading = true
            assistant.loadModels()
        }
        isLoading = false
    }
    fun pick(id: String?) {
        view.tick()
        assistant.updateSettings { it.copy(models = if (id == null) it.models - choice else it.models + (choice to id)) }
    }

    val list = rememberLazyListState()
    val isScrolled by remember { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0 } }
    DetailFrame("Model", rule = { HeaderRule(isScrolled) }) {
        LazyColumn(Modifier.fillMaxSize(), list, horizontalAlignment = Alignment.CenterHorizontally) {
            item {
                Column(Modifier.page()) {
                    Opening(
                        "Any of these will do",
                        "The facts are worked out before a model sees them. A small, quick model words them well too, and costs less.",
                    )
                    EngravedRule()
                    ModelRow("Chosen for you", state.standardModel?.name, picked == null) { pick(null) }
                    EngravedRule()
                    if (state.models.size > MANY) {
                        EntryField(
                            "Search", "Name of a model", search, Modifier.padding(horizontal = margin, vertical = 18.dp), Entry.ADDRESS,
                        )
                    }
                }
            }
            if (state.models.isEmpty()) {
                item { Box(Modifier.page()) { Empty(state, isLoading) { attempt++ } } }
            } else if (shown.isEmpty()) {
                item { Box(Modifier.page()) { Hint("No model has this in its name.") } }
            }
            items(shown, key = { it.id }) { model ->
                Column(Modifier.page()) {
                    ModelRow(model.name, model.id.takeIf { it != model.name }, picked == model.id) { pick(model.id) }
                    Hairline()
                }
            }
        }
    }
}

/** From here on a list is searched and no longer read. */
private const val MANY = 12

internal fun matching(models: List<AiModel>, search: String): List<AiModel> {
    val words = search.split(' ').filter { it.isNotEmpty() }
    return models.filter { model -> words.all { model.name.contains(it, true) || model.id.contains(it, true) } }
}

@Composable
private fun Empty(state: AssistantState, isLoading: Boolean, onRetry: () -> Unit) {
    if (isLoading) {
        Row(
            Modifier.padding(horizontal = margin, vertical = 20.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
        ) {
            val whom = if (state.settings.choice == AiChoice.LOCAL) "your computer" else state.settings.choice.firstCompany
            WorkingMark()
            Text("Asking $whom", Role.ROW, color = palette.ink2)
        }
        return
    }
    Column {
        Hint(
            if (state.settings.choice == AiChoice.LOCAL) {
                "No list came back. Is the computer on, and is there a model installed?"
            } else {
                "The list didn’t load."
            },
        )
        QuietButton("Load again", onRetry, Modifier.padding(horizontal = margin))
    }
}

@Composable
private fun Hint(text: String) = Text(text, Role.ROW, Modifier.padding(horizontal = margin, vertical = 18.dp), color = palette.ink2)

@Composable
private fun ModelRow(name: String, detail: String?, isPicked: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().pressable(onClick).semantics { selected = isPicked }.defaultMinSize(minHeight = 60.dp)
            .padding(horizontal = margin, vertical = 12.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, Role.ROW, weight = 600)
            if (detail != null) Text(detail, Role.LABEL, color = palette.ink2)
        }
        if (isPicked) Icon(IconKind.CHECK)
    }
}
