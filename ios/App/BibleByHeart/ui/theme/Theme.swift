import Core
/// The look of the app: the palette of its appearance plus the helpers that turn the theme's
/// values into colors, fonts, text and layers. Every screen asks it; no screen holds a color,
/// size or radius of its own. Sizes are in points, which iOS already scales for the screen.
import UIKit

@MainActor
struct Theme {
    let palette: Palette
    let isDark: Bool
    let scriptureSize: ScriptureSize
    /// The interface language's locale, which sets how text is put in capitals.
    let locale: Locale

    /// The theme for `traits` in `appearance`.
    static func of(
        traits: UITraitCollection,
        appearance: Appearance = .system,
        scriptureSize: ScriptureSize = .medium,
        locale: Locale
    ) -> Theme {
        let dark = appearance.isDark(systemIsDark: traits.userInterfaceStyle == .dark)
        return Theme(palette: .of(isDark: dark, SeasonDay.get()), isDark: dark, scriptureSize: scriptureSize, locale: locale)
    }

    /// The UIKit color of an ARGB number from the palette.
    func color(_ argb: UInt32) -> UIColor {
        UIColor(
            red: CGFloat((argb >> 16) & 0xFF) / 255,
            green: CGFloat((argb >> 8) & 0xFF) / 255,
            blue: CGFloat(argb & 0xFF) / 255,
            alpha: CGFloat(argb >> 24) / 255
        )
    }

    /// `style`'s font at the person's text size, grown further with the phone's text size, as
    /// Android's sp sizes do. Every text is sized through here.
    func font(_ style: TextStyle) -> UIFont {
        let weight: UIFont.Weight =
            switch style.font {
            case .sans: .regular
            case .sansMedium: .medium
            case .sansBold: .bold
            }
        let base = UIFont.systemFont(ofSize: CGFloat(style.size(at: scriptureSize)), weight: weight)
        return UIFontMetrics.default.scaledFont(for: base)
    }

    /// `text` set in `style`: its font, case, spacing and color. Labels and buttons show text
    /// through here, since UIKit has no all-caps or letter-spacing setting of its own.
    func text(_ text: String, _ style: TextStyle, color: UInt32? = nil, alignment: NSTextAlignment = .natural) -> NSAttributedString {
        let font = self.font(style)
        let paragraph = NSMutableParagraphStyle()
        paragraph.lineHeightMultiple = CGFloat(style.lineSpacing)
        paragraph.alignment = alignment
        return NSAttributedString(
            string: style.allCaps ? text.uppercased(with: locale) : text,
            attributes: [
                .font: font,
                .kern: CGFloat(style.letterSpacing) * font.pointSize,
                .paragraphStyle: paragraph,
                .foregroundColor: self.color(color ?? palette.text),
            ]
        )
    }

    /// Sets `label` to show `text` in `style`, following the phone's text size as it changes. The
    /// label keeps its alignment, which new attributed text would otherwise reset.
    func style(_ label: UILabel, _ text: String, _ style: TextStyle, color: UInt32? = nil) {
        label.adjustsFontForContentSizeCategory = true
        label.attributedText = self.text(text, style, color: color, alignment: label.textAlignment)
    }

    /// Rounds `layer` to corners of `radius` and fills it with `color`.
    func rounded(_ layer: CALayer, color: UInt32, radius: Float) {
        layer.backgroundColor = self.color(color).cgColor
        layer.cornerRadius = CGFloat(radius)
        layer.cornerCurve = .continuous
    }

    /// A top-to-bottom gradient layer, the accent one unless given, with corners of `radius`.
    func gradient(radius: Float = 0, top: UInt32? = nil, bottom: UInt32? = nil) -> CAGradientLayer {
        let layer = CAGradientLayer()
        layer.colors = [color(top ?? palette.gradientTop).cgColor, color(bottom ?? palette.gradientBottom).cgColor]
        layer.startPoint = CGPoint(x: 0.5, y: 0)
        layer.endPoint = CGPoint(x: 0.5, y: 1)
        layer.cornerRadius = CGFloat(radius)
        layer.cornerCurve = .continuous
        return layer
    }

    /// A gradient ring of the outline width around a surface-colored inside: the gradient layer
    /// with the inside as its sublayer. The owner sets both frames, the inside inset by
    /// `Metrics.outline` on every side.
    func gradientOutline(radius: Float) -> (ring: CAGradientLayer, inside: CALayer) {
        let ring = gradient(radius: radius)
        let inside = CALayer()
        rounded(inside, color: palette.surface, radius: radius - Metrics.outline)
        ring.addSublayer(inside)
        return (ring, inside)
    }
}
