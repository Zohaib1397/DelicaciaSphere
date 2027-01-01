//
//  Theme.swift
//  DelicaciaSphere
//
//  Colors are the website's tokens (resources/css/theme.css). Type, cards and motion follow the Loaders app.
//

import SwiftUI

enum Theme {
    static let ink = Color(hex: 0x111114)
    static let muted = Color(hex: 0x6B6B76)
    static let line = Color(hex: 0xE4E5EC)
    static let field = Color(hex: 0xEDEDF0)
    static let canvas = Color(hex: 0xF6F7FB)
    static let success = Color(hex: 0x1B7A3D)
    static let danger = Color(hex: 0xC62828)
    static let amber = Color(hex: 0xB86E00)
    static let star = Color(hex: 0xFBBF24)
    static let teal = Color(hex: 0x0F7F86)
    /// Behind drawings, so white foods stand out.
    static let tile = Color(hex: 0xEEF2FF)

    /// The admin's color scheme, from `GET /app-config`. All are dark enough for white text.
    static func accent(_ scheme: String?) -> Color {
        switch scheme {
        case "green": Color(hex: 0x0C6B64)
        case "orange": Color(hex: 0xB93416)
        case "purple": Color(hex: 0x8420DA)
        case "berry": Color(hex: 0xB81F7A)
        case "graphite": Color(hex: 0x3F4F7A)
        default: Color(hex: 0x4361EE)
        }
    }

    /// The website's `bg-brand-gradient`, for banners without colors of their own.
    static func brandGradient(_ scheme: String?) -> [Color] {
        let stops: [UInt32] = switch scheme {
        case "green": [0x0A7D4B, 0x0C6B64, 0x0E7490]
        case "orange": [0xC2410C, 0xB93416, 0xB8326A]
        case "purple": [0x7C3AED, 0x8420DA, 0xA821B8]
        case "berry": [0xBE185D, 0xB81F7A, 0x9D2EC4]
        case "graphite": [0x475569, 0x3F4F7A, 0x5B5A8C]
        default: [0x007AFF, 0x4361EE, 0x6D4AFF]
        }
        return stops.map { Color(hex: UInt32($0)) }
    }
    /// "#c2410c", as the server writes a color.
    static func color(_ text: String?) -> Color? {
        guard let text, text.count == 7, text.hasPrefix("#"), let value = UInt32(text.dropFirst(), radix: 16) else { return nil }
        return Color(hex: UInt32(value))
    }
    /// The website's ready-made gradients for banners.
    static let bannerPresets: [(name: String, from: String, to: String, text: String)] = [
        ("Sunset", "#c2410c", "#9f1239", "light"), ("Berry", "#be185d", "#6d28d9", "light"), ("Ocean", "#0369a1", "#1e3a8a", "light"), ("Forest", "#166534", "#134e4a", "light"),
        ("Night", "#1f2937", "#0f172a", "light"), ("Mango", "#fde047", "#fb923c", "dark"), ("Peach", "#ffedd5", "#fda4af", "dark"), ("Mint", "#d1fae5", "#7dd3fc", "dark"),
    ]

    static func font(_ size: CGFloat, _ weight: Font.Weight = .regular) -> Font {
        .custom(name(weight), size: size, relativeTo: size >= 24 ? .title : size >= 16 ? .headline : size >= 13 ? .subheadline : .caption)
    }
    static func font(_ style: Font.TextStyle, _ weight: Font.Weight? = nil) -> Font {
        let (size, usual): (CGFloat, Font.Weight) = switch style {
        case .largeTitle, .title: (26, .bold)
        case .title2: (21, .semibold)
        case .title3: (18, .semibold)
        case .headline: (15.5, .semibold)
        case .body: (15, .regular)
        case .subheadline: (14, .regular)
        case .footnote: (12.5, .regular)
        case .caption: (11.5, .regular)
        case .caption2: (10.5, .regular)
        default: (14, .regular)
        }
        return .custom(name(weight ?? usual), size: size, relativeTo: style)
    }
    static func title(_ size: CGFloat = 26) -> Font { .custom("PlusJakartaSans-Bold", size: size, relativeTo: .title) }

    private static func name(_ weight: Font.Weight) -> String {
        switch weight {
        case .medium: "Poppins-Medium"
        case .semibold, .bold, .heavy, .black: "Poppins-SemiBold"
        default: "Poppins-Regular"
        }
    }
}

extension Color {
    init(hex: UInt32) { self.init(red: Double(hex >> 16 & 0xFF) / 255, green: Double(hex >> 8 & 0xFF) / 255, blue: Double(hex & 0xFF) / 255) }
}

/// Springy press feedback for buttons and cards.
struct PressableStyle: ButtonStyle {
    var scale: CGFloat = 0.97
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? scale : 1)
            .brightness(configuration.isPressed ? -0.03 : 0)
            .animation(.spring(response: 0.28, dampingFraction: 0.6), value: configuration.isPressed)
    }
}

