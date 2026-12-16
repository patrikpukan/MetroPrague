import SwiftUI

extension DepartureDisplay {
    /// The user-visible text for this display.
    var label: LocalizedStringResource {
        switch self {
        case .noService: "No service"
        case .unavailable: "Live departures unavailable"
        case .stale: "Reload departures in Settings"
        case .cancelled: "Cancelled"
        case .atStation: "At station"
        case .now: "Now"
        case .countdown(let minutes, let seconds):
            // M:SS, seconds zero padded, matching Android. Both parts are plain strings so the
            // digits never mix numeral systems (a localized %lld would not match the seconds).
            "\(String(minutes)):\(twoDigits(seconds))"
        case .atTime(let hour, let minute):
            // A fixed 24-hour HH:mm, zero padded, matching Android.
            "\(twoDigits(hour)):\(twoDigits(minute))"
        }
    }

    /// What VoiceOver reads. A countdown is spoken as a duration ("25 minutes, 21 seconds") so it
    /// is not mistaken for a clock time; everything else reads its visible label.
    var accessibilityLabel: Text {
        switch self {
        case .countdown(let minutes, let seconds):
            Text(verbatim: Self.spokenCountdown(minutes: minutes, seconds: seconds))
        default:
            Text(label)
        }
    }

    /// A countdown as a spelled-out duration in `locale`, for example "2 minutes, 5 seconds".
    static func spokenCountdown(
        minutes: Int, seconds: Int, locale: Locale = .autoupdatingCurrent
    ) -> String {
        Duration.seconds(minutes * 60 + seconds)
            .formatted(.units(allowed: [.minutes, .seconds], width: .wide).locale(locale))
    }
}

extension FollowingDepartureDisplay {
    /// The following departure's time, without seconds.
    var label: LocalizedStringResource {
        switch self {
        case .cancelled: "Cancelled"
        case .atStation: "At station"
        case .now: "Now"
        case .inMinutes(let minutes): "\(minutes) min"
        case .atTime(let hour, let minute): "\(twoDigits(hour)):\(twoDigits(minute))"
        }
    }

    /// The secondary label Home shows under the next departure, for example "Next: 2 min".
    var nextLabel: LocalizedStringResource {
        "Next: \(label)"
    }
}

/// A number from 0 to 99 as two digits, zero padded.
private func twoDigits(_ value: Int) -> String {
    value < 10 ? "0\(value)" : "\(value)"
}

#Preview {
    let displays: [DepartureDisplay] = [
        .noService, .unavailable, .stale, .cancelled, .atStation, .now,
        .countdown(minutes: 4, seconds: 7), .atTime(hour: 7, minute: 5),
    ]
    let following: [FollowingDepartureDisplay] = [
        .cancelled, .atStation, .now, .inMinutes(2), .atTime(hour: 7, minute: 5),
    ]
    List {
        Section {
            ForEach(displays, id: \.self) { display in
                Text(display.label)
                    .accessibilityLabel(display.accessibilityLabel)
            }
        }
        Section {
            ForEach(following, id: \.self) { display in
                Text(display.nextLabel)
            }
        }
    }
}
