import Testing
@testable import AppCore

struct ConnectionStatusTests {
    @Test func connectedNeedsSocketAndNetwork() {
        #expect(ConnectionStatus.from(socketConnected: true, hasNetwork: true) == .connected)
    }

    @Test func networkWithoutSocketIsConnecting() {
        #expect(ConnectionStatus.from(socketConnected: false, hasNetwork: true) == .connecting)
    }

    @Test func suspendedIsItsOwnStatus() {
        #expect(ConnectionStatus.from(socketConnected: false, hasNetwork: true, suspended: true) == .suspended)
        #expect(ConnectionStatus.suspended != .offline && ConnectionStatus.suspended != .connecting)
    }

    @Test func noNetworkBeatsSuspended() {
        #expect(ConnectionStatus.from(socketConnected: false, hasNetwork: false, suspended: true) == .offline)
    }

    @Test func notSuspendedKeepsTheOldAnswers() {
        #expect(ConnectionStatus.from(socketConnected: true, hasNetwork: true, suspended: false) == .connected)
    }

    @Test func noNetworkIsOffline() {
        #expect(ConnectionStatus.from(socketConnected: false, hasNetwork: false) == .offline)
        #expect(ConnectionStatus.from(socketConnected: true, hasNetwork: false) == .offline)
    }
}
