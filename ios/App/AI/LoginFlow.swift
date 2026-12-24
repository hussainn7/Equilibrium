import AuthenticationServices
import UIKit

/// Signs in with providers that send the browser back to 127.0.0.1: opens a port, shows
/// the sign-in sheet, waits for the code and closes both.
@MainActor
final class LoginFlow: NSObject, ASWebAuthenticationPresentationContextProviding {
    /// Registered in Info.plist. It only closes the sheet and carries no data.
    private static let scheme = "equilibrium"
    private var sheet: ASWebAuthenticationSession?

    /// - Parameter page: builds the provider's URL from the redirect address.
    /// - Returns: the redirect address, which the token request has to repeat, and the callback.
    func run(_ page: (String) -> URL) async throws -> (redirect: String, callback: URLComponents) {
        let receiver = try LoopbackReceiver(returnURL: "\(Self.scheme)://signed-in")
        defer { receiver.stop(); sheet = nil }

        let (callbacks, sink) = AsyncStream<URLComponents>.makeStream()
        let redirect = try await receiver.start { sink.yield($0); sink.finish() }
        let session = ASWebAuthenticationSession(url: page(redirect), callbackURLScheme: Self.scheme) { _, _ in
            // Closed by our redirect or by the person. After a cancel the stream is empty.
            sink.finish()
        }
        session.presentationContextProvider = self
        sheet = session
        guard session.start() else { throw LoginError.badReply }
        for await callback in callbacks {
            // Give the browser a moment to follow the redirect that closes the sheet.
            try? await Task.sleep(for: .milliseconds(400))
            session.cancel()
            return (redirect, callback)
        }
        throw LoginError.cancelled
    }

    func presentationAnchor(for session: ASWebAuthenticationSession) -> ASPresentationAnchor {
        let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        return scenes.flatMap(\.windows).first(where: \.isKeyWindow) ?? ASPresentationAnchor()
    }
}
