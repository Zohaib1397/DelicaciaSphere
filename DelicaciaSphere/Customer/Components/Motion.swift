//
//  Motion.swift
//  DelicaciaSphere
//
//  Plays our Lottie drawings from art/animations.py.
//

import Lottie
import SwiftUI

/// One drawing, in the color scheme's color. It stands still when the phone asks for less motion.
struct Motion: View {
    @Environment(AppSession.self) private var session
    @Environment(\.accessibilityReduceMotion) private var isStill
    let name: String
    var once = false

    var body: some View {
        LottieView(animation: .named(name))
            .playbackMode(isStill ? .paused(at: .progress(once ? 1 : 0)) : .playing(.fromProgress(0, toProgress: 1, loopMode: once ? .playOnce : .loop)))
            .valueProvider(ColorValueProvider(UIColor(session.accent).lottieColorValue), for: AnimationKeypath(keypath: "**.accent.**.Color"))
            .resizable()
            .id(session.config?.colorScheme)
            .accessibilityHidden(true)
    }

    /// The moving drawing for a symbol of an empty page, when there is one.
    static func symbol(_ icon: String) -> String? {
        ["takeoutbag.and.cup.and.straw": "orders", "wifi.exclamationmark": "offline", "bubble.left.and.bubble.right": "chat", "storefront": "shop", "magnifyingglass": "search",
         "star": "star", "map": "pin", "heart": "heart", "bell": "bell", "questionmark.bubble": "question"][icon]
    }
    /// What is happening to an order now.
    static func status(_ status: String) -> String? {
        ["placed": "orders", "accepted": "cooking", "preparing": "cooking", "ready": "orders", "picked_up": "riding"][status]
    }
}

extension View {
    /// A small jump whenever the value changes.
    func bounce(on value: some Equatable) -> some View {
        keyframeAnimator(initialValue: 1.0, trigger: value) { view, scale in view.scaleEffect(scale) } keyframes: { _ in
            CubicKeyframe(0.75, duration: 0.09)
            SpringKeyframe(1, duration: 0.45, spring: .bouncy)
        }
    }
}
