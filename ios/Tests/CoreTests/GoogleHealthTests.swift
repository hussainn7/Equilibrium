import XCTest
@testable import EquilibriumCore

/// Replies from a closure and remembers what was asked.
final class StubTransport: HTTPTransport, @unchecked Sendable {
    private let lock = NSLock()
    private var seen: [URLRequest] = []
    private let reply: @Sendable (URLRequest, Int) -> (Int, String)

    init(_ reply: @escaping @Sendable (URLRequest, Int) -> (Int, String)) { self.reply = reply }

    var requests: [URLRequest] { lock.withLock { seen } }

    func send(_ request: URLRequest) async throws -> (Data, HTTPURLResponse) {
        let index = lock.withLock { seen.append(request); return seen.count - 1 }
        let (code, body) = reply(request, index)
        return (Data(body.utf8), HTTPURLResponse(url: request.url!, statusCode: code, httpVersion: nil, headerFields: nil)!)
    }
}

final class GoogleHealthTests: XCTestCase {
    private func client(_ transport: HTTPTransport, tokens: @escaping GoogleHealthClient.TokenProvider = { _ in "t" }) -> GoogleHealthClient {
        GoogleHealthClient(transport: transport, sleep: { _ in }, token: tokens)
    }

    private func query(_ request: URLRequest, _ name: String) -> String? {
        URLComponents(url: request.url!, resolvingAgainstBaseURL: false)?.queryItems?.first { $0.name == name }?.value
    }

