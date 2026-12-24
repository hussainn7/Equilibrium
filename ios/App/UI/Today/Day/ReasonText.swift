import SwiftUI

/// The sentences under the verdict. A model may word them better a moment later, so room
/// for its text is kept from the start and nothing below ever moves.
struct ReasonText: View {
    let rules: String
    let written: String?
    /// A model is ready and may still write.
    let keepsRoom: Bool

    @Environment(\.dynamicTypeSize) private var textSize

    var body: some View {
        if keepsRoom {
            ZStack(alignment: .topLeading) {
                Text(rules.keepingUnits).padding(.bottom, 36)
                Text(textSize.isAccessibilitySize ? " \n \n \n \n " : " \n \n ").padding(.bottom, 20)
            }
            .hidden()
            .frame(maxWidth: .infinity, alignment: .topLeading)
            .overlay(alignment: .topLeading) {
                // Too long for the room: the rules' sentences stay.
                ViewThatFits(in: .vertical) {
                    if let written { Text(written.keepingUnits).padding(.bottom, 8) }
                    Text(rules.keepingUnits)
                }
                .id(written)
                .transition(.opacity)
            }
            .animation(.easeOut(duration: 0.25), value: written)
        } else {
            Text(rules.keepingUnits)
                .fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: .infinity, alignment: .topLeading)
                .padding(.bottom, 36)
        }
    }
}

extension String {
    /// Numbers stay on one line with their units: "13 %", "7 h 40 min".
    var keepingUnits: String {
        replacing(/(\d) (%|h\b|min\b|bpm\b|ms\b)/) { "\($0.1)\u{00A0}\($0.2)" }
            .replacing(/(\d\u{00A0}h) (\d)/) { "\($0.1)\u{00A0}\($0.2)" }
    }
}
