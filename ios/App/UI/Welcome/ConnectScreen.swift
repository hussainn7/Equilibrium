import SwiftUI

/// Connects one source, from the explanation to what was found. The same screen serves
/// the first run and Settings.
struct ConnectScreen: View {
    let source: DataSource
    /// The first run also asks for the age and offers the demo.
    var isFirstRun = false
    /// The way out where Apple Health can't be used, such as in a copy signed by AltStore.
    var useGoogle: (() -> Void)?
    let finish: () -> Void

    @Environment(AppModel.self) private var model
    @State private var stage = Stage.steps
    @State private var found = FoundData()
    @State private var clientID = ""
    /// Said right above the button, where the eyes are, such as a cancelled sign-in.
    @State private var remark: String?
    /// Counts the tries, so a late answer to an earlier one changes nothing.
    @State private var attempt = 0
    @State private var isSlow = false

    enum Stage: Equatable { case steps, waiting, found, nothing, failed(String) }

    var body: some View {
        StepScreen(title: isFirstRun ? "" : name, showsBack: !model.isSyncing, page: page) {
            Group {
                if model.isSyncing {
                    reading
                } else {
                    switch stage {
                    case .steps, .waiting: steps
                    case .found: FoundScreen(found: found, source: source, asksAge: isFirstRun)
                    case .nothing: NothingFound(source: source, signIn: connect, finish: isFirstRun ? finish : nil)
                    case .failed(let message): Opening("That didn’t work", message)
                    }
                }
            }
        } actions: {
            actions
        }
        .animation(.easeOut(duration: 0.25), value: model.isSyncing)
        .animation(.easeOut(duration: 0.25), value: stage)
        .animation(.easeOut(duration: 0.25), value: remark)
        .onAppear { clientID = model.settings.googleClientID }
        .onChange(of: remark) { _, new in
            if let new { AccessibilityNotification.Announcement(new).post() }
        }
        .onChange(of: clientID) { remark = nil }
        .task(id: attempt) { await watch() }
    }

    private var page: Int {
        if model.isSyncing { return 1 }
        switch stage {
        case .steps, .waiting: return 0
        case .found: return 2
        case .nothing: return 3
        case .failed: return 4
        }
    }

    private var name: String { source == .google ? "Google" : "Apple Health" }

    // MARK: Parts

    @ViewBuilder private var steps: some View {
        if source == .google {
            GoogleSteps(clientID: $clientID, submit: connect)
        } else {
            HealthSteps()
        }
    }

    private var reading: some View {
        VStack(alignment: .leading, spacing: 0) {
            Opening("Reading your nights", "The first time goes back 90 days, which can take a minute. Everything is worked out and kept on this iPhone.")
            SyncScale(progress: model.progress).padding(.horizontal, margin).padding(.top, 10)
        }
    }

    @ViewBuilder private var actions: some View {
        if model.isSyncing {
            if isFirstRun {
                demo
            } else {
                Button("Carry on in the background", action: finish).buttonStyle(QuietButtonStyle())
            }
        } else {
            switch stage {
            case .steps, .waiting:
                if let remark {
                    Notice(text: remark).frame(maxWidth: .infinity, alignment: .leading).padding(.bottom, 12)
                }
                Button(action: connect) {
                    if isSlow {
                        Text("Ask again")
                    } else if stage == .waiting {
                        HStack(spacing: 12) {
                            WorkingMark(color: Palette.enamel)
                            Text(source == .google ? "Waiting for Google" : "Waiting for Apple Health")
                        }
                    } else if source == .google {
                        HStack(spacing: 12) {
                            Image("Google").resizable().frame(width: 28, height: 28).accessibilityHidden(true)
                            Text("Sign in with Google")
                        }
                    } else {
                        Text("Allow reading")
                    }
                }
                .buttonStyle(PrimaryButtonStyle())
                .disabled((stage == .waiting && !isSlow) || (source == .google && clientID.isEmpty && GoogleOAuthConfig.builtIn == nil))
                if isFirstRun { demo }
            case .found:
                Button(isFirstRun ? "Open Today" : "Done", action: finish).buttonStyle(PrimaryButtonStyle())
            case .nothing, .failed:
                Button("Try again", action: again).buttonStyle(PrimaryButtonStyle())
                if case .failed = stage, let useGoogle {
                    Button("Use Google instead", action: useGoogle).buttonStyle(QuietButtonStyle())
                }
                if isFirstRun { demo }
            }
        }
    }

    private var demo: some View { DemoButton(finish: finish) }

    // MARK: Work

    private func connect() {
        remark = nil
        // Makes room, so that an answer never covers the field it is about.
        UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil)
        if source == .google {
            let own = GoogleOAuthConfig(clientID: clientID)
            guard own.isValid || (own.clientID.isEmpty && GoogleOAuthConfig.builtIn != nil) else {
                remark = AuthError.invalidClientID.localizedDescription
                return
            }
            model.settings.googleClientID = own.clientID
        }
        stage = .waiting
        run { source == .google ? await model.connectGoogle() : await model.connectAppleHealth() }
    }

    /// The sign-in may be fine and only the data missing, so look before asking again.
    private func again() {
        guard model.settings.source == source, model.problem?.fix != .reconnectGoogle else { return connect() }
        run { await model.sync() }
    }

    /// Apple Health sometimes never answers. The sign-in with Google has its own way out.
    private func watch() async {
        guard stage == .waiting, source == .appleHealth else { return }
        try? await Task.sleep(for: .seconds(8))
        guard !Task.isCancelled, stage == .waiting, !model.isSyncing else { return }
        isSlow = true
        remark = "Apple Health hasn’t answered yet. Ask again, or close Equilibrium and open it once more."
    }

    private func run(_ work: @escaping () async -> Void) {
        let before = model.lastSync
        attempt += 1
        isSlow = false
        let mine = attempt
        model.problem = nil
        Task {
            await work()
            // The demo was picked while the sync was still running.
            guard !model.isDemo, mine == attempt else { return }
            isSlow = false
            let problem = model.problem
            found = await FoundData.count(model.days, log: model.syncLog, today: model.today)
            if model.lastSync != before {
                stage = found.present.isEmpty ? .nothing : .found
            } else if let problem {
                stage = .failed(problem.message)
            } else {
                stage = .steps
                remark = "Nothing was connected. You can try again, or choose another way."
            }
        }
    }
}

/// Always one tap away during the first run.
struct DemoButton: View {
    let finish: () -> Void
    @Environment(AppModel.self) private var model
    @State private var isStarting = false

    var body: some View {
        Button("Look around with demo data") {
            isStarting = true
            Task {
                await model.startDemo()
                finish()
            }
        }
        .buttonStyle(QuietButtonStyle())
        .disabled(isStarting)
    }
}