    func testDailyValuesUseTheDocumentedCall() async throws {
        let stub = StubTransport { _, _ in (200, #"{"dataPoints":[{"dailyRestingHeartRate":{"date":{"year":2026,"month":6,"day":2},"beatsPerMinute":"54"}}]}"#) }
        let values = try await client(stub).restingHeartRate(from: "2026-06-01", to: "2026-06-03")
        XCTAssertEqual(values, ["2026-06-02": 54])
        let request = stub.requests[0]
        XCTAssertEqual(request.url?.path(percentEncoded: false), "/v4/users/me/dataTypes/daily-resting-heart-rate/dataPoints:reconcile")
        XCTAssertEqual(query(request, "filter"), #"daily_resting_heart_rate.date >= "2026-06-01" AND daily_resting_heart_rate.date < "2026-06-04""#)
        XCTAssertEqual(request.value(forHTTPHeaderField: "Authorization"), "Bearer t")
    }

    func testSleepIsParsedAndPaged() async throws {
        let stub = StubTransport { _, index in
            index == 0
                ? (200, #"{"nextPageToken":"p2","dataPoints":[{"dataPointName":"a","sleep":{"type":"STAGES","interval":{"startTime":"2026-06-01T21:45:00Z","endTime":"2026-06-02T05:30:00.250Z","civilEndTime":{"date":{"year":2026,"month":6,"day":2}}},"metadata":{"mainSleep":true},"stages":[{"type":"LIGHT","startTime":"2026-06-01T21:45:00Z","endTime":"2026-06-01T23:10:00Z"},{"type":"DEEP","startTime":"2026-06-01T23:10:00Z","endTime":"2026-06-02T00:20:00Z"}],"summary":{"minutesAsleep":"457","minutesAwake":"8"}}}]}"#)
                : (200, #"{"dataPoints":[{"dataPointName":"b","sleep":{"type":"CLASSIC","interval":{"startTime":"2026-06-02T12:00:00Z","endTime":"2026-06-02T12:30:00Z","civilEndTime":{"date":{"year":2026,"month":6,"day":2}}},"summary":{"minutesAsleep":"26"}}}],"nextPageToken":""}"#)
        }
        let sleep = try await client(stub).sleep(from: "2026-06-01", to: "2026-06-02")
        let sessions = try XCTUnwrap(sleep["2026-06-02"])
        XCTAssertEqual(sessions.map(\.minutesAsleep), [457, 26])
        XCTAssertEqual(sessions.map(\.isMainSleep), [true, false])
        XCTAssertEqual(sessions[0].stageMinutes[.deep], 70)
        XCTAssertTrue(sessions[1].stages.isEmpty)
        XCTAssertEqual(stub.requests.count, 2)
        XCTAssertEqual(query(stub.requests[0], "pageSize"), "25")
        XCTAssertEqual(query(stub.requests[1], "pageToken"), "p2")
    }

    func testRefreshesOnceAndRetriesWhenBusy() async throws {
        let stub = StubTransport { request, index in
            if request.value(forHTTPHeaderField: "Authorization") == "Bearer old" { return (401, "{}") }
            return index == 1 ? (429, "{}") : (200, #"{"age":31}"#)
        }
        let age = try await client(stub, tokens: { $0 ? "new" : "old" }).age()
        XCTAssertEqual(age, 31)
        XCTAssertEqual(stub.requests.count, 3)
    }

    func testMissingScopeIsNotAFailure() async throws {
        let stub = StubTransport { _, _ in (403, #"{"error":{"message":"Request had insufficient authentication scopes.","status":"PERMISSION_DENIED"}}"#) }
        do {
            _ = try await client(stub).hrv(from: "2026-06-01", to: "2026-06-02")
            XCTFail("should throw")
        } catch { XCTAssertEqual(error as? HealthAPIError, .notShared) }
    }

    func testDisabledAPIKeepsItsMessage() async throws {
        let stub = StubTransport { _, _ in (403, #"{"error":{"message":"Google Health API has not been used in project 1 before or it is disabled.","status":"PERMISSION_DENIED"}}"#) }
        do {
            _ = try await client(stub).age()
            XCTFail("should throw")
        } catch { XCTAssertTrue(error.localizedDescription.contains("disabled")) }
    }

    // MARK: Auth

    private let config = GoogleOAuthConfig(clientID: " 123-abc.apps.googleusercontent.com ")

    func testClientIDAndPKCE() {
        XCTAssertEqual(config.redirectURI, "com.googleusercontent.apps.123-abc:/oauth2redirect")
        XCTAssertFalse(GoogleOAuthConfig(clientID: "nope").isValid)
        XCTAssertFalse(GoogleOAuthConfig(clientID: "a b.apps.googleusercontent.com").isValid)
        // RFC 7636, appendix B
        XCTAssertEqual(PKCE(verifier: "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk").challenge, "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM")
    }

    func testCallbackMustMatchTheRequest() throws {
        XCTAssertEqual(try GoogleAuth.code(from: URL(string: "x:/r?state=s&code=4/abc")!, state: "s"), "4/abc")
        XCTAssertThrowsError(try GoogleAuth.code(from: URL(string: "x:/r?state=other&code=4/abc")!, state: "s"))
        XCTAssertThrowsError(try GoogleAuth.code(from: URL(string: "x:/r?error=access_denied&state=s")!, state: "s")) {
            XCTAssertEqual($0 as? AuthError, .declined)
        }
    }

    func testParallelCallersShareOneRefresh() async throws {
        let stub = StubTransport { _, index in
            index == 0
                ? (200, #"{"access_token":"a1","refresh_token":"r1","expires_in":1}"#)
                : (200, #"{"access_token":"a2","expires_in":3600}"#)
        }
        let secrets = MemorySecretStore()
        let auth = GoogleAuth(transport: stub, secrets: secrets)
        try await auth.exchange(code: "c", pkce: PKCE(), config: config)
        let tokens = try await withThrowingTaskGroup(of: String.self) { group in
            for _ in 0..<8 { group.addTask { [config] in try await auth.accessToken(config: config) } }
            return try await group.reduce(into: Set<String>()) { $0.insert($1) }
        }
        XCTAssertEqual(tokens, ["a2"])
        XCTAssertEqual(stub.requests.count, 2)
        XCTAssertEqual(GoogleAuth(transport: stub, secrets: secrets).tokens?.refreshToken, "r1")
    }

    func testRevokedSignInAsksToReconnect() async throws {
        let stub = StubTransport { _, index in
            index == 0 ? (200, #"{"access_token":"a1","refresh_token":"r1","expires_in":1}"#) : (400, #"{"error":"invalid_grant"}"#)
        }
        let auth = GoogleAuth(transport: stub, secrets: MemorySecretStore())
        try await auth.exchange(code: "c", pkce: PKCE(), config: config)
        do {
            _ = try await auth.accessToken(config: config)
            XCTFail("should throw")
        } catch { XCTAssertEqual(error as? AuthError, .expired) }
    }

    func testABusyTokenServerIsNotALostSignIn() async throws {
        let stub = StubTransport { _, index in
            index == 0 ? (200, #"{"access_token":"a1","refresh_token":"r1","expires_in":1}"#) : (503, "busy")
        }
        let auth = GoogleAuth(transport: stub, secrets: MemorySecretStore())
        try await auth.exchange(code: "c", pkce: PKCE(), config: config)
        do {
            _ = try await auth.accessToken(config: config)
            XCTFail("should throw")
        } catch { XCTAssertEqual((error as? AuthError)?.needsSignIn, false) }
        XCTAssertNotNil(auth.tokens)
    }

    func testDisconnectingDuringARefreshIsFinal() async throws {
        final class Box: @unchecked Sendable { var auth: GoogleAuth? }
        let box = Box(), secrets = MemorySecretStore()
        let stub = StubTransport { request, index in
            if index == 1 { box.auth?.disconnect() }
            return (200, #"{"access_token":"a\#(index)","refresh_token":"r1","expires_in":1}"#)
        }
        let auth = GoogleAuth(transport: stub, secrets: secrets)
        box.auth = auth
        try await auth.exchange(code: "c", pkce: PKCE(), config: config)
        do {
            _ = try await auth.accessToken(config: config)
            XCTFail("should throw")
        } catch {}
        XCTAssertNil(auth.tokens)
        XCTAssertNil(secrets.read("google"))
        box.auth = nil
    }

    func testTokensAreReadOnceTheKeychainOpens() async throws {
        let secrets = MemorySecretStore()
        let early = GoogleAuth(secrets: secrets)
        XCTAssertNil(early.tokens)
        let tokens = TokenSet(accessToken: "a", refreshToken: "r", expiry: .distantFuture, scope: nil)
        secrets.write("google", try JSONEncoder().encode(tokens))
        XCTAssertEqual(early.tokens, tokens)
    }

    func testNanosecondTimestamps() {
        XCTAssertNotNil(Timestamp.parse("2026-05-12T15:59:07Z"))
        XCTAssertNotNil(Timestamp.parse("2026-05-12T15:59:07.123Z"))
        XCTAssertNotNil(Timestamp.parse("2026-05-12T15:59:07.123456789Z"))
    }
}
