//
//  Pictures.swift
//  DelicaciaSphere
//

import SwiftUI

/// Finds the drawing for a food, drink or dish by its name. The longest matching words win.
enum Art {
    static func food(_ name: String) -> String { find(name, ArtNames.foods + ArtNames.meals) ?? "meal_plate" }
    static func meal(_ name: String) -> String { find(name, ArtNames.meals + ArtNames.foods) ?? "meal_plate" }
    /// The volume matters: a small cola is a can and a large one a big bottle.
    static func drink(_ name: String, volume: String?) -> String? {
        find(name, ArtNames.brands) ?? find([name, volume].compactMap { $0 }.joined(separator: " "), ArtNames.drinks)
    }
    private static func find(_ name: String, _ table: [(word: String, picture: String)]) -> String? {
        let name = name.lowercased()
        return table.reduce(nil as (word: String, picture: String)?) { best, item in
            name.contains(item.word) && item.word.count > (best?.word.count ?? 0) ? item : best
        }?.picture
    }
}

/// Keeps pictures in memory, so they do not blink when a list scrolls back.
@MainActor
final class PictureStore {
    static let shared = PictureStore()
    private let cache = NSCache<NSURL, UIImage>()
    private init() { cache.totalCostLimit = 80_000_000 }

    func saved(_ url: URL?) -> UIImage? { url.flatMap { cache.object(forKey: $0 as NSURL) } }
    func load(_ url: URL) async -> UIImage? {
        if let image = saved(url) { return image }
        guard let (data, response) = try? await URLSession.shared.data(from: url), (response as? HTTPURLResponse)?.statusCode == 200,
              let image = await UIImage(data: data)?.byPreparingForDisplay() else { return nil }
        cache.setObject(image, forKey: url as NSURL, cost: Int(image.size.width * image.size.height * 4))
        return image
    }
}

/// A photo that fills its frame. While it loads there is a soft tile; without one, the drawing that fits the name.
struct RemoteImage: View {
    let url: String?
    var width = 400
    var name = ""
    @State private var image: UIImage?
    @State private var hasFailed = false

    var body: some View {
        let address = Show.image(url, width: width)
        Theme.tile
            .overlay {
                if let image = image ?? PictureStore.shared.saved(address) { Image(uiImage: image).resizable().scaledToFill().transition(.opacity) }
                else if address == nil || hasFailed { Image(Art.meal(name)).resizable().scaledToFit().padding(8) }
            }
            .clipped()
            .contentShape(.rect)
            .task(id: address) {
                guard let address, PictureStore.shared.saved(address) == nil else { return }
                let loaded = await PictureStore.shared.load(address)
                guard !Task.isCancelled else { return }
                withAnimation(.easeOut(duration: 0.2)) { image = loaded; hasFailed = loaded == nil }
            }
            .accessibilityHidden(true)
    }
}

/// A dish photo, round as in the design.
struct DishPhoto: View {
    let url: String?
    let name: String
    let size: CGFloat
    var body: some View {
        RemoteImage(url: url, width: size > 180 ? 800 : 400, name: name).frame(width: size, height: size).clipShape(.circle)
            .overlay { Circle().stroke(.white, lineWidth: size > 100 ? 4 : 2) }
            .shadow(color: Color(hex: 0x0B1437).opacity(0.18), radius: size / 14, y: size / 28)
    }
}

/// The drawing for a drink, or the shop's own photo of one we do not know.
struct DrinkPicture: View {
    let name: String
    let volume: String?
    let url: String?
    var body: some View {
        if let picture = Art.drink(name, volume: volume) { Image(picture).resizable().scaledToFit() }
        else if url != nil { RemoteImage(url: url, name: name).clipShape(.rect(cornerRadius: 10)) }
        else { Image("drink_drink").resizable().scaledToFit() }
    }
}
