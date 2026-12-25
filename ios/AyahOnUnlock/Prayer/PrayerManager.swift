import Adhan
import CoreLocation
import Foundation

enum PrayerCalcMethod: String, CaseIterable, Identifiable, Codable {
    case muslimWorldLeague
    case egyptian
    case karachi
    case ummAlQura
    case dubai
    case qatar
    case kuwait
    case moonsightingCommittee
    case singapore
    case northAmerica

    var id: String { rawValue }

    var label: String {
        switch self {
        case .muslimWorldLeague: "Muslim World League"
        case .egyptian: "Egyptian General Authority"
        case .karachi: "Karachi"
        case .ummAlQura: "Umm al-Qura, Makkah"
        case .dubai: "Dubai / UAE"
        case .qatar: "Qatar"
        case .kuwait: "Kuwait"
        case .moonsightingCommittee: "Moonsighting Committee"
        case .singapore: "Singapore"
        case .northAmerica: "North America (ISNA)"
        }
    }

    var params: CalculationParameters {
        switch self {
        case .muslimWorldLeague: CalculationMethod.muslimWorldLeague.params
        case .egyptian: CalculationMethod.egyptian.params
        case .karachi: CalculationMethod.karachi.params
        case .ummAlQura: CalculationMethod.ummAlQura.params
        case .dubai: CalculationMethod.dubai.params
        case .qatar: CalculationMethod.qatar.params
        case .kuwait: CalculationMethod.kuwait.params
        case .moonsightingCommittee: CalculationMethod.moonsightingCommittee.params
        case .singapore: CalculationMethod.singapore.params
        case .northAmerica: CalculationMethod.northAmerica.params
        }
    }
}

struct PrayerSlot: Identifiable, Sendable {
    let name: String
    let time: Date
    var id: String { name }
}

@Observable
@MainActor
final class PrayerManager: NSObject, CLLocationManagerDelegate {
    var latitude: Double? {
        didSet {
            if let latitude { UserDefaults.standard.set(latitude, forKey: "prayer_lat") }
            else { UserDefaults.standard.removeObject(forKey: "prayer_lat") }
        }
    }
    var longitude: Double? {
        didSet {
            if let longitude { UserDefaults.standard.set(longitude, forKey: "prayer_lon") }
            else { UserDefaults.standard.removeObject(forKey: "prayer_lon") }
        }
    }
    var method: PrayerCalcMethod = .muslimWorldLeague {
        didSet { UserDefaults.standard.set(method.rawValue, forKey: "prayer_method") }
    }
    var useHanafi: Bool = false {
        didSet { UserDefaults.standard.set(useHanafi, forKey: "prayer_hanafi") }
    }
    var locationLabel: String?
    var headingDegrees: Double = 0
    var statusNote: String?

    private let manager = CLLocationManager()

    override init() {
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyKilometer
        if UserDefaults.standard.object(forKey: "prayer_lat") != nil,
           UserDefaults.standard.object(forKey: "prayer_lon") != nil {
            self.latitude = UserDefaults.standard.double(forKey: "prayer_lat")
            self.longitude = UserDefaults.standard.double(forKey: "prayer_lon")
        }
        if let raw = UserDefaults.standard.string(forKey: "prayer_method"),
           let m = PrayerCalcMethod(rawValue: raw) {
            self.method = m
        }
        self.useHanafi = UserDefaults.standard.bool(forKey: "prayer_hanafi")
    }

    var hasLocation: Bool { latitude != nil && longitude != nil }

    func requestLocation() {
        statusNote = "Requesting location…"
        manager.requestWhenInUseAuthorization()
        manager.requestLocation()
        if CLLocationManager.headingAvailable() {
            manager.startUpdatingHeading()
        }
    }

    func setManualCoordinates(lat: Double, lon: Double, label: String?) {
        latitude = lat
        longitude = lon
        locationLabel = label
        statusNote = nil
    }

    func startHeading() {
        if CLLocationManager.headingAvailable() {
            manager.startUpdatingHeading()
        }
    }

    func stopHeading() {
        manager.stopUpdatingHeading()
    }

    func todaySlots(for date: Date = .now) -> [PrayerSlot] {
        guard let latitude, let longitude else { return [] }
        let cal = Calendar(identifier: .gregorian)
        let components = cal.dateComponents([.year, .month, .day], from: date)
        let coords = Coordinates(latitude: latitude, longitude: longitude)
        var params = method.params
        params.madhab = useHanafi ? .hanafi : .shafi
        guard let times = PrayerTimes(coordinates: coords, date: components, calculationParameters: params) else {
            return []
        }
        return [
            PrayerSlot(name: "Fajr", time: times.fajr),
            PrayerSlot(name: "Sunrise", time: times.sunrise),
            PrayerSlot(name: "Dhuhr", time: times.dhuhr),
            PrayerSlot(name: "Asr", time: times.asr),
            PrayerSlot(name: "Maghrib", time: times.maghrib),
            PrayerSlot(name: "Isha", time: times.isha)
        ]
    }

    func nextPrayer(now: Date = .now) -> PrayerSlot? {
        let slots = todaySlots(for: now).filter { $0.name != "Sunrise" }
        return slots.first { $0.time > now }
    }

    var qiblaBearing: Double? {
        guard let latitude, let longitude else { return nil }
        let coords = Coordinates(latitude: latitude, longitude: longitude)
        return Qibla(coordinates: coords).direction
    }

    static func hijriString(for date: Date = .now) -> String {
        let cal = Calendar(identifier: .islamicUmmAlQura)
        let formatter = DateFormatter()
        formatter.calendar = cal
        formatter.dateFormat = "d MMMM, y"
        formatter.locale = Locale(identifier: "en_US")
        return formatter.string(from: date)
    }

    static func gregorianString(for date: Date = .now) -> String {
        let formatter = DateFormatter()
        formatter.dateFormat = "EEE, d MMM yyyy"
        return formatter.string(from: date)
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let loc = locations.last else { return }
        Task { @MainActor in
            self.latitude = loc.coordinate.latitude
            self.longitude = loc.coordinate.longitude
            self.statusNote = nil
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateHeading newHeading: CLHeading) {
        let deg = newHeading.trueHeading >= 0 ? newHeading.trueHeading : newHeading.magneticHeading
        Task { @MainActor in
            self.headingDegrees = deg
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        Task { @MainActor in
            self.statusNote = error.localizedDescription
        }
    }
}
