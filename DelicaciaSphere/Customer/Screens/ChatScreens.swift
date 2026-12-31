//
//  ChatScreens.swift
//  DelicaciaSphere
//

import SwiftUI

struct ChatTab: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    let isShown: Bool
    @State private var threads: [ChatThread]?

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                ScreenTitle("Chats")
                if session.isSignedIn {
                    Loader(key: [isShown, AnyHashable(session.user?.id)] as [AnyHashable], value: $threads, load: load) { threads in
                        ForEach(threads) { thread in
                            Button { nav.push(.chat(id: thread.id, title: thread.title)) } label: { row(thread) }.buttonStyle(PressableStyle())
                        }
                        Text("Chats with the shop and driver appear here while an order is running.").font(Theme.font(.footnote)).foregroundStyle(Theme.muted)
                    }
                } else { SignInPrompt(message: "Chat with shops, drivers and our support team.") }
            }
            .padding(16).readableWidth()
        }
        .refreshable { threads = (try? await load()) ?? threads }
    }

    private func row(_ thread: ChatThread) -> some View {
        HStack(spacing: 12) {
            Image(systemName: thread.kind == "driver" ? "scooter" : thread.kind == "shop" ? "storefront" : "headphones")
                .font(.system(size: 18, weight: .medium)).foregroundStyle(.tint).frame(width: 46, height: 46).background(.tint.opacity(0.10), in: .circle)
            VStack(alignment: .leading) {
                Text(thread.title).font(Theme.font(.headline))
                Text(thread.lastMessage ?? (thread.kind == "driver" ? "Your driver" : thread.kind == "shop" ? "The shop" : "We are here to help"))
                    .font(Theme.font(.footnote)).foregroundStyle(Theme.muted).lineLimit(1)
            }
            Spacer()
            VStack(alignment: .trailing, spacing: 4) {
                if let at = thread.lastMessageAt { Text(Show.when(at)).font(Theme.font(.caption2)).foregroundStyle(Theme.muted) }
                if let unread = thread.unread, unread > 0 { Badge(count: unread) }
            }
            Image(systemName: "chevron.right").font(.system(size: 13, weight: .semibold)).foregroundStyle(Theme.muted)
        }
        .card().contentShape(.rect)
    }

    private func load() async throws -> [ChatThread] {
        let api = session.api
        do {
            let all: ListAnswer<ChatThread> = try await api.get("chats")
            await session.refreshUnread()
            return all.data
        } catch let error as APIError where error.isMissing {}
        // A server without the list: the running orders are asked for theirs.
        let support: SupportAnswer = try await api.get("support")
        let orders: PagedAnswer<Order> = try await api.get("orders")
        let running = orders.data.filter(\.isRunning).prefix(5)
        let chats = await withTaskGroup(of: [ChatThread].self) { group in
            for order in running { group.addTask { ((try? await api.get("orders/\(order.orderNumber)")) as OrderAnswer?)?.chats ?? [] } }
            return await group.reduce(into: []) { $0 += $1 }
        }
        await session.refreshUnread()
        let unique = Dictionary(chats.map { ($0.id, $0) }, uniquingKeysWith: { $1 }).values
        return unique.sorted { $0.id > $1.id } + [ChatThread(id: support.conversation.id, kind: nil, title: support.conversation.title, unread: nil, canWrite: true, notice: nil)]
    }
}

private struct KeptChat { let messages: [ChatMessage]; let hasOlder: Bool; let notice: String? }

struct ChatScreen: View {
    @Environment(AppSession.self) private var session
    let id: Int
    let title: String
    @State private var messages: [ChatMessage]?
    @State private var hasOlder = false
    @State private var notice: String?
    @State private var text = ""
    @State private var isBusy = false
    @State private var problem: String?