/// Fades content in once, a little later for each following item.
private struct AppearIn: ViewModifier {
    let index: Int
    @State private var isShown = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    func body(content: Content) -> some View {
        content.opacity(isShown ? 1 : 0).offset(y: isShown || reduceMotion ? 0 : 14)
            .onAppear { withAnimation(.spring(response: 0.5, dampingFraction: 0.85).delay(min(Double(index) * 0.04, 0.3))) { isShown = true } }
    }
}

extension View {
    func appearIn(_ index: Int = 0) -> some View { modifier(AppearIn(index: index)) }

    /// White, with a hairline border and a soft shadow.
    func card(_ radius: CGFloat = 16, padding: CGFloat = 14) -> some View {
        self.padding(padding).frame(maxWidth: .infinity, alignment: .leading).cardBackground(radius)
    }
    func cardBackground(_ radius: CGFloat = 16) -> some View {
        background(.white, in: .rect(cornerRadius: radius))
            .overlay { RoundedRectangle(cornerRadius: radius).stroke(Theme.line, lineWidth: 0.8).allowsHitTesting(false) }
            .shadow(color: Color(hex: 0x0B1437).opacity(0.05), radius: 8, y: 3)
    }
    /// A readable column on wide screens.
    func readableWidth(_ width: CGFloat = 640) -> some View { frame(maxWidth: width).frame(maxWidth: .infinity) }
}

// MARK: Pages

/// Every pushed page: a round back button, the title and one line of context.
extension EnvironmentValues {
    /// What the back button does instead of leaving, on a page with unsaved changes.
    @Entry var leave: (() -> Void)?
}

struct PageHeader<Trailing: View>: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.leave) private var leave
    let title: String
    var subtitle: String?
    var isSheet = false
    @ViewBuilder var trailing: Trailing
    var body: some View {
        HStack(spacing: 12) {
            CircleButton(label: isSheet ? "Close" : "Back", icon: isSheet ? "xmark" : "chevron.left") { if let leave { leave() } else { dismiss() } }
            VStack(alignment: .leading, spacing: 0) {
                Text(title).font(Theme.title(20)).lineLimit(1).minimumScaleFactor(0.75).accessibilityAddTraits(.isHeader)
                if let subtitle { Text(subtitle).font(Theme.font(.caption)).foregroundStyle(Theme.muted).lineLimit(1) }
            }
            Spacer(minLength: 0)
            trailing
        }
        .foregroundStyle(Theme.ink)
        .padding(.horizontal, 16).padding(.vertical, 10)
        .frame(maxWidth: .infinity)
        .background(Theme.canvas.ignoresSafeArea())
    }
}

extension View {
    func page(_ title: String, _ subtitle: String? = nil, isSheet: Bool = false) -> some View { page(title, subtitle, isSheet: isSheet) { EmptyView() } }
    func page<T: View>(_ title: String, _ subtitle: String? = nil, isSheet: Bool = false, @ViewBuilder trailing: () -> T) -> some View {
        frame(maxWidth: .infinity, maxHeight: .infinity)
            .safeAreaInset(edge: .top, spacing: 0) { PageHeader(title: title, subtitle: subtitle, isSheet: isSheet, trailing: trailing) }
            .background(Theme.canvas.ignoresSafeArea())
            .toolbar(.hidden, for: .navigationBar)
    }
    /// The main action at the foot of a page, white to the edge of the screen.
    func bottomBar<B: View>(@ViewBuilder _ bar: () -> B) -> some View {
        safeAreaInset(edge: .bottom, spacing: 0) {
            VStack(spacing: 10, content: bar).padding(.horizontal, 16).padding(.top, 12).padding(.bottom, 8).readableWidth()
                .background { Color.white.shadow(color: .black.opacity(0.06), radius: 10, y: -3).ignoresSafeArea() }
        }
    }
}

/// Hiding the system bar would switch off the swipe back.
extension UINavigationController: @retroactive UIGestureRecognizerDelegate {
    override open func viewDidLoad() {
        super.viewDidLoad()
        interactivePopGestureRecognizer?.delegate = self
    }
    public func gestureRecognizerShouldBegin(_ gestureRecognizer: UIGestureRecognizer) -> Bool { !SwipeBack.isBlocked && viewControllers.count > 1 }
}

/// Swiping back would skip the question about unsaved changes.
@MainActor
enum SwipeBack {
    static var isBlocked = false
}

extension View {
    func blocksSwipeBack(_ blocks: Bool) -> some View { onChange(of: blocks, initial: true) { _, new in SwipeBack.isBlocked = new }.onDisappear { SwipeBack.isBlocked = false } }
}
