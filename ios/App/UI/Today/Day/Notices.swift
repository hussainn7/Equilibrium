import SwiftUI

/// Something went wrong: what, and the step that solves it. As calm as everything else.
struct ProblemNotice: View {
    let problem: AppProblem

    @Environment(AppModel.self) private var model
    @Environment(\.openURL) private var openURL

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            HStack(alignment: .top, spacing: 8) {
                Text(problem.message)
                    .type(.label)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.top, 12)
                Spacer(minLength: 0)
                Button { withAnimation(.easeOut(duration: 0.2)) { model.problem = nil } } label: {
                    Icon(.close, scale: 0.8).foregroundStyle(Palette.ink2).frame(width: 44, height: 44, alignment: .trailing).contentShape(.rect)
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Hide this message")
            }
            Button(action.label) { action.run() }.buttonStyle(QuietButtonStyle())
        }
        .padding(.horizontal, margin)
        .padding(.bottom, 4)
        .overlay(alignment: .bottom) { EngravedRule() }
    }

    private var action: (label: String, run: () -> Void) {
        switch problem.fix {
        case .reconnectGoogle: return ("Sign in again", { Task { await model.connectGoogle() } })
        case .openHealth: return ("Open Health", { if let url = URL(string: "x-apple-health://") { openURL(url) } })
        case nil: return ("Try again", { Task { await model.sync() } })
        }
    }
}

/// Made-up numbers have to say so.
struct DemoNotice: View {
    @Environment(Router.self) private var router

    var body: some View {
        Button { router.sheet = .settings } label: {
            (Text("This is demo data. ").foregroundStyle(Palette.ink2) + Text("Connect yours").foregroundStyle(Palette.steel).fontWeight(.semibold))
                .type(.label)
                .frame(maxWidth: .infinity, minHeight: 48, alignment: .leading)
                .padding(.horizontal, margin)
        }
        .buttonStyle(RowButtonStyle())
        .overlay(alignment: .bottom) { EngravedRule() }
    }
}

/// What to do with the rest of the day, on its own because it is the one thing to do.
struct ActionPart: View {
    let text: String

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            if let end = text.range(of: ". ") {
                Text(text[..<end.lowerBound] + ".").type(.reason)
                Text(text[end.upperBound...]).type(.reason, weight: 600)
            } else {
                Text(text).type(.reason, weight: 600)
            }
        }
        .fixedSize(horizontal: false, vertical: true)
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, margin)
        .padding(.vertical, 20)
        .overlay(alignment: .bottom) { EngravedRule() }
        .accessibilityElement(children: .combine)
    }
}
