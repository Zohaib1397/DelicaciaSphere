//
//  Banners.swift
//  DelicaciaSphere
//
//  The banners of Home and of a shop, in the three styles of the website.
//

import SwiftUI

/// The banners of a page. The next one comes after 8 seconds, but not for people who ask for less motion.
struct BannerPager: View {
    @Environment(Navigator.self) private var nav
    @Environment(\.openURL) private var openURL
    @Environment(\.accessibilityReduceMotion) private var isStill
    let banners: [Banner]
    @State private var current: Int?
    @State private var width: CGFloat = 360
    private var index: Int { banners.firstIndex { $0.id == current } ?? 0 }

    var body: some View {
        // Pictures alone keep their own flat shape. Next to words every banner gets the same height.
        let height = banners.allSatisfy { $0.style == "picture" } ? width * 5 / 16 : 184
        VStack(spacing: 10) {
            ScrollView(.horizontal) {
                HStack(spacing: 12) { ForEach(banners) { banner in BannerSlide(banner: banner, height: height, action: banner.href == nil ? nil : { open(banner) }).containerRelativeFrame(.horizontal) } }.scrollTargetLayout()
            }
            .scrollTargetBehavior(.viewAligned).scrollPosition(id: $current).scrollIndicators(.hidden)
            .onGeometryChange(for: CGFloat.self) { $0.size.width } action: { width = $0 }
            if banners.count > 1 {
                HStack(spacing: 7) {
                    ForEach(Array(banners.enumerated()), id: \.offset) { at, banner in
                        Button { withAnimation { current = banner.id } } label: { Capsule().fill(at == index ? AnyShapeStyle(.tint) : AnyShapeStyle(Theme.muted.opacity(0.3))).frame(width: at == index ? 20 : 7, height: 7).contentShape(Rectangle().inset(by: -6)) }
                            .buttonStyle(.plain).accessibilityLabel("Show \(banner.title)")
                    }
                }
                .animation(.snappy, value: index)
            }
        }
        .task(id: index) {
            guard banners.count > 1, !isStill else { return }
            try? await Task.sleep(for: .seconds(8))
            if !Task.isCancelled { withAnimation(.easeInOut(duration: 0.5)) { current = banners[(index + 1) % banners.count].id } }
        }
    }

    private func open(_ banner: Banner) {
        guard let href = banner.href else { return }
        if banner.isExternal == true { if let url = URL(string: href), url.scheme == "https" { openURL(url) }; return }
        guard let parts = URLComponents(string: href) else { return }
        let path = parts.path.split(separator: "/").map(String.init)
        guard path.count == 2 else { return }
        if path[0] == "shops" {
            if let dish = parts.queryItems?.first(where: { $0.name == "dish" })?.value.flatMap(Int.init) { nav.push(.dish(shop: path[1], id: dish)) } else { nav.push(.shop(path[1])) }
        } else if path[0] == "categories", let id = Int(path[1]) { nav.push(.category(MenuCategory(id: id, name: banner.title, imageUrl: nil))) }
    }
}

/// One banner. The form's preview draws the same thing, with the new picture before it is sent.
struct BannerSlide: View {
    @Environment(AppSession.self) private var session
    let banner: Banner
    let height: CGFloat
    var picture: Data?
    var action: (() -> Void)?
    /// How much of the shade's color covers the picture behind the words, as on the website.
    private static let shades = ["none": 0.0, "light": 0.45, "medium": 0.65, "strong": 0.85]

    private var isLight: Bool { banner.textColor != "dark" }
    private var words: Color { isLight ? .white : Theme.ink }
    private var isMirrored: Bool { banner.textAlign == "right" }
    private var isCentered: Bool { banner.textAlign == "center" }
    private var hasPicture: Bool { picture != nil || banner.bannerImageUrl != nil }

    var body: some View {
        Button { action?() } label: {
            Group {
                if banner.style == "picture" { pictureOnly } else {
                    content.frame(maxWidth: .infinity, maxHeight: .infinity).padding(18).background { if banner.style == "background" { ZStack { Theme.field; BannerPicture(banner: banner, new: picture, fills: true); shade } } else { ZStack { fill; rings } } }
                        .overlay(alignment: isMirrored ? .topLeading : .topTrailing) { sticker }
                }
            }
            .frame(maxWidth: .infinity).frame(height: height).clipShape(.rect(cornerRadius: 18)).contentShape(.rect)
        }
        .buttonStyle(PressableStyle()).disabled(action == nil).accessibilityLabel([banner.title, banner.subtitle].compactMap { $0 }.joined(separator: ", "))
    }

