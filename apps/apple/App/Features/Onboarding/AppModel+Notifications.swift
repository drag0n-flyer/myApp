import Foundation
import UserNotifications

extension AppModel {
    /// The chat list has appeared for the first time after sign-up (or after linking): ask for notifications
    /// with the system prompt. It asks only while the answer is still undecided, so it is once for good. When
    /// notifications are allowed the app then registers for push.
    func askForNotificationsOnFirstList() async {
        guard !isUITesting else { return }
        let center = UNUserNotificationCenter.current()
        let current = await center.notificationSettings()
        if current.authorizationStatus == .notDetermined {
            _ = try? await center.requestAuthorization(options: [.alert, .sound, .badge])
        }
        await registerForPushIfAllowed()
    }
}
