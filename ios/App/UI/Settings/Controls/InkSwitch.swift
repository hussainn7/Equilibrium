import SwiftUI

/// A switch in the manner of the segmented control: a square key that slides to the side
/// that applies. On is ink, because yellow means a range and blue means you.
struct InkSwitchStyle: ToggleStyle {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.dynamicTypeSize) private var textSize

    func makeBody(configuration: Configuration) -> some View {
        Button {
            withAnimation(reduceMotion ? nil : .easeOut(duration: 0.2)) { configuration.isOn.toggle() }
        } label: {
            if textSize.isAccessibilitySize {
                VStack(alignment: .leading, spacing: 0) {
                    configuration.label
                    track(configuration.isOn).padding(.leading, margin).padding(.bottom, 20)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            } else {
                HStack(spacing: 16) {
                    configuration.label.frame(maxWidth: .infinity, alignment: .leading)
                    track(configuration.isOn)
                }
            }
        }
        .buttonStyle(RowButtonStyle())
        .sensoryFeedback(.selection, trigger: configuration.isOn)
        .accessibilityRepresentation { Toggle(isOn: configuration.$isOn) { configuration.label } }
    }

    private func track(_ isOn: Bool) -> some View {
        ZStack(alignment: isOn ? .trailing : .leading) {
            RoundedRectangle(cornerRadius: 9).fill(isOn ? Palette.ink : Palette.recess2)
            RoundedRectangle(cornerRadius: 9).strokeBorder(isOn ? Palette.ink : Palette.tick)
            RoundedRectangle(cornerRadius: 6)
                .fill(isOn ? Palette.enamel : Palette.ink2)
                .frame(width: 22, height: 22)
                .overlay { if isOn { Palette.ink.frame(width: 2.4, height: 9) } }
                .padding(5)
        }
        .frame(width: 54, height: 32)
    }
}

/// A row with a switch and a line on what it does.
struct SwitchRow: View {
    let title: String
    let detail: String
    @Binding var isOn: Bool

    var body: some View {
        Toggle(isOn: $isOn) {
            VStack(alignment: .leading, spacing: 3) {
                Text(title).type(.row, weight: 600).foregroundStyle(Palette.ink)
                Text(detail).type(.label).foregroundStyle(Palette.ink2)
            }
            .multilineTextAlignment(.leading)
            .padding(.vertical, 14)
            .padding(.leading, margin)
        }
        .toggleStyle(InkSwitchStyle())
        .padding(.trailing, margin)
    }
}
