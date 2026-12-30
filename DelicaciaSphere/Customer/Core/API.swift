//
//  API.swift
//  DelicaciaSphere
//

import Foundation

struct APIError: LocalizedError {
    let status: Int
    let message: String
    var errors: [String: [String]] = [:]

    var errorDescription: String? {
        let details = errors.values.flatMap { $0 }
        return details.isEmpty ? message : details.joined(separator: "\n")
    }
    var isDifferentShop: Bool { errors["different_shop"] != nil }
    /// The server does not have this endpoint yet.
    var isMissing: Bool { status == 404 || status == 405 }
}

/// Talks to the API. Holds what every request carries: who is asking and where to deliver.
@MainActor
final class API {
    static let baseURL = URL(string: "https://staging-food.backcaps.com/api/v1")!

    var token: String?
    var guestToken: String?
    var latitude: Double?
    var longitude: Double?
    /// Called when a signed-in request is answered with 401.
    var onSignedOut: (() -> Void)?

    private let session: URLSession = {
        let c = URLSessionConfiguration.default
        c.timeoutIntervalForRequest = 25
        return URLSession(configuration: c)
    }()
    private static let decoder: JSONDecoder = {
        let d = JSONDecoder()
        d.keyDecodingStrategy = .convertFromSnakeCase
        return d
    }()

    func get<T: Decodable>(_ path: String, _ query: [String: String] = [:]) async throws -> T {
        try decode(await send("GET", path, query: query))
    }
    func post<T: Decodable>(_ path: String, _ body: [String: Any] = [:]) async throws -> T {
        try decode(await send("POST", path, body: body))
    }
    func put<T: Decodable>(_ path: String, _ body: [String: Any] = [:]) async throws -> T {
        try decode(await send("PUT", path, body: body))
    }
    func delete<T: Decodable>(_ path: String) async throws -> T {
        try decode(await send("DELETE", path))
    }
    /// Sends a picture as a form.
    func upload<T: Decodable>(_ path: String, field: String, jpeg: Data) async throws -> T {
        let boundary = "form-\(UUID().uuidString)"
        var form = Data("--\(boundary)\r\nContent-Disposition: form-data; name=\"\(field)\"; filename=\"picture.jpg\"\r\nContent-Type: image/jpeg\r\n\r\n".utf8)
        form.append(jpeg)
        form.append(Data("\r\n--\(boundary)--\r\n".utf8))
        return try decode(await send("POST", path, raw: (form, "multipart/form-data; boundary=\(boundary)")))
    }
    /// For answers without content (204) or that nobody reads.
    func call(_ method: String, _ path: String, _ body: [String: Any] = [:]) async throws {
        _ = try await send(method, path, body: body)
    }

    private func decode<T: Decodable>(_ data: Data) throws -> T {
        do { return try Self.decoder.decode(T.self, from: data) } catch {
            #if DEBUG
            print("Could not read \(T.self): \(error)")
            #endif
            throw APIError(status: 0, message: "The app could not read the answer. Please update the app or try again.")
        }
    }

    private func send(_ method: String, _ path: String, query: [String: String] = [:], body: [String: Any] = [:], raw: (data: Data, type: String)? = nil) async throws -> Data {
        #if DEBUG
        if Demo.isOn { return try Demo.answer(method, path) }
        #endif
        var url = Self.baseURL.appending(path: path)
        if !query.isEmpty { url.append(queryItems: query.map { URLQueryItem(name: $0.key, value: $0.value) }) }
        var request = URLRequest(url: url)
        request.httpMethod = method
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        let sentToken = token
        if let sentToken { request.setValue("Bearer \(sentToken)", forHTTPHeaderField: "Authorization") }
        if let guestToken { request.setValue(guestToken, forHTTPHeaderField: "X-Guest-Token") }
        if let latitude, let longitude {
            request.setValue(String(latitude), forHTTPHeaderField: "X-Deliver-Latitude")
            request.setValue(String(longitude), forHTTPHeaderField: "X-Deliver-Longitude")
        }
        if let raw {
            request.setValue(raw.type, forHTTPHeaderField: "Content-Type")
            request.httpBody = raw.data
        } else if !body.isEmpty {
            request.setValue("application/json", forHTTPHeaderField: "Content-Type")
            request.httpBody = try JSONSerialization.data(withJSONObject: body)
        }

        let data: Data, response: URLResponse
        do { (data, response) = try await session.data(for: request) } catch let error as URLError {
            if error.code == .cancelled { throw CancellationError() }
            throw APIError(status: 0, message: "No connection. Check your internet and try again.")
        }
        let status = (response as? HTTPURLResponse)?.statusCode ?? 0
        guard (200..<300).contains(status) else {
            struct Problem: Decodable { let message: String?; let errors: [String: [String]]? }
            let problem = try? JSONDecoder().decode(Problem.self, from: data)
            if status == 401, let sentToken, sentToken == token { onSignedOut?() }
            throw APIError(status: status, message: problem?.message ?? "Something went wrong. Please try again.", errors: problem?.errors ?? [:])
        }
        return data
    }
}
