import SwiftUI

struct YourData: View {
    @Environment(AppModel.self) private var model
    @State private var export: Export?
    @State private var isPreparing = false
    @State private var isChoosing = false
    @State private var isAdding = false
    @State private var remark: String?

    private struct Export: Identifiable {
        let url: URL
        var id: URL { url }
    }

    var body: some View {
        RowSection("Your data is yours") {
            Button(action: share) {
                LineLabel(title: "Export as a file", detail: "all days and notes", showsArrow: false) {
                    if isPreparing { WorkingMark() } else { Icon(.share).foregroundStyle(Palette.ink2) }
                }
            }
            .buttonStyle(RowButtonStyle())
            .disabled(isPreparing)
            Hairline()
            Button { isChoosing = true } label: {
                LineLabel(title: "Add a file", detail: "an export from any phone", showsArrow: false) {
                    if isAdding { WorkingMark() } else { Icon(.plus).foregroundStyle(Palette.ink2) }
                }
            }
            .buttonStyle(RowButtonStyle())
            .disabled(isAdding)
            if let remark { Notice(text: remark).padding(.horizontal, margin).padding(.bottom, 16) }
            Hairline()
            PageLink("Erase everything", page: SettingsPage.erase)
        }
        .fileImporter(isPresented: $isChoosing, allowedContentTypes: [.json]) { add($0) }
        .sheet(item: $export) { ShareSheet(url: $0.url).presentationDetents([.medium, .large]) }
    }

    private func share() {
        isPreparing = true
        remark = nil
        ExportedFiles.remove()
        Task {
            // Lets the row show that it is working before a few megabytes are written.
            await Task.yield()
            do { export = Export(url: try model.exportFile()) } catch {
                remark = "The file couldn’t be written: \(error.localizedDescription)"
            }
            isPreparing = false
        }
    }

    private func add(_ choice: Result<URL, Error>) {
        guard case .success(let url) = choice else { return }
        isAdding = true
        remark = nil
        Task {
            do {
                let file = try await model.importFile(url)
                let days = file.days.count, notes = file.journal.count
                remark = "Added \(days) \(days == 1 ? "day" : "days") and notes on \(notes) \(notes == 1 ? "day" : "days")."
            } catch {
                remark = error.localizedDescription
            }
            isAdding = false
            if let remark { AccessibilityNotification.Announcement(remark).post() }
        }
    }
}

private struct ShareSheet: UIViewControllerRepresentable {
    let url: URL

    func makeUIViewController(context: Context) -> UIActivityViewController {
        let controller = UIActivityViewController(activityItems: [url], applicationActivities: nil)
        controller.completionWithItemsHandler = { _, isDone, _, _ in if isDone { ExportedFiles.remove() } }
        return controller
    }

    func updateUIViewController(_ controller: UIActivityViewController, context: Context) {}
}

/// The copies made for the share sheet. They hold everything, so they don't stay around.
enum ExportedFiles {
    static func remove() {
        let files = FileManager.default
        let all = (try? files.contentsOfDirectory(at: .temporaryDirectory, includingPropertiesForKeys: nil)) ?? []
        for file in all where file.lastPathComponent.hasPrefix("Equilibrium ") && file.pathExtension == "json" {
            try? files.removeItem(at: file)
        }
    }
}

/// A screen of its own is the confirmation: it says what goes and what stays.
struct ErasePage: View {
    @Environment(AppModel.self) private var model
    @Environment(\.closeSheet) private var close
    @Environment(\.dismiss) private var dismiss
    @State private var isErasing = false

    var body: some View {
        StepScreen(title: "Erase everything") {
            VStack(alignment: .leading, spacing: 0) {
                Opening("Start from nothing?", "This can’t be undone. Export a file first if you want to keep your notes.")
                EngravedRule()
                Part("What goes") { Statements(items: goes) }
                Part("What stays") {
                    Text("Your data in Google Health and Apple Health. Equilibrium only ever had a copy.").type(.reason)
                }
            }
        } actions: {
            Button("Erase everything", action: erase).buttonStyle(PrimaryButtonStyle()).disabled(isErasing)
            Button("Keep it") { dismiss() }.buttonStyle(QuietButtonStyle())
        }
    }

    private var goes: [String] {
        let days = model.isDemo ? 0 : model.days.count, notes = model.isDemo ? 0 : model.journal.count
        return [
            days > 0 ? "\(days) \(days == 1 ? "day" : "days") of data and their scores" : "All days and scores",
            notes > 0 ? "Your notes on \(notes) \(notes == 1 ? "day" : "days")" : "All notes",
            "Sign-ins and AI keys",
            "Your settings",
        ]
    }

    private func erase() {
        isErasing = true
        Task {
            close()
            // The sheet belongs to a screen that is about to go away.
            try? await Task.sleep(for: .milliseconds(450))
            await model.eraseEverything()
            ExportedFiles.remove()
        }
    }
}
