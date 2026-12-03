import Testing
import Foundation
import AppCore
@testable import CallCore

/// A signaling that answers `iceServers()` with a scripted result and counts the asks.
private final class IceScript: CallSignaling, @unchecked Sendable {
    let events = AsyncStream<CallServerEvent> { _ in }
    private let lock = NSLock()
    private var _asks = 0
    var asks: Int { lock.withLock { _asks } }
    let result: Result<[IceServer], Error>
    init(_ result: Result<[IceServer], Error>) { self.result = result }
    func invite(callID: String, to accountID: String, video: Bool, payload: Data) async throws {}
    func answer(callID: String, payload: Data) async throws {}
    func signal(callID: String, payload: Data) async throws {}
    func decline(callID: String) async throws {}
    func hangup(callID: String) async throws {}
    func status(callID: String) async throws -> CallStatus { .unknown }
    func iceServers() async throws -> [IceServer] {
        lock.withLock { _asks += 1 }
        return try result.get()
    }
}

private struct NetworkDown: Error {}
private let relay = IceServer(urls: ["turn:r.example"], username: "u", credential: "c")

@MainActor
@Suite struct CallStartCheckTests {
    @Test func callsOffMeansCallsOff() async {
        let s = IceScript(.failure(CallError.disabled))
        #expect(await CallStartCheck.run(s) == .callsOff)
    }

    @Test func aNetworkErrorIsNotCallsOff() async {
        let s = IceScript(.failure(NetworkDown()))
        #expect(await CallStartCheck.run(s) == .go)
    }

    @Test func aSuspendedAccountIsReportedAtOnceAndStartsNothing() async {
        let s = IceScript(.failure(CallError.suspended))
        #expect(await CallStartCheck.run(s) == .suspended)
        var started = 0, off = 0, suspended = 0
        await CallStartCheck.startIfAllowed(s, start: { started += 1 }, callsOff: { off += 1 }, suspended: { suspended += 1 })
        #expect(started == 0 && off == 0 && suspended == 1)
    }

    @Test func aCheckThatHangsGivesWayAfterTheLimitAndTheCallProceeds() async {
        let s = HangingIce()
        let result = await CallStartCheck.run(s, limit: .milliseconds(50))
        #expect(result == .go)
    }

    @Test func relaysMeanGo() async {
        let s = IceScript(.success([relay]))
        #expect(await CallStartCheck.run(s) == .go)
    }

    @Test func callsOffNeverStartsACallSoNoCallLineIsWritten() async {
        let s = IceScript(.failure(CallError.disabled))
        var started = 0, alerts = 0
        var lines: [CallSummary] = []
        await CallStartCheck.startIfAllowed(s, start: {
            started += 1
            // What starting does today on such a server: the call is set up, fails and is recorded.
            lines.append(.audio(duration: 0))
        }, callsOff: { alerts += 1 })
        #expect(started == 0)
        #expect(alerts == 1)
        #expect(lines.isEmpty)
    }

    @Test func aCallThatCanStartStartsAndShowsNoAlert() async {
        let s = IceScript(.success([relay]))
        var started = 0, alerts = 0
        await CallStartCheck.startIfAllowed(s, start: { started += 1 }, callsOff: { alerts += 1 })
        #expect(started == 1 && alerts == 0)
    }

    @Test func aNetworkErrorStillStartsTheCall() async {
        let s = IceScript(.failure(NetworkDown()))
        var started = 0, alerts = 0
        await CallStartCheck.startIfAllowed(s, start: { started += 1 }, callsOff: { alerts += 1 })
        #expect(started == 1 && alerts == 0)
    }

    @Test func iceServersAreFetchedOncePerCall() async throws {
        let now = Box(Date(timeIntervalSince1970: 1_000))
        let cache = IceServerCache(now: { now.value })
        let fetched = Counter()
        let fetch: @Sendable () async throws -> (servers: [IceServer], ttl: Int) = {
            await fetched.add()
            return ([relay], 120)   // a ttl shorter than the 10 minute margin still holds for the call being set up
        }
        _ = try await cache.servers(fetch: fetch)   // the check before the call
        _ = try await cache.servers(fetch: fetch)   // the call's own setup
        #expect(await fetched.n == 1)
        now.value = now.value.addingTimeInterval(61)
        _ = try await cache.servers(fetch: fetch)
        #expect(await fetched.n == 2)
    }

    @Test func credentialsAreNeverKeptPastTheirLifetime() async throws {
        let now = Box(Date(timeIntervalSince1970: 1_000))
        let cache = IceServerCache(now: { now.value })
        let fetched = Counter()
        let fetch: @Sendable () async throws -> (servers: [IceServer], ttl: Int) = {
            await fetched.add()
            return ([relay], 70)   // 70 s of life: kept for 40 s (lifetime minus a 30 s margin), not 60
        }
        _ = try await cache.servers(fetch: fetch)
        now.value = now.value.addingTimeInterval(39)
        _ = try await cache.servers(fetch: fetch)
        #expect(await fetched.n == 1)
        now.value = now.value.addingTimeInterval(2)
        _ = try await cache.servers(fetch: fetch)
        #expect(await fetched.n == 2)
    }

    @Test func tooLittleLifetimeLeftIsNotCached() async throws {
        let cache = IceServerCache(now: { Date() })
        let fetched = Counter()
        let fetch: @Sendable () async throws -> (servers: [IceServer], ttl: Int) = {
            await fetched.add()
            return ([relay], 20)
        }
        _ = try await cache.servers(fetch: fetch)
        _ = try await cache.servers(fetch: fetch)
        #expect(await fetched.n == 2)
    }

    @Test func aFailedFetchIsNotCached() async {
        let cache = IceServerCache(now: { Date() })
        let fetched = Counter()
        for _ in 0..<2 {
            _ = try? await cache.servers(fetch: { await fetched.add(); throw CallError.disabled })
        }
        #expect(await fetched.n == 2)
    }
}

private final class Box: @unchecked Sendable {
    private let lock = NSLock()
    private var v: Date
    init(_ v: Date) { self.v = v }
    var value: Date { get { lock.withLock { v } } set { lock.withLock { v = newValue } } }
}

private actor Counter { var n = 0; func add() { n += 1 } }

/// `iceServers()` that never answers (until cancelled).
private final class HangingIce: CallSignaling, @unchecked Sendable {
    let events = AsyncStream<CallServerEvent> { _ in }
    func invite(callID: String, to accountID: String, video: Bool, payload: Data) async throws {}
    func answer(callID: String, payload: Data) async throws {}
    func signal(callID: String, payload: Data) async throws {}
    func decline(callID: String) async throws {}
    func hangup(callID: String) async throws {}
    func status(callID: String) async throws -> CallStatus { .unknown }
    func iceServers() async throws -> [IceServer] {
        try await Task.sleep(for: .seconds(60))
        return []
    }
}
