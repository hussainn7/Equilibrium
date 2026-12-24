import SwiftUI
import UIKit

/// The colours of the instrument. Yellow is always a range, blue is always you, and
/// nothing changes colour between a good day and a bad one.
enum Palette {
    // Surface
    static let enamel = Color(light: 0xDCE3DC, dark: 0x22302C)
    static let lit = Color(light: 0xEDF1EC, dark: 0x2C3C37)
    static let recess = Color(light: 0xC6CFC7, dark: 0x18231F)
    static let recess2 = Color(light: 0xD3DBD4, dark: 0x1D2926)
    /// Engraved rule: one point dark over one point light.
    static let line = Color(light: 0xB3BFB6, dark: 0x3E4F48)
    static let lineHighlight = Color(light: 0xF1F5F0, dark: 0x15201C)

    // Words and marks
    static let ink = Color(light: 0x14201B, dark: 0xEAF0E8)
    static let ink2 = Color(light: 0x46544C, dark: 0xA9B8AF)
    /// Graphics only, too light for text.
    static let tick = Color(light: 0x6F7D75, dark: 0x7F9087)

    // You, measured
    static let steel = Color(light: 0x2A3D8F, dark: 0xB3C0F7)
    /// Graphics only.
    static let steel2 = Color(light: 0x6476BE, dark: 0x7C8DD6)

    // A range
    static let spirit = Color(light: 0xE3DB38, dark: 0xD9D13A)
    static let spiritEdge = Color(light: 0x857C05, dark: 0xD9D13A)
    static let band = Color(light: 0xE3E2A0, dark: 0x445B45)
    static let off = Color(light: 0xEDEDAB, dark: 0x314B44)

    // The vial
    static let liquid: [Gradient.Stop] = [
        .init(color: Color(light: 0xB4AA0E, dark: 0x8D850E), location: 0),
        .init(color: Color(light: 0xE2DB2C, dark: 0xCFC72A), location: 0.09),
        .init(color: Color(light: 0xF1EC55, dark: 0xEBE450), location: 0.46),
        .init(color: Color(light: 0xE6DF34, dark: 0xD2CA2C), location: 0.88),
        .init(color: Color(light: 0xB2A70F, dark: 0x857D0C), location: 1),
    ]
    static let veil = Color(light: 0xEFF4EC, 0.62, dark: 0x18363F, 0.88)
    static let glass = Color(light: 0xFFFFFF, 0.55, dark: 0xDDE9DF, 0.10)
    static let glassLine = Color(light: 0x7F8B80, 0.55, dark: 0xC6D4CA, 0.30)
    static let emptyGlass = Color(light: 0xFFFFFF, 0.17, dark: 0xDDE9DF, 0.03)
    static let rim = Color(light: 0x3F3D08, dark: 0x0D1512)
    static let air = Color(light: 0xFFFFFA, dark: 0xFBFBE2)
    static let airTop = Color(light: 0xFFFFFA, 0.30, dark: 0xFBFBE2, 0.86)
    static let airMiddle = Color(light: 0xFFFFFA, 0.78, dark: 0xFBFBE2, 0.96)
    static let airBottom = Color(light: 0xFFFFFA, 0.95, dark: 0xFBFBE2, 1)
    static let caustic = Color(light: 0xFFFFF2, 0.95, dark: 0xFFFDD0, 0.55)
    static let mark = Color(light: 0x14201B, dark: 0x0D1512)
    static let shade = Color(light: 0x14201B, dark: 0x07100C)
    static let contact = Color(light: 0x14201B, 0.20, dark: 0x07100C, 0.45)
    static let endShade = Color(light: 0x14201B, 0.13, dark: 0x07100C, 0.30)
    static let bubbleShade = Color(light: 0x7A7206, 0.30, dark: 0x2E2B02, 0.55)
    static let shine = Color(light: 0xFFFFFF, 0.95, dark: 0xFFFFFF, 0.62)
}

extension Color {
    init(light: UInt32, _ lightAlpha: Double = 1, dark: UInt32, _ darkAlpha: Double = 1) {
        self.init(uiColor: UIColor { traits in
            traits.userInterfaceStyle == .dark ? UIColor(hex: dark, alpha: darkAlpha) : UIColor(hex: light, alpha: lightAlpha)
        })
    }
}

private extension UIColor {
    convenience init(hex: UInt32, alpha: Double) {
        self.init(
            red: Double(hex >> 16 & 0xFF) / 255, green: Double(hex >> 8 & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255, alpha: alpha
        )
    }
}

/// The screen: lit at the top, enamel from 300 points down.
struct EnamelBackground: View {
    var body: some View {
        VStack(spacing: 0) {
            LinearGradient(colors: [Palette.lit, Palette.enamel], startPoint: .top, endPoint: .bottom).frame(height: 360)
            Palette.enamel
        }
        .ignoresSafeArea()
    }
}

/// Behind a pinned header: the top of the same gradient, so no edge shows below it.
struct HeaderBackground: View {
    var body: some View {
        GeometryReader { proxy in
            let height = max(proxy.size.height + proxy.safeAreaInsets.top, 1)
            LinearGradient(colors: [Palette.lit, Palette.enamel], startPoint: .top, endPoint: UnitPoint(x: 0.5, y: 360 / height))
                .ignoresSafeArea()
        }
    }
}

/// Separates sections. Use it instead of a card.
struct EngravedRule: View {
    var body: some View {
        VStack(spacing: 0) {
            Palette.line.frame(height: 1)
            Palette.lineHighlight.frame(height: 1)
        }
        .accessibilityHidden(true)
    }
}
