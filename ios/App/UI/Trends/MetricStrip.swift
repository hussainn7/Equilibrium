import SwiftUI

/// The values to look at, engraved along the top. A tick slides under the open one.
struct MetricStrip: View {
    @Binding var selection: TrendMetric

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Namespace private var space

    private let fade: CGFloat = 44

    var body: some View {
        ScrollViewReader { strip in
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 22) {
                    ForEach(TrendMetric.allCases) { metric in button(metric).id(metric) }
                }
                .padding(.leading, margin)
                .padding(.trailing, fade)
            }
            .onChange(of: selection) {
                withAnimation(reduceMotion ? nil : .easeOut(duration: 0.26)) { strip.scrollTo(selection, anchor: .center) }
            }
        }
        // Names run out at the edge, so it shows that there are more.
        .mask {
            HStack(spacing: 0) {
                LinearGradient(colors: [.clear, .black], startPoint: .leading, endPoint: .trailing).frame(width: margin - 4)
                Color.black
                LinearGradient(colors: [.black, .clear], startPoint: .leading, endPoint: .trailing).frame(width: fade)
            }
        }
        .dynamicTypeSize(...DynamicTypeSize.accessibility1)
        .overlay(alignment: .bottom) { EngravedRule() }
        .background { HeaderBackground() }
        .sensoryFeedback(.selection, trigger: selection)
        .accessibilityElement(children: .contain)
        .accessibilityLabel("What to look at")
    }

    private func button(_ metric: TrendMetric) -> some View {
        let isOn = metric == selection
        return Button {
            withAnimation(reduceMotion ? nil : .easeOut(duration: 0.26)) { selection = metric }
        } label: {
            // The bold name keeps its room, so nothing shifts when another one opens.
            Text(metric.label).type(.row, weight: 650).hidden()
                .overlay { Text(metric.label).type(.row, weight: isOn ? 650 : 500).fixedSize() }
                .foregroundStyle(isOn ? Palette.ink : Palette.ink2)
                .padding(.top, 10)
                .padding(.bottom, 16)
                .frame(minHeight: 48)
                .overlay(alignment: .bottom) {
                    if isOn { Palette.ink.frame(width: 2.4, height: 9).padding(.bottom, 3).matchedGeometryEffect(id: "tick", in: space) }
                }
                .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isOn ? .isSelected : [])
    }
}
