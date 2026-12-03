/// What the chat list strip and Settings > Server say about the connection to the server.
public enum ConnectionStatus: Equatable, Sendable {
    case connected, connecting, offline
    /// The server says this account is suspended. Nothing is lost; the app tries again by itself.
    case suspended

    /// No network is offline whatever the socket says; a network without a socket is still connecting (or waiting to
    /// retry), unless the server said the account is suspended; both is connected.
    public static func from(socketConnected: Bool, hasNetwork: Bool, suspended: Bool = false) -> ConnectionStatus {
        guard hasNetwork else { return .offline }
        if suspended { return .suspended }
        return socketConnected ? .connected : .connecting
    }
}
