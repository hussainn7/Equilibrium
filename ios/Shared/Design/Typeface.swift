import CoreText
import SwiftUI
import UIKit

/// National Park, drawn from the routed signs of US parks. One family for everything.
enum Typeface {
    static func uiFont(_ size: CGFloat, weight: CGFloat) -> UIFont {
        let wght = 0x7767_6874 // "wght"
        let descriptor = UIFontDescriptor(fontAttributes: [
            .name: "NationalPark-Regular",
            UIFontDescriptor.AttributeName(rawValue: kCTFontVariationAttribute as String): [wght: weight],
            // Figures of equal width, so numbers never jump.
            .featureSettings: [[
                UIFontDescriptor.FeatureKey.type: kNumberSpacingType,
                UIFontDescriptor.FeatureKey.selector: kMonospacedNumbersSelector,
            ]],
        ])
        return UIFont(descriptor: descriptor, size: size)
    }

    /// For drawings, where the size is part of the geometry.
    static func fixed(_ size: CGFloat, weight: CGFloat = 500) -> Font { Font(uiFont(size, weight: weight)) }
}

/// The type scale. Every style grows with the text size chosen on the phone.
enum TextRole {
    /// 64: the one big value on a detail screen.
    case display
    /// 42: the verdict on Today.
    case verdict
    /// 34: the verdict on a detail screen.
    case title
    /// 32: Recovery, Sleep and Load on Today.
    case value
    /// 21: section titles.
    case section
    /// 18: the reason under a verdict, running text.
    case reason
    /// 17: rows and buttons.
    case row
    /// 15: labels and comparisons.
    case label
    /// 13: axes, keys and tabs. Nothing is smaller.
    case axis

    var size: CGFloat {
        switch self {
        case .display: return 64
        case .verdict: return 42
        case .title: return 34
        case .value: return 32
        case .section: return 21
        case .reason: return 18
        case .row: return 17
        case .label: return 15
        case .axis: return 13
        }
    }

    var weight: CGFloat {
        switch self {
        case .reason: return 400
        case .section: return 600
        default: return 500
        }
    }

    var tracking: CGFloat {
        switch self {
        case .display: return -1.6
        case .verdict, .title: return -0.6
        case .value: return -0.4
        case .section: return -0.1
        default: return 0
        }
    }

    /// Extra space between lines, to reach the line heights of the design.
    var leading: CGFloat {
        switch self {
        case .reason: return 4
        case .label: return 2
        default: return 0
        }
    }

    var scalesWith: Font.TextStyle {
        switch self {
        case .display, .verdict: return .largeTitle
        case .title, .value: return .title
        case .section: return .title3
        case .reason, .row: return .body
        case .label: return .subheadline
        case .axis: return .footnote
        }
    }
}

private struct RoleModifier: ViewModifier {
    @ScaledMetric private var size: CGFloat
    private let role: TextRole
    private let weight: CGFloat?

    init(_ role: TextRole, weight: CGFloat?) {
        self.role = role
        self.weight = weight
        _size = ScaledMetric(wrappedValue: role.size, relativeTo: role.scalesWith)
    }

    func body(content: Content) -> some View {
        content
            .font(Typeface.fixed(size, weight: weight ?? role.weight))
            .tracking(role.tracking)
            .lineSpacing(role.leading)
    }
}

extension View {
    func type(_ role: TextRole, weight: CGFloat? = nil) -> some View { modifier(RoleModifier(role, weight: weight)) }
}

/// "7 h 40", with a small h.
struct DurationText: View {
    let minutes: Double
    var role = TextRole.value
    var weight: CGFloat?
    @ScaledMetric private var scale = 1.0

    init(_ minutes: Double, role: TextRole = .value, weight: CGFloat? = nil) {
        self.minutes = minutes
        self.role = role
        self.weight = weight
        _scale = ScaledMetric(wrappedValue: 1, relativeTo: role.scalesWith)
    }

    var body: some View {
        let total = Int(minutes.rounded())
        let unit = Typeface.fixed(role.size * scale * (role == .display ? 0.42 : 0.56), weight: weight ?? role.weight)
        Group {
            if total < 60 {
                Text("\(total)") + Text(" min").font(unit)
            } else {
                Text("\(total / 60)") + Text(" h  ").font(unit) + Text(String(format: "%02d", total % 60))
            }
        }
        .type(role, weight: weight)
        .accessibilityLabel(total < 60 ? "\(total) minutes" : "\(total / 60) hours \(total % 60) minutes")
    }
}
