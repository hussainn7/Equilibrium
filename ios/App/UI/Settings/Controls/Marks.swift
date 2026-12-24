import SwiftUI

/// Three lines that rise in turn while the app waits for something.
struct WorkingMark: View {
    var color = Palette.ink2
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        TimelineView(.animation(minimumInterval: 1 / 30, paused: reduceMotion)) { time in
            Canvas { ctx, size in
                let turn = reduceMotion ? 0.35 : time.date.timeIntervalSinceReferenceDate / 1.2
                for i in 0..<3 {
                    let length = Self.length(turn - Double(i) * 0.16)
                    let line = CGRect(x: 1 + CGFloat(i) * 6, y: size.height - length, width: 1.8, height: length)
                    ctx.fill(Path(line), with: .color(color))
                }
            }
        }
        .frame(width: 16, height: 16)
        .accessibilityHidden(true)
    }

    private static func length(_ turn: Double) -> CGFloat { 5 + 4.5 * (sin(turn * 2 * .pi) + 1) }
}

/// A few words in an outline, next to a name.
struct Tag: View {
    let text: String

    var body: some View {
        Text(text)
            .type(.axis, weight: 600)
            .lineLimit(1)
            .foregroundStyle(Palette.ink2)
            .padding(.horizontal, 7)
            .padding(.vertical, 2)
            .overlay { RoundedRectangle(cornerRadius: 5).strokeBorder(Palette.tick) }
    }
}

/// A name with its tag on the same line, or below it when the text is large.
struct TaggedTitle: View {
    let title: String
    let tag: String?

    var body: some View {
        ViewThatFits(in: .horizontal) {
            HStack(alignment: .firstTextBaseline, spacing: 10) { parts }
            VStack(alignment: .leading, spacing: 4) { parts }
        }
    }

    @ViewBuilder private var parts: some View {
        Text(title).type(.section).foregroundStyle(Palette.ink)
        if let tag { Tag(text: tag) }
    }
}

/// Something that went wrong, said calmly. The line on the left keeps it apart from the
/// text around it without a colour for "bad".
struct Notice: View {
    let text: String

    var body: some View {
        Text(text)
            .type(.row)
            .foregroundStyle(Palette.ink)
            .multilineTextAlignment(.leading)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.leading, 14)
            .overlay(alignment: .leading) { Palette.ink.frame(width: 2.4) }
            .accessibilityElement(children: .combine)
    }
}

/// Asks once more in place, so a slip of the finger does nothing.
struct ConfirmButton: View {
    let title: String
    let explanation: String
    var confirm: String?
    let action: () -> Void

    @State private var isAsking = false

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            if isAsking {
                Text(explanation).type(.row).foregroundStyle(Palette.ink).padding(.top, 12)
                Flow(spacing: 28, lineSpacing: 0) {
                    Button(confirm ?? title) {
                        isAsking = false
                        action()
                    }
                    .buttonStyle(QuietButtonStyle(color: Palette.ink))
                    Button("Keep it") { isAsking = false }.buttonStyle(QuietButtonStyle())
                }
            } else {
                Button(title) { isAsking = true }.buttonStyle(QuietButtonStyle())
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .animation(.easeOut(duration: 0.2), value: isAsking)
    }
}

/// The segmented control. At very large text sizes its words don't fit side by side, so
/// they become chips.
struct Choices<Value: Hashable>: View {
    let options: [(value: Value, label: String)]
    @Binding var selection: Value
    @Environment(\.dynamicTypeSize) private var textSize

    var body: some View {
        if textSize.isAccessibilitySize {
            Flow {
                ForEach(options, id: \.value) { option in
                    let isOn = option.value == selection
                    Button(option.label) { selection = option.value }
                        .buttonStyle(ChipStyle(isOn: isOn))
                        .accessibilityAddTraits(isOn ? .isSelected : [])
                }
            }
            .sensoryFeedback(.selection, trigger: selection)
        } else {
            Segments(options: options, selection: $selection)
        }
    }
}
