import SwiftUI

/// Where the data comes from, and what happens to it.
struct SourceScreen: View {
    let choose: (DataSource) -> Void
    let finish: () -> Void

    var body: some View {
        StepScreen {
            VStack(alignment: .leading, spacing: 0) {
                Opening("Where your data comes from", "Your band keeps syncing with the Google Health app, as it does now. Equilibrium reads a copy.")
                EngravedRule()
                ForEach([DataSource.appleHealth, .google], id: \.self) { source in
                    Button { choose(source) } label: { SourceRowLabel(source: source) }.buttonStyle(RowButtonStyle())
                    EngravedRule()
                }
                Part("What stays on this iPhone") {
                    VStack(alignment: .leading, spacing: 14) {
                        Statements(items: [
                            "Your data and every score made from it",
                            "Your notes",
                        ])
                        Text("There is no account and no server, no ads and no tracking. Nobody else sees your numbers, unless you connect an online AI yourself. The app then asks first and shows you the exact text.")
                            .type(.label).foregroundStyle(Palette.ink2)
                    }
                }
            }
        } actions: {
            DemoButton(finish: finish)
        }
    }
}

/// One way to real data: what it is called, what it takes and what it brings.
struct SourceRowLabel: View {
    let source: DataSource
    /// What is connected now. Apple Health is only recommended as a first source.
    var current: DataSource?

    var body: some View {
        HStack(spacing: 16) {
            VStack(alignment: .leading, spacing: 5) {
                TaggedTitle(
                    title: source == .google ? "Google directly" : "Apple Health",
                    tag: source == current ? "Connected" : source == .appleHealth && current == nil ? "Recommended" : nil
                )
                Text(text).type(.label).foregroundStyle(Palette.ink2)
            }
            .multilineTextAlignment(.leading)
            .frame(maxWidth: .infinity, alignment: .leading)
            Icon(.right).foregroundStyle(Palette.tick)
        }
        .padding(.vertical, 18)
        .padding(.horizontal, margin)
    }

    private var text: String {
        source == .google
            ? "About five minutes. Adds heart rate variability and skin temperature. You make a free client ID for it."
            : "Two short steps, no account. Brings sleep, heart rate, breathing, blood oxygen and activity."
    }
}
