import SwiftUI

/// Which parts Today shows, and in which order.
struct EditToday: View {
    @Binding var layout: TodayLayout
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        VStack(spacing: 0) {
            SheetHeader(title: "Edit Today", note: "Tap to show or hide. Drag to change the order.", onClose: { dismiss() })
            List {
                ForEach($layout.items) { $item in
                    row($item)
                        .listRowBackground(Color.clear)
                        .listRowSeparatorTint(Palette.line)
                        .listRowInsets(EdgeInsets(top: 0, leading: margin, bottom: 0, trailing: 12))
                }
                .onMove { layout.items.move(fromOffsets: $0, toOffset: $1) }
            }
            .listStyle(.plain)
            .scrollContentBackground(.hidden)
            .environment(\.editMode, .constant(.active))
            .environment(\.defaultMinListRowHeight, 56)
        }
        .foregroundStyle(Palette.ink)
        .presentationBackground { EnamelBackground() }
        .presentationDetents([.height(500), .large])
        .presentationDragIndicator(.visible)
        .sensoryFeedback(.selection, trigger: layout)
    }

    private func row(_ item: Binding<TodayLayout.Item>) -> some View {
        let isShown = item.wrappedValue.isShown
        return Button { item.wrappedValue.isShown.toggle() } label: {
            HStack(spacing: 14) {
                Icon(.check).foregroundStyle(Palette.ink).opacity(isShown ? 1 : 0)
                Text(item.wrappedValue.part.title).type(.row, weight: 600).foregroundStyle(isShown ? Palette.ink : Palette.ink2)
                Spacer(minLength: 0)
                if !isShown { Text("Hidden").type(.label).foregroundStyle(Palette.ink2) }
            }
            .frame(minHeight: 56)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isShown ? .isSelected : [])
        .accessibilityValue(isShown ? "Shown" : "Hidden")
    }
}

/// Title, one line of help and a way out, for the small sheets of Today.
struct SheetHeader: View {
    let title: String
    var note: String?
    let onClose: () -> Void

    var body: some View {
        HStack(alignment: .top) {
            VStack(alignment: .leading, spacing: 4) {
                Text(title).type(.section).accessibilityAddTraits(.isHeader)
                if let note { Text(note).type(.label).foregroundStyle(Palette.ink2) }
            }
            .padding(.top, 10)
            Spacer(minLength: 12)
            Button(action: onClose) {
                Icon(.close).frame(width: 44, height: 44, alignment: .trailing).contentShape(.rect)
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Close")
        }
        .padding(.horizontal, margin)
        .padding(.top, 18)
        .padding(.bottom, 12)
    }
}
