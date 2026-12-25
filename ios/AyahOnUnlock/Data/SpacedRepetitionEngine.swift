import Foundation

enum MemorizationState: String, Codable, Sendable, CaseIterable {
    case new = "NEW"
    case learning = "LEARNING"
    case reviewing = "REVIEWING"
    case memorized = "MEMORIZED"

    var label: String {
        switch self {
        case .new: "New"
        case .learning: "Learning"
        case .reviewing: "Reviewing"
        case .memorized: "Memorized"
        }
    }
}

enum RecallQuality: String, Codable, Sendable, CaseIterable {
    case again = "AGAIN"
    case hard = "HARD"
    case good = "GOOD"
    case easy = "EASY"

    var label: String {
        switch self {
        case .again: "Again"
        case .hard: "Hard"
        case .good: "Good"
        case .easy: "Easy"
        }
    }
}

struct MemorizationCard: Codable, Sendable, Identifiable, Equatable {
    var id: String
    var surahNumber: Int
    var startAyah: Int
    var endAyah: Int
    var state: MemorizationState = .new
    var easeFactor: Double = 2.5
    var intervalDays: Int = 0
    var repetitions: Int = 0
    var lastReviewMs: Int64 = 0
    var nextReviewMs: Int64 = 0
    var difficulty: Int = 2

    var rangeLabel: String {
        startAyah == endAyah ? "\(surahNumber):\(startAyah)" : "\(surahNumber):\(startAyah)–\(endAyah)"
    }
}

enum SpacedRepetitionEngine {
    static let minEaseFactor = 1.3
    static let millisPerDay: Int64 = 86_400_000
    static let againRetryDelayMs: Int64 = 10 * 60_000
    private static let memorizedThresholdDays = 21

    static func review(card: MemorizationCard, quality: RecallQuality, nowMs: Int64) -> MemorizationCard {
        let qScore: Double = switch quality {
        case .again: 1
        case .hard: 3
        case .good: 4
        case .easy: 5
        }
        let delta = 0.1 - (5 - qScore) * (0.08 + (5 - qScore) * 0.02)
        let newEase = max(minEaseFactor, card.easeFactor + delta)
        var updated = card
        updated.easeFactor = newEase
        updated.lastReviewMs = nowMs

        switch quality {
        case .again:
            updated.state = .learning
            updated.intervalDays = 0
            updated.repetitions = 0
            updated.nextReviewMs = nowMs + againRetryDelayMs
            updated.difficulty = min(5, max(1, card.difficulty + 1))

        case .hard:
            let nextReps = card.repetitions == 0 ? 1 : card.repetitions + 1
            let nextInterval: Int
            if card.repetitions == 0 {
                nextInterval = 1
            } else if card.intervalDays <= 1 {
                nextInterval = 2
            } else {
                nextInterval = max(card.intervalDays + 1, Int((Double(card.intervalDays) * 1.2).rounded()))
            }
            updated.repetitions = nextReps
            updated.intervalDays = nextInterval
            updated.nextReviewMs = nowMs + Int64(nextInterval) * millisPerDay
            updated.state = nextInterval >= memorizedThresholdDays ? .memorized : (nextReps <= 1 ? .learning : .reviewing)

        case .good:
            let nextReps = card.repetitions + 1
            let nextInterval: Int
            if nextReps == 1 {
                nextInterval = 1
            } else if nextReps == 2 {
                nextInterval = 6
            } else {
                nextInterval = max(card.intervalDays + 1, Int((Double(card.intervalDays) * newEase).rounded()))
            }
            updated.repetitions = nextReps
            updated.intervalDays = nextInterval
            updated.nextReviewMs = nowMs + Int64(nextInterval) * millisPerDay
            updated.state = nextInterval >= memorizedThresholdDays ? .memorized : (nextReps == 1 ? .learning : .reviewing)

        case .easy:
            let nextReps = card.repetitions + 1
            let nextInterval: Int
            if nextReps == 1 {
                nextInterval = 4
            } else if nextReps == 2 {
                nextInterval = 10
            } else {
                nextInterval = max(card.intervalDays + 2, Int((Double(card.intervalDays) * newEase * 1.3).rounded()))
            }
            updated.repetitions = nextReps
            updated.intervalDays = nextInterval
            updated.nextReviewMs = nowMs + Int64(nextInterval) * millisPerDay
            updated.state = nextInterval >= memorizedThresholdDays ? .memorized : .reviewing
            updated.difficulty = min(5, max(1, card.difficulty - 1))
        }
        return updated
    }

    static func isDue(_ card: MemorizationCard, nowMs: Int64) -> Bool {
        if card.state == .new { return true }
        return nowMs >= card.nextReviewMs
    }

    static func compactPreview(card: MemorizationCard, quality: RecallQuality, nowMs: Int64) -> String {
        let next = review(card: card, quality: quality, nowMs: nowMs)
        let delta = next.nextReviewMs - nowMs
        if next.intervalDays <= 0 && delta > 0 && delta <= 3_600_000 {
            return "\(max(1, delta / 60_000))m"
        }
        return next.intervalDays <= 0 ? "<1d" : "\(next.intervalDays)d"
    }
}
