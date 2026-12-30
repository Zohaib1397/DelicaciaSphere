//
//  LiveUpdates.swift
//  DelicaciaSphere
//
//  A small Pusher-protocol client. Events only say that something changed;
//  whoever listens loads it again from the API.
//

import Foundation

@MainActor
final class LiveUpdates {
    typealias Handler = (_ event: String) -> Void

    private let api: API
    private var config: AppConfig.Live?
    private var socket: URLSessionWebSocketTask?
    private var socketId: String?
    private var handlers: [String: [UUID: Handler]] = [:]
    private var loop: Task<Void, Never>?

    init(api: API) { self.api = api }

    func start(_ config: AppConfig.Live?) {
        stop()
        guard let config, api.token != nil else { return }
        self.config = config
        loop = Task { [weak self] in
            var wait = 1.0
            while !Task.isCancelled {
                let began = Date()
                await self?.run()
                if Date().timeIntervalSince(began) > 30 { wait = 1 }
                try? await Task.sleep(for: .seconds(wait))
                wait = min(wait * 2, 60)
            }
        }
    }

    func stop() {
        loop?.cancel()
        loop = nil
        socket?.cancel(with: .goingAway, reason: nil)
        socket = nil
        socketId = nil
    }

    /// Listens until the surrounding task is cancelled, for use in `.task`.
    func listen(_ channel: String, _ handler: @escaping Handler) async {
        let id = UUID()
        let isNew = handlers[channel] == nil
        handlers[channel, default: [:]][id] = handler
        if isNew { await subscribe(channel) }
        while !Task.isCancelled { try? await Task.sleep(for: .seconds(3600)) }
        handlers[channel]?[id] = nil
        if handlers[channel]?.isEmpty == true {
            handlers[channel] = nil
            send(["event": "pusher:unsubscribe", "data": ["channel": channel]])
        }
    }

    private func run() async {
        guard let config else { return }
        let scheme = config.useTls ? "wss" : "ws"
        guard let url = URL(string: "\(scheme)://\(config.host):\(config.port)/app/\(config.key)?protocol=7&client=swift&version=1.0") else { return }
        let socket = URLSession.shared.webSocketTask(with: url)
        self.socket = socket
        socket.resume()
        while !Task.isCancelled {
            guard let message = try? await socket.receive() else { break }
            if case .string(let text) = message { await receive(text) }
        }
        socketId = nil
    }

    private func receive(_ text: String) async {
        guard let json = try? JSONSerialization.jsonObject(with: Data(text.utf8)) as? [String: Any],
              let event = json["event"] as? String else { return }
        switch event {
        case "pusher:connection_established":
            guard let data = json["data"] as? String,
                  let inner = try? JSONSerialization.jsonObject(with: Data(data.utf8)) as? [String: Any] else { return }
            socketId = inner["socket_id"] as? String
            for channel in handlers.keys { await subscribe(channel) }
        case "pusher:ping":
            send(["event": "pusher:pong", "data": [String: String]()])
        default:
            guard !event.hasPrefix("pusher"), let channel = json["channel"] as? String else { return }
            handlers[channel]?.values.forEach { $0(event) }
        }
    }

    private func subscribe(_ channel: String) async {
        struct Auth: Decodable { let auth: String }
        guard let socketId else { return }
        guard let auth: Auth = try? await api.post("broadcasting/auth", ["socket_id": socketId, "channel_name": channel]),
              handlers[channel] != nil, self.socketId == socketId else { return }
        send(["event": "pusher:subscribe", "data": ["channel": channel, "auth": auth.auth]])
    }

    private func send(_ message: [String: Any]) {
        guard let data = try? JSONSerialization.data(withJSONObject: message), let text = String(data: data, encoding: .utf8) else { return }
        socket?.send(.string(text)) { _ in }
    }
}
