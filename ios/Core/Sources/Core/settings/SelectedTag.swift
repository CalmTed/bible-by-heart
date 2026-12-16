import Foundation

/// The built-in tag «Selected», made once on the device's first start, and the list's swipe tag
/// from then on, unless a swipe tag was already set (a person's own choice or a moved one).
public enum SelectedTag {
    /// Makes the tag named `name` unless this device already made it, and sets it as the swipe
    /// tag where none is set; returns whether it was made now. Disk work: run it through `Storage`.
    @discardableResult
    public static func ensure(
        _ parts: Storage.Parts,
        name: String,
        now: Int64,
        newId: () -> String = RecordId.random
    ) throws -> Bool {
        try parts.inTransaction {
            if try parts.device.selectedTagMadeAt() != nil { return false }
            let tag = try parts.tags.save(Tag(id: newId(), updatedAt: 0, name: name))
            var settings = try parts.settings.read()
            if settings.swipeTagId == nil {
                settings.swipeTagId = tag.id
                try parts.settings.save(settings)
            }
            try parts.device.setSelectedTagMadeAt(now)
            return true
        }
    }
}
