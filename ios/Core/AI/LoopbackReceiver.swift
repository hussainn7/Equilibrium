import Foundation
import Network

/// Receives one OAuth redirect on 127.0.0.1, then sends the browser to a URL scheme
/// of the app so the sign-in sheet closes by itself. The code never enters that URL.
public final class LoopbackReceiver: @unchecked Sendable {
    public enum Failure: Error { case couldNotListen }

    public static let path = "/auth/callback"
    private let queue = DispatchQueue(label: "oauth.loopback")
    private let listener: NWListener
    private let returnURL: String
    private var handler: ((URLComponents) -> Void)?
    private var opened: CheckedContinuation<UInt16, Error>?

    public init(returnURL: String) throws {
        let parameters = NWParameters.tcp
        // Reachable from this device only.
        parameters.requiredLocalEndpoint = .hostPort(host: "127.0.0.1", port: .any)
        listener = try NWListener(using: parameters)
        self.returnURL = returnURL
    }

    /// Returns the redirect URI once the port is open.
    public func start(onCallback: @escaping @Sendable (URLComponents) -> Void) async throws -> String {
        handler = onCallback
        listener.newConnectionHandler = { [weak self] in self?.accept($0) }
        listener.stateUpdateHandler = { [weak self] state in
            guard let self else { return }
            switch state {
            case .ready: self.opened?.resume(returning: self.listener.port?.rawValue ?? 0)
            case .failed, .cancelled: self.opened?.resume(throwing: Failure.couldNotListen)
            default: return
            }
            self.opened = nil
        }
        let port: UInt16 = try await withCheckedThrowingContinuation { continuation in
            opened = continuation
            listener.start(queue: queue)
        }
        return "http://127.0.0.1:\(port)\(Self.path)"
    }

    public func stop() { listener.cancel() }

    private func accept(_ connection: NWConnection) {
        connection.start(queue: queue)
        connection.receive(minimumIncompleteLength: 1, maximumLength: 16_384) { [weak self] data, _, _, _ in
            guard let self, let data, let line = String(decoding: data, as: UTF8.self).split(separator: "\r\n").first else {
                return connection.cancel()
            }
            let target = line.split(separator: " ").dropFirst().first.map(String.init) ?? ""
            guard line.hasPrefix("GET "), let url = URLComponents(string: target), url.path == Self.path else {
                return self.reply("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n", on: connection)
            }
            self.handler?(url)
            self.handler = nil
            self.reply("HTTP/1.1 302 Found\r\nLocation: \(self.returnURL)\r\nCache-Control: no-store\r\nContent-Length: 0\r\nConnection: close\r\n\r\n", on: connection)
        }
    }

    private func reply(_ text: String, on connection: NWConnection) {
        connection.send(content: Data(text.utf8), completion: .contentProcessed { _ in connection.cancel() })
    }
}
