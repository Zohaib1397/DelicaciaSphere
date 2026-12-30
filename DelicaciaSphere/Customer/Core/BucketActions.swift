//
//  BucketActions.swift
//  DelicaciaSphere
//

import SwiftUI

/// A bucket holds one shop. This waits for the customer to say whether to start a new one.
struct PendingAdd: Identifiable {
    let id = UUID()
    let message: String
    let path: String
    let body: [String: Any]
    let done: () -> Void
}

extension AppSession {
    /// Adds a dish or drink. When the bucket has another shop's items, asks first.
    func add(_ path: String, _ body: [String: Any], done: @escaping () -> Void = {}) async {
        do {
            let answer: BucketAnswer = try await api.post(path, body)
            bucket = answer.bucket
            pendingAdd = nil
            done()
        } catch let error as APIError where error.isDifferentShop {
            pendingAdd = PendingAdd(message: error.localizedDescription, path: path, body: body, done: done)
        } catch { show(error) }
    }

    func changeBucket(_ work: (API) async throws -> BucketAnswer) async {
        do { bucket = try await work(api).bucket } catch {
            show(error)
            await refreshBucket()
        }
    }
}

struct BucketConflict: ViewModifier {
    @Environment(AppSession.self) private var session
    func body(content: Content) -> some View {
        @Bindable var session = session
        content.alert("Start a new bucket?", isPresented: Binding(get: { session.pendingAdd != nil }, set: { if !$0 { session.pendingAdd = nil } }),
                      presenting: session.pendingAdd) { pending in
            Button("Start new", role: .destructive) {
                var body = pending.body
                body["start_new"] = true
                Task { await session.add(pending.path, body, done: pending.done) }
            }
            Button("Keep my bucket", role: .cancel) {}
        } message: { Text($0.message) }
    }
}
