import XCTest
@testable import EquilibriumCore

final class AssistantTests: XCTestCase {
    private lazy var summaries: [DaySummary] = {
        let demo = DemoData.generate(count: 60, now: DayKey.date(from: "2026-06-17")!.addingTimeInterval(15 * 3600))
        return Analyzer.run(demo.days).values.sorted { $0.date < $1.date }
    }()
    private var context: DailyContext {
        DailyContextBuilder.build(summaries.last!, history: summaries.dropLast(), journal: [.lateMeal])
    }

    func testContextIsSmallAndHoldsNoSamples() {
        let text = context.rendered(includeDays: true)
        XCTAssertLessThan(text.count, 1500)
        XCTAssertTrue(text.contains("recovery: \(summaries.last!.recovery!.score) of 100"))
        XCTAssertTrue(text.contains("journal: late meal"))
        XCTAssertEqual(context.days.count, 7)
    }

    func testExplanationAddsUpToTheScore() throws {
        // Low oxygen costs points outside the weighted parts; "why" has to mention them.
        var day = summaries.last!.record
        day.spo2 = 89
        let history = summaries.dropLast().map(\.record)
        let result = try XCTUnwrap(RecoveryEngine.compute(today: day, history: history, sleepScore: 80))
        XCTAssertEqual(RecoveryExplainer.extraLoss(result), 7)
    }

    func testValidatorCatchesInventedNumbersAndDiagnoses() {
        let source = ["hrv: 41 ms, normal 58 ms", "sleep: 5 h 12 min"]
        XCTAssertEqual(OutputValidator.check("Your HRV is 41, usually 58.0.", sources: source), .ok)
        XCTAssertEqual(OutputValidator.check("Your HRV is 29 % lower.", sources: source), .unknownNumbers(["29"]))
        XCTAssertEqual(OutputValidator.check("Over the last 30 nights it was 58.", sources: source), .ok)
        guard case .medicalWording = OutputValidator.check("This may be sleep apnea.", sources: source) else { return XCTFail() }
        XCTAssertEqual(OutputValidator.check("  ", sources: source), .empty)
    }

    func testGateShowsOnlyFinishedCheckedSentences() {
        var gate = AnswerGate(sources: ["recovery: 41 of 100, breathing 14.5"])
        XCTAssertNil(gate.feed("Your recovery is 4"))
        XCTAssertNil(gate.feed("Your recovery is 41."))
        XCTAssertEqual(gate.feed("Your recovery is 41. Breathing was 14.5 and"), "Your recovery is 41.")
        XCTAssertNil(gate.feed("Your recovery is 41. Breathing was 99. And more"))
        XCTAssertEqual(gate.finish("Your recovery is 41. Breathing was 99."), .unknownNumbers(["99"]))
    }

    func testRulesAnswerEveryFixedQuestion() {
        for question in RuleAnswers.Question.allCases {
            let text = RuleAnswers.answer(question, day: summaries.last!, history: summaries.dropLast())
            XCTAssertGreaterThan(text.count, 20, question.rawValue)
            XCTAssertEqual(OutputValidator.check(text, sources: [text]), .ok)
        }
    }

    func testHandoffKeepsThePromptIntact() throws {
        let prompt = Prompts.handoff(context, question: "What stands out? 50 % + more & so on")
        let url = try XCTUnwrap(Handoff.chatGPT.url(prompt: prompt))
        XCTAssertEqual(URLComponents(url: url, resolvingAgainstBaseURL: false)?.value("q"), prompt)
        XCTAssertFalse(url.absoluteString.contains("+"))
        XCTAssertNil(Handoff.claude.url(prompt: String(repeating: "a", count: 5000)))
    }

    func testIDTokenHasToBeForThisSignIn() {
        func token(_ claims: [String: Any]) -> String {
            let body = try! JSONSerialization.data(withJSONObject: claims).base64URLEncoded
            return "e30.\(body).sig"
        }
        let good: [String: Any] = ["iss": "https://auth.openai.com", "aud": "oaiapp_1", "nonce": "n", "exp": Date().timeIntervalSince1970 + 60]
        XCTAssertTrue(ChatGPTLogin.isValid(idToken: token(good), clientID: "oaiapp_1", nonce: "n"))
        XCTAssertFalse(ChatGPTLogin.isValid(idToken: token(good), clientID: "oaiapp_2", nonce: "n"))
        XCTAssertFalse(ChatGPTLogin.isValid(idToken: token(good), clientID: "oaiapp_1", nonce: "other"))
        for issuer in ["https://evil.example", "https://notopenai.com", "https://openai.com.evil.example", "auth.openai.com"] {
            XCTAssertFalse(ChatGPTLogin.isValid(idToken: token(good.merging(["iss": issuer]) { $1 }), clientID: "oaiapp_1", nonce: "n"), issuer)
        }
        XCTAssertFalse(ChatGPTLogin.isValid(idToken: nil, clientID: "oaiapp_1", nonce: "n"))
    }

