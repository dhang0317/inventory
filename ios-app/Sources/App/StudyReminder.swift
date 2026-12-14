import Foundation
import UserNotifications

enum StudyReminder {
    private static let keyLastDate = "last_study_date"
    private static let keyStreak = "study_streak"
    private static let notifId = "daily_study_reminder_2100"

    private static func dateString(_ date: Date) -> String {
        let df = DateFormatter()
        df.dateFormat = "yyyy-MM-dd"
        df.locale = Locale(identifier: "en_US_POSIX")
        return df.string(from: date)
    }

    static func requestPermissionAndSchedule() {
        UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge]) { granted, _ in
            if granted {
                scheduleDailyIfNeeded()
            }
        }
    }

    static func markStudiedToday() {
        let defaults = UserDefaults.standard
        let today = dateString(Date())
        let last = defaults.string(forKey: keyLastDate) ?? ""
        if last != today {
            let yesterday = dateString(Calendar.current.date(byAdding: .day, value: -1, to: Date()) ?? Date())
            let prevStreak = defaults.integer(forKey: keyStreak)
            let newStreak = (last == yesterday) ? (prevStreak + 1) : 1
            defaults.set(today, forKey: keyLastDate)
            defaults.set(newStreak, forKey: keyStreak)
        }
        // 今天已完成學習，取消今晚 21:00 通知並改排明天 21:00
        scheduleForTomorrow()
    }

    static func scheduleDailyIfNeeded() {
        let today = dateString(Date())
        let last = UserDefaults.standard.string(forKey: keyLastDate) ?? ""
        if last == today {
            scheduleForTomorrow()
        } else {
            scheduleNext2100(startingTomorrow: false)
        }
    }

    private static func scheduleForTomorrow() {
        scheduleNext2100(startingTomorrow: true)
    }

    private static func scheduleNext2100(startingTomorrow: Bool) {
        let center = UNUserNotificationCenter.current()
        center.removePendingNotificationRequests(withIdentifiers: [notifId])

        let content = UNMutableNotificationContent()
        content.title = "今天還沒做題目喔！"
        let streak = UserDefaults.standard.integer(forKey: keyStreak)
        content.body = streak > 0
            ? "目前已經連續學習 \(streak) 天 🔥，快點進去維持紀錄！"
            : "點我打開 AI App Hub，進去「學習」分類做幾題吧！"
        content.sound = .default

        var comps = Calendar.current.dateComponents([.year, .month, .day], from: Date())
        comps.hour = 21
        comps.minute = 0
        comps.second = 0

        if startingTomorrow || (Calendar.current.date(from: comps) ?? Date()) <= Date() {
            if let tomorrow = Calendar.current.date(byAdding: .day, value: 1, to: Date()) {
                comps = Calendar.current.dateComponents([.year, .month, .day], from: tomorrow)
                comps.hour = 21
                comps.minute = 0
                comps.second = 0
            }
        }

        let trigger = UNCalendarNotificationTrigger(dateMatching: comps, repeats: false)
        let req = UNNotificationRequest(identifier: notifId, content: content, trigger: trigger)
        center.add(req, withCompletionHandler: nil)
    }
}