    private var pictureOnly: some View {
        ZStack {
            BannerPicture(banner: banner, new: picture, fills: true).scaleEffect(1.25).blur(radius: 18).opacity(0.75)
            if banner.pictureFit == "whole" { BannerPicture(banner: banner, new: picture, fills: false) } else { Color.clear.aspectRatio(16 / 5, contentMode: .fit).overlay { BannerPicture(banner: banner, new: picture, fills: true) }.clipped() }
        }
        .background(Theme.field)
    }
    private var content: some View {
        let isBeside = banner.style != "background" && hasPicture
        let beside = BannerPicture(banner: banner, new: picture, fills: false).frame(maxWidth: 130, maxHeight: 130).rotationEffect(.degrees(3)).shadow(color: .black.opacity(0.25), radius: 10, y: 6)
        return HStack(spacing: 12) {
            if isBeside, isMirrored { beside }
            VStack(alignment: isCentered ? .center : isMirrored ? .trailing : .leading, spacing: 6) {
                Text(banner.title).font(.custom("ButterChicken", size: 26, relativeTo: .title)).lineLimit(3).minimumScaleFactor(0.8)
                if let subtitle = banner.subtitle, !subtitle.isEmpty { Text(subtitle).font(Theme.font(13, .medium)).opacity(0.92).lineLimit(2) }
                if banner.href != nil { Text(banner.isExternal == true ? "Learn more" : banner.type == "promotion" ? "View more" : "Order now").font(Theme.font(12.5, .semibold)).foregroundStyle(isLight ? Theme.ink : .white).padding(.horizontal, 15).padding(.vertical, 7).background(words, in: .capsule).padding(.top, 2) }
            }
            .foregroundStyle(words).multilineTextAlignment(isCentered ? .center : isMirrored ? .trailing : .leading)
            .frame(maxWidth: .infinity, alignment: isCentered ? .center : isMirrored ? .trailing : .leading)
            if isBeside, !isMirrored { beside }
        }
    }
    /// The banner's own colors, or those of the color scheme.
    private var fill: some View {
        let from = Theme.color(banner.colorFrom), angle = from == nil ? 135 : banner.gradientAngle ?? 135
        let colors = from.map { [$0, Theme.color(banner.colorTo) ?? $0] } ?? Theme.brandGradient(session.config?.colorScheme)
        return LinearGradient(colors: colors, startPoint: angle == 90 ? .leading : angle == 180 ? .top : .topLeading, endPoint: angle == 90 ? .trailing : angle == 180 ? .bottom : .bottomTrailing)
    }
    /// Shades the side with the words, so they can be read over any picture. Centered words shade all of it.
    @ViewBuilder private var shade: some View {
        let cover = Self.shades[banner.shadeStrength ?? "medium"] ?? 0, color = Theme.color(banner.shadeColor) ?? (isLight ? .black : .white)
        if isCentered { color.opacity(cover * 0.6) } else {
            LinearGradient(stops: [.init(color: color.opacity(cover), location: 0), .init(color: color.opacity(cover * 0.6), location: 0.45), .init(color: color.opacity(0), location: 0.85)], startPoint: isMirrored ? .trailing : .leading, endPoint: isMirrored ? .leading : .trailing)
        }
    }
    /// Soft light and rings behind the picture, so a color is not one flat block.
    private var rings: some View {
        GeometryReader { space in
            let ring = isLight ? Color.white.opacity(0.15) : Theme.ink.opacity(0.10)
            ZStack {
                Circle().fill(RadialGradient(colors: [.white.opacity(0.32), .clear], center: .center, startRadius: 0, endRadius: height * 0.75)).frame(width: height * 1.5, height: height * 1.5)
                Circle().stroke(ring, lineWidth: 1.5).frame(width: height * 1.05, height: height * 1.05)
                Circle().stroke(ring, lineWidth: 1.5).frame(width: height * 1.5, height: height * 1.5)
            }
            .position(x: space.size.width * (isMirrored ? 0.26 : 0.74), y: space.size.height / 2)
        }
        .clipped().allowsHitTesting(false)
    }
    @ViewBuilder private var sticker: some View {
        if let percent = banner.discountPercent, !Show.isZero(percent), let value = Double(percent) {
            VStack(spacing: -1) { Text("\(value.formatted())%").font(Theme.font(15, .bold)); Text("OFF").font(Theme.font(9, .bold)) }
                .foregroundStyle(.white).frame(width: 52, height: 52).background(Theme.danger, in: .circle).rotationEffect(.degrees(12)).padding(12)
        }
    }
}

private struct BannerPicture: View {
    let banner: Banner
    let new: Data?
    let fills: Bool
    @State private var loaded: UIImage?
    var body: some View {
        let url = Show.image(banner.bannerImageUrl, width: 1200)
        Color.clear.overlay {
            if let image = new.flatMap(UIImage.init) ?? loaded ?? PictureStore.shared.saved(url) { if fills { Image(uiImage: image).resizable().scaledToFill() } else { Image(uiImage: image).resizable().scaledToFit() } }
        }
        .clipped().allowsHitTesting(false)
        .task(id: url) { if new == nil, let url { loaded = await PictureStore.shared.load(url) } }
    }
}