    func testStreamParsers() throws {
        var chat = StreamParser(format: .chatCompletions)
        XCTAssertNil(try chat.text(from: ": OPENROUTER PROCESSING"))
        XCTAssertEqual(try chat.text(from: #"data: {"choices":[{"delta":{"content":"Hi"}}]}"#), "Hi")
        XCTAssertEqual(try chat.text(from: #"data: {"choices":[{"delta":{"content":"!"},"finish_reason":null}],"error":null}"#), "!")
        XCTAssertThrowsError(try chat.text(from: #"data: {"error":{"code":502,"message":"Busy"}}"#)) {
            XCTAssertEqual($0 as? RemoteError, .server(status: 200, message: "Busy"))
        }
        _ = try chat.text(from: "data: [DONE]")
        XCTAssertTrue(chat.isDone)
        var claude = StreamParser(format: .anthropic)
        XCTAssertNil(try claude.text(from: #"data: {"type":"content_block_delta","delta":{"type":"thinking_delta","thinking":"x"}}"#))
        XCTAssertThrowsError(try claude.text(from: #"data: {"type":"message_delta","delta":{"stop_reason":"refusal"}}"#))
    }

    func testModelListsAreRead() {
        func models(_ reply: String) -> [String] { RemoteClient.models(from: Data(reply.utf8)).map { "\($0.id) \($0.name)" } }
        XCTAssertEqual(models(#"{"models":[{"slug":"a","visibility":"hide"},{"slug":"b","display_name":"B","visibility":"list"}]}"#), ["b B"])
        XCTAssertEqual(models(#"{"data":[{"id":"a","capabilities":{"effort":{"supported":false}}},{"id":"b","capabilities":{"effort":{"supported":true}}}]}"#), ["b b"])
        XCTAssertEqual(models(#"{"data":[{"id":"models/gemini-helium","display_name":null}]}"#), ["gemini-helium gemini-helium"])
        // llama.cpp
        XCTAssertEqual(models(#"{"models":[{"name":"qwen","model":"qwen"}],"object":"list","data":[{"id":"qwen"}]}"#), ["qwen qwen"])
        XCTAssertEqual(models("<html>"), [])
    }

    func testLocalAddressesComeInManyShapes() {
        func url(_ text: String) -> String? { Provider.local(text)?.baseURL.absoluteString }
        XCTAssertEqual(url(" 192.168.1.20:11434 "), "http://192.168.1.20:11434/v1")
        XCTAssertEqual(url("mac.local:1234/v1/"), "http://mac.local:1234/v1")
        XCTAssertEqual(url("https://my-server.example/api"), "https://my-server.example/api/v1")
        for bad in ["", "  ", "http://", "ftp://mac.local"] { XCTAssertNil(url(bad), bad) }
    }

    func testPlainHTTPStaysAtHome() throws {
        func provider(_ address: String) throws -> Provider { try XCTUnwrap(Provider.local(address), address) }
        for home in ["127.0.0.1", "10.0.0.2", "172.16.0.1", "192.168.1.20:11434", "169.254.1.1", "[::1]:80", "[fe80::1]", "[fd12:3456::1]", "mac", "Mac.local:1234"] {
            XCTAssertTrue(try provider(home).isPrivateEnough, home)
            XCTAssertFalse(try provider(home).mayLeaveHome, home)
        }
        for away in ["8.8.8.8", "172.32.0.1", "192.169.0.1", "134744072", "[2001:4860:4860::8888]", "[::ffff:8.8.8.8]", "my-server.example", "10.example"] {
            XCTAssertFalse(try provider(away).isPrivateEnough, away)
        }
        XCTAssertTrue(try provider("https://my-server.example").isPrivateEnough)
        XCTAssertTrue(try provider("https://my-server.example").mayLeaveHome)
    }

    // MARK: Against tools/mock-ai, when MOCK_AI is set

    func testEveryProviderAgainstTheMock() async throws {
        let base = try mock()
        let prompt = ChatMessage(.user, Prompts.question("How am I?", context: context))
        for var provider in [Provider.openRouter, .openAI, .anthropic, .gemini] {
            provider.baseURL = base.appendingPathComponent("\(provider.id)/api/v1")
            let client = RemoteClient(provider: provider, credential: "test-key")
            let models = try await client.models()
            let model = try XCTUnwrap(client.defaultModel(from: models))
            XCTAssertEqual(model, provider.preferredModels[0])
            var text = ""
            for try await delta in client.stream(model: model, system: Prompts.system, messages: [prompt]) { text += delta }
            XCTAssertEqual(OutputValidator.check(text, sources: [prompt.text]), .ok, provider.name)

            for (word, expected) in [("cut", RemoteError.incomplete), ("limit", .rateLimited(retryAfter: nil))] {
                do {
                    for try await _ in client.stream(model: model, system: Prompts.system, messages: [ChatMessage(.user, prompt.text + word)]) {}
                    XCTFail("\(provider.name) \(word)")
                } catch { XCTAssertEqual(error as? RemoteError, expected, provider.name) }
            }
            do {
                _ = try await RemoteClient(provider: provider, credential: "wrong").models()
                XCTFail(provider.name)
            } catch { XCTAssertEqual(error as? RemoteError, .badKey, provider.name) }
        }
    }

    func testBothBrowserLoginsAgainstTheMock() async throws {
        let base = try mock()
        var openRouter = OpenRouterLogin()
        openRouter.page = base.appendingPathComponent("openrouter/auth")
        openRouter.api = base.appendingPathComponent("openrouter/api/v1")
        let pkce = PKCE()
        let (_, callback) = try await signIn { openRouter.authorizeURL(redirect: $0, pkce: pkce, state: "s") }
        let key = try await openRouter.key(from: callback, state: "s", pkce: pkce)
        XCTAssertEqual(key, "test-openrouter")

        var chatGPT = ChatGPTLogin()
        chatGPT.page = base.appendingPathComponent("chatgpt/authorize")
        chatGPT.tokenURL = base.appendingPathComponent("chatgpt/token")
        let host = "urn:uuid:\(UUID().uuidString.lowercased())"
        func login(_ known: String?) async throws -> ChatGPTSession {
            let login = chatGPT, pkce = PKCE()
            let (redirect, callback) = try await signIn {
                login.authorizeURL(redirect: $0, pkce: pkce, state: "s", nonce: "n", hostID: host, clientID: known)
            }
            return try await login.exchange(callback, state: "s", nonce: "n", redirect: redirect, pkce: pkce, clientID: known)
        }
        let first = try await login(nil)
        XCTAssertTrue(first.clientID.hasPrefix("oaiapp_"))
        let again = try await login(first.clientID)
        XCTAssertEqual(again.clientID, first.clientID)
        let fresh = try await chatGPT.refresh(again)
        XCTAssertNotEqual(fresh.refreshToken, again.refreshToken)
        do { _ = try await chatGPT.refresh(again); XCTFail("old refresh token") } catch { XCTAssertEqual(error as? RemoteError, .badKey) }

        var provider = Provider.chatGPT
        provider.baseURL = base.appendingPathComponent("chatgpt/api/v1")
        let models = try await RemoteClient(provider: provider, credential: fresh.accessToken).models()
        XCTAssertEqual(models.map(\.id), ["gpt-6-luna"])
    }

    private func mock() throws -> URL {
        guard let text = ProcessInfo.processInfo.environment["MOCK_AI"], let url = URL(string: text) else {
            throw XCTSkip("Start tools/mock-ai and set MOCK_AI")
        }
        return url
    }

    /// Plays the browser: opens the page, follows "Allow" and lands on the loopback port.
    private func signIn(_ page: (String) -> URL) async throws -> (String, URLComponents) {
        let receiver = try LoopbackReceiver(returnURL: "\(base())/done")
        defer { receiver.stop() }
        let (callbacks, sink) = AsyncStream<URLComponents>.makeStream()
        let redirect = try await receiver.start { sink.yield($0); sink.finish() }
        let (data, response) = try await URLSession.shared.data(from: page(redirect))
        let html = String(decoding: data, as: UTF8.self)
        XCTAssertEqual((response as? HTTPURLResponse)?.statusCode, 200, html)
        let link = try XCTUnwrap(html.firstMatch(of: #/href="([^"]+)">Allow/#)).1.replacingOccurrences(of: "&amp;", with: "&")
        _ = try? await URLSession.shared.data(from: URL(string: link)!)
        for await callback in callbacks { return (redirect, callback) }
        throw LoginError.cancelled
    }

    private func base() -> String { ProcessInfo.processInfo.environment["MOCK_AI"] ?? "" }
}