    var body: some View {
        ScrollView {
            LazyVStack(spacing: 10) {
                if hasOlder { ChipButton(title: "Earlier messages", isSoft: true) { Task { await loadOlder() } } }
                if let messages {
                    if messages.isEmpty { EmptyState(icon: "bubble.left.and.bubble.right", title: "Say hello", text: "Write a message to start.") }
                    ForEach(messages) { bubble($0) }
                } else if let problem { FormProblem(text: problem) } else { ProgressView().padding(40) }
            }
            .padding(16).readableWidth()
        }
        .defaultScrollAnchor(.bottom)
        .scrollDismissesKeyboard(.interactively)
        .safeAreaInset(edge: .bottom) { writer }
        .page(title)
        .onAppear {
            guard messages == nil, let old = session.kept["chat/\(id)"]?.value as? KeptChat else { return }
            messages = old.messages
            hasOlder = old.hasOlder
            notice = old.notice
        }
        .task { await loadNew() }
        .task { await session.live.listen("private-conversation.\(id)") { _ in Task { await loadNew() } } }
        .task {
            let seconds = session.config?.live == nil ? 8 : 45
            while !Task.isCancelled { try? await Task.sleep(for: .seconds(seconds)); if !Task.isCancelled { await loadNew() } }
        }
    }

    private func bubble(_ message: ChatMessage) -> some View {
        VStack(alignment: message.isMine ? .trailing : .leading, spacing: 3) {
            Text(message.text).font(Theme.font(14.5)).foregroundStyle(message.isMine ? .white : Theme.ink).textSelection(.enabled)
                .padding(.horizontal, 14).padding(.vertical, 9)
                .background {
                    let shape = UnevenRoundedRectangle(cornerRadii: .init(topLeading: 16, bottomLeading: message.isMine ? 16 : 3, bottomTrailing: message.isMine ? 3 : 16, topTrailing: 16))
                    if message.isMine { shape.fill(.tint) } else { shape.fill(.white).stroke(Theme.line) }
                }
            Text(Show.when(message.sentAt)).font(Theme.font(.caption2)).foregroundStyle(Theme.muted)
        }
        .frame(maxWidth: .infinity, alignment: message.isMine ? .trailing : .leading)
        .padding(message.isMine ? .leading : .trailing, 50)
    }

    @ViewBuilder private var writer: some View {
        if let notice { Text(notice).font(Theme.font(.footnote)).foregroundStyle(Theme.muted).multilineTextAlignment(.center).padding().frame(maxWidth: .infinity).background(Color.white.ignoresSafeArea()) } else {
            HStack {
                TextField("Write message here", text: $text, axis: .vertical).lineLimit(1...4).font(Theme.font(15)).padding(.leading, 18)
                Button { send() } label: {
                    Image(systemName: "paperplane.fill").foregroundStyle(.white).frame(width: 44, height: 44).background(.tint, in: .circle)
                }
                .buttonStyle(PressableStyle(scale: 0.9)).accessibilityLabel("Send").disabled(isBusy || isBlank).opacity(isBlank ? 0.4 : 1)
            }
            .padding(5).background(Theme.field, in: .rect(cornerRadius: 27)).padding(.horizontal, 16).padding(.vertical, 8).readableWidth().background(Color.white.ignoresSafeArea())
        }
    }

    private var isBlank: Bool { text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }

    private func loadNew() async {
        let visit = session.visit
        do {
            let last = messages?.last?.id
            let answer: MessagesAnswer = try await session.api.get("chats/\(id)/messages", last.map { ["after": "\($0)"] } ?? [:])
            if last == nil { hasOlder = answer.hasOlder }
            merge(answer.messages)
            notice = answer.notice
            session.keep("chat/\(id)", KeptChat(messages: messages ?? [], hasOlder: hasOlder, notice: notice), visit: visit)
            if last == nil || !answer.messages.isEmpty {
                try await session.api.call("PUT", "chats/\(id)/read")
                await session.refreshUnread()
            }
        } catch { if messages == nil, !(error is CancellationError) { problem = error.localizedDescription } }
    }
    private func loadOlder() async {
        guard let first = messages?.first?.id, let answer: MessagesAnswer = try? await session.api.get("chats/\(id)/messages", ["before": "\(first)"]) else { return }
        hasOlder = answer.hasOlder
        merge(answer.messages)
    }
    private func merge(_ new: [ChatMessage]) {
        var all = Dictionary((messages ?? []).map { ($0.id, $0) }, uniquingKeysWith: { $1 })
        new.forEach { all[$0.id] = $0 }
        messages = all.values.sorted { $0.id < $1.id }
    }
    private func send() {
        let message = String(text.trimmingCharacters(in: .whitespacesAndNewlines).prefix(1000))
        isBusy = true
        Task {
            do { try await session.api.call("POST", "chats/\(id)/messages", ["message": message]); text = ""; await loadNew() } catch { session.show(error) }
            isBusy = false
        }
    }
}
