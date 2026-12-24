import SwiftUI

/// The live list of the chosen provider.
struct ModelsPage: View {
    @Environment(AppModel.self) private var model
    @State private var search = ""
    @State private var isLoading = false

    private var assistant: Assistant { model.assistant }
    private var choice: AIChoice { assistant.settings.choice }
    private var picked: String? { assistant.settings.models[choice.rawValue] }

    private var shown: [RemoteClient.Model] {
        let words = search.trimmingCharacters(in: .whitespaces)
        guard !words.isEmpty else { return assistant.models }
        return assistant.models.filter { $0.name.localizedCaseInsensitiveContains(words) || $0.id.localizedCaseInsensitiveContains(words) }
    }

    var body: some View {
        DetailScreen(title: "Model") {
            Opening("Small ones do well", "The facts are worked out before a model sees them, so a small, quick model words them as well as a large one, and costs less.")
            EngravedRule()
            LazyVStack(alignment: .leading, spacing: 0) {
                row("Chosen for you", detail: choice.standard(in: assistant.models)?.name, id: nil)
                EngravedRule()
                if assistant.models.isEmpty {
                    empty
                } else {
                    // OpenRouter lists hundreds.
                    if assistant.models.count > 12 {
                        EntryField(label: "Search", example: "Name of a model", text: $search)
                            .autocorrectionDisabled()
                            .padding(.horizontal, margin)
                            .padding(.vertical, 18)
                    }
                    ForEach(shown) { item in
                        row(item.name, detail: item.name == item.id ? nil : item.id, id: item.id)
                        Hairline()
                    }
                    if shown.isEmpty { note("No model has this in its name.") }
                }
            }
        }
        .task { if assistant.models.isEmpty { await load() } }
    }

    private var empty: some View {
        VStack(alignment: .leading, spacing: 4) {
            if isLoading {
                HStack(spacing: 12) {
                    WorkingMark()
                    Text("Asking \(choice.firstCompany)").type(.row).foregroundStyle(Palette.ink2)
                }
                .padding(.horizontal, margin)
                .padding(.vertical, 20)
            } else {
                note(choice == .local
                     ? "The computer answers, but offers no model. Install one there first, then load the list again."
                     : "The list didn’t load.")
                Button("Load again") { Task { await load() } }.buttonStyle(QuietButtonStyle()).padding(.horizontal, margin)
            }
        }
    }

    private func note(_ text: String) -> some View {
        Text(text).type(.row).foregroundStyle(Palette.ink2).padding(.horizontal, margin).padding(.vertical, 18)
    }

    private func row(_ name: String, detail: String?, id: String?) -> some View {
        Button { assistant.settings.models[choice.rawValue] = id } label: {
            HStack(spacing: 12) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(name).type(.row, weight: 600).foregroundStyle(Palette.ink)
                    if let detail { Text(detail).type(.label).foregroundStyle(Palette.ink2) }
                }
                .multilineTextAlignment(.leading)
                .frame(maxWidth: .infinity, alignment: .leading)
                if picked == id { Icon(.check).foregroundStyle(Palette.ink) }
            }
            .padding(.vertical, 12)
            .frame(minHeight: 60)
            .padding(.horizontal, margin)
        }
        .buttonStyle(RowButtonStyle())
        .accessibilityAddTraits(picked == id ? .isSelected : [])
        .sensoryFeedback(.selection, trigger: picked) { _, new in new == id }
    }

    private func load() async {
        isLoading = true
        await assistant.loadModels()
        isLoading = false
    }
}
