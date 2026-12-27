import Foundation

/// Ids of the app's records. An id is random, made on the device that creates the record and
/// never changed, so records made on two phones never collide when they are synced. Lowercase,
/// as Android writes them.
public enum RecordId {
    public static func random() -> String { UUID().uuidString.lowercased() }
}
