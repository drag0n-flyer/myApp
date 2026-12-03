import Foundation

/// Asked before a call is set up: does this server have call relays at all? A server without them answers
/// `calls_disabled` (`CallError.disabled`). Then no call screen opens and no call line is written; the screen that
/// started the call shows an alert instead. Anything else, a network error included, is not "calls off": the call
/// starts and goes on, or fails, as it always did.
public enum CallStartCheck: Equatable, Sendable {
    case go, callsOff

    /// Asks for the ICE servers. The answer is kept by `IceServerCache`, so the call's own setup does not ask again.
    public static func run(_ signaling: CallSignaling) async -> CallStartCheck {
        do {
            _ = try await signaling.iceServers()
            return .go
        } catch CallError.disabled {
            return .callsOff
        } catch {
            return .go
        }
    }

    /// Starts the call only when the server has calls on; otherwise tells the caller's screen (`callsOff`).
    @MainActor
    public static func startIfAllowed(_ signaling: CallSignaling, start: @MainActor () -> Void,
                                      callsOff: @MainActor () -> Void) async {
        switch await run(signaling) {
        case .go: start()
        case .callsOff: callsOff()
        }
    }
}

/// Holds the ICE servers of the call being set up, so the check before the call and the call's own setup share one
/// request. Servers are kept until 10 minutes before their `ttl` runs out, and in any case for a minute.
public actor IceServerCache {
    private let now: @Sendable () -> Date
    private var servers: [IceServer]?
    private var refreshAt = Date.distantPast
    private var inFlight: Task<[IceServer], Error>?

    public init(now: @escaping @Sendable () -> Date = { Date() }) { self.now = now }

    public func servers(fetch: @escaping @Sendable () async throws -> (servers: [IceServer], ttl: Int)) async throws -> [IceServer] {
        if let servers, now() < refreshAt { return servers }
        if let inFlight { return try await inFlight.value }
        let task = Task<[IceServer], Error> {
            let r = try await fetch()
            await self.store(r.servers, ttl: r.ttl)
            return r.servers
        }
        inFlight = task
        do {
            let result = try await task.value
            inFlight = nil
            return result
        } catch {
            inFlight = nil
            throw error
        }
    }

    private func store(_ s: [IceServer], ttl: Int) {
        servers = s
        refreshAt = now().addingTimeInterval(max(TimeInterval(ttl) - 600, 60))
    }
}
