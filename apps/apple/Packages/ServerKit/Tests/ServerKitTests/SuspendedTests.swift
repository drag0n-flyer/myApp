import Foundation
#if canImport(FoundationNetworking)
import FoundationNetworking
#endif
import Testing
@_spi(Testing) @testable import ServerKit
import ServerKitTesting

private struct Ping: Decodable { let ok: Bool }

private let suspendedJSON = #"{"error":{"code":"account_suspended","message":"x"}}"#
private let unauthorizedJSON = #"{"error":{"code":"unauthorized","message":"x"}}"#

private final class TestNow: @unchecked Sendable {
    private let lock = NSLock()
    private var t = Date(timeIntervalSince1970: 1_000_000)
    var value: Date { lock.withLock { t } }
    func advance(_ s: TimeInterval) { lock.withLock { t = t.addingTimeInterval(s) } }
}

private actor Changes {
    var values: [Bool] = []
    func add(_ v: Bool) { values.append(v) }
}

private actor ReasonList { var reasons: [SignOutReason] = []; func add(_ r: SignOutReason) { reasons.append(r) } }

private func rig(_ t: StubTransport, now: TestNow) -> (ServerClient, SessionStore) {
    let s = SessionStore(storage: MemorySessionStorage())
    try? s.save(Session(host: "chat.test", accountID: "a", deviceID: "d", token: "tok"))
    return (ServerClient(baseURL: URL(string: "https://chat.test")!, session: s, transport: t, now: { now.value }), s)
}

@Suite struct SuspendedTests {
    @Test func suspendedAnswerIsTransientAndKeepsTheSession() async {
        let t = StubTransport()
        await t.respond("GET", "/v1/x", status: 403, json: suspendedJSON)
        let (c, store) = rig(t, now: TestNow())
        let reasons = ReasonList()
        await c.setOnUnauthorized { await reasons.add($0) }
        do {
            let _: Ping = try await c.request("GET", "/v1/x", auth: .session)
            Issue.record("expected error")
        } catch {
            #expect(error == ServerError.suspended)
            // Status 0 like "network": retried everywhere, never a final 4xx rejection.
            #expect(error.status == 0)
        }
        #expect(store.current != nil)
        #expect(await reasons.reasons.isEmpty)
        #expect(await c.isSuspended)
        #expect(await t.requests.filter { $0.url?.path == "/v1/me" }.isEmpty)
    }

    @Test func signedInRequestsArePacedToOneAMinuteAndNeverRejected() async {
        let t = StubTransport()
        await t.respond("GET", "/v1/x", status: 403, json: suspendedJSON)
        let now = TestNow()
        let (c, _) = rig(t, now: now)
        for _ in 0..<3 { let _: Ping? = try? await c.request("GET", "/v1/x", auth: .session) }
        #expect(await t.requests.count == 1)   // the other two never went out
        now.advance(30)
        do { let _: Ping = try await c.request("GET", "/v1/x", auth: .session); Issue.record("expected error") } catch {
            #expect(error == ServerError.suspended)   // paced: the same "not now", not a made-up rejection
        }
        #expect(await t.requests.count == 1)
        now.advance(31)
        let _: Ping? = try? await c.request("GET", "/v1/x", auth: .session)
        #expect(await t.requests.count == 2)
    }

    @Test func anySuccessClearsTheSuspendedState() async throws {
        let t = StubTransport()
        await t.respond("GET", "/v1/x", status: 403, json: suspendedJSON)
        let now = TestNow()
        let (c, _) = rig(t, now: now)
        let changes = Changes()
        await c.setOnSuspendedChange { await changes.add($0) }
        let _: Ping? = try? await c.request("GET", "/v1/x", auth: .session)
        now.advance(61)
        await t.respond("GET", "/v1/x", status: 200, json: #"{"ok":true}"#)
        let r: Ping = try await c.request("GET", "/v1/x", auth: .session)
        #expect(r.ok)
        #expect(await c.isSuspended == false)
        #expect(await changes.values == [true, false])
        // Not paced any more.
        let _: Ping = try await c.request("GET", "/v1/x", auth: .session)
        #expect(await t.requests.count == 3)
    }

    @Test func confirmingA401IsNotPacedAndStillWipes() async {
        let t = StubTransport()
        await t.respond("GET", "/v1/x", status: 403, json: suspendedJSON)
        let now = TestNow()
        let (c, store) = rig(t, now: now)
        let reasons = ReasonList()
        await c.setOnUnauthorized { await reasons.add($0) }
        let _: Ping? = try? await c.request("GET", "/v1/x", auth: .session)
        #expect(await c.isSuspended)
        now.advance(61)
        await t.respond("GET", "/v1/x", status: 401, json: unauthorizedJSON)
        await t.respond("GET", "/v1/me", status: 401, json: unauthorizedJSON)
        let _: Ping? = try? await c.request("GET", "/v1/x", auth: .session)
        #expect(await reasons.reasons == [.revoked])
        #expect(store.current == nil)
        #expect(await t.requests.filter { $0.url?.path == "/v1/me" }.count == 1)
    }

    @Test func revokedCloseStillSignsOutWhileSuspended() async {
        let t = StubTransport()
        await t.respond("GET", "/v1/x", status: 403, json: suspendedJSON)
        let (c, store) = rig(t, now: TestNow())
        let reasons = ReasonList()
        await c.setOnUnauthorized { await reasons.add($0) }
        let _: Ping? = try? await c.request("GET", "/v1/x", auth: .session)
        await c.handleRevoked(generation: store.generation)
        #expect(await reasons.reasons == [.revoked])
        #expect(store.current == nil)
    }

    @Test func signInAnswerKeepsItsCodeAndSuspendsNothing() async {
        let t = StubTransport()
        await t.respond("POST", "/v1/x", status: 403, json: suspendedJSON)
        let (c, _) = rig(t, now: TestNow())
        do {
            let _: Ping = try await c.request("POST", "/v1/x", body: Optional<Data>.none, auth: .none)
            Issue.record("expected error")
        } catch {
            #expect(error == ServerError(status: 403, code: "account_suspended"))
            let mapped = await MainActor.run { LiveAccountService.map(error) }
            #expect(mapped == .suspended)
        }
        #expect(await c.isSuspended == false)
    }

    @Test func aNewSignInStartsUnpaced() async throws {
        let t = StubTransport()
        await t.respond("GET", "/v1/x", status: 403, json: suspendedJSON)
        let (c, store) = rig(t, now: TestNow())
        let _: Ping? = try? await c.request("GET", "/v1/x", auth: .session)
        #expect(await c.isSuspended)
        try store.save(Session(host: "chat.test", accountID: "b", deviceID: "e", token: "tok2"))
        await t.respond("GET", "/v1/x", status: 200, json: #"{"ok":true}"#)
        let r: Ping = try await c.request("GET", "/v1/x", auth: .session)   // not held back by the old pacing
        #expect(r.ok)
        #expect(await c.isSuspended == false)
    }

    @Test func plain403IsNotSuspended() async {
        let t = StubTransport()
        await t.respond("GET", "/v1/x", status: 403, json: #"{"error":{"code":"forbidden","message":"x"}}"#)
        let (c, _) = rig(t, now: TestNow())
        do { let _: Ping = try await c.request("GET", "/v1/x", auth: .session); Issue.record("expected error") } catch {
            #expect(error.status == 403)
        }
        #expect(await c.isSuspended == false)
    }
}
