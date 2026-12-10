package com.calmted.biblebyheart.data

/**
 * The one rule for which tags the app shows: a tag lives while a live passage carries it. The swipe
 * tag is the only other one, as it has to be there, even empty, for a swipe to put passages on it.
 * Every place that lists or offers tags (the passage editor, the swipe tag choice, the tags page,
 * the train mode editor) starts from these, so a tag no passage uses any longer is gone from all of
 * them at once. Such a tag stays stored, unseen, and is never deleted here: a later sync must not
 * lose a tag a passage on another phone still carries. Typing its name again puts it back.
 * The archive tag is among these when a passage carries it; each place leaves it out itself.
 */
object LiveTags {
    /** The live tags among [tags], in their stored order; pure, so it is tested without a database. */
    fun of(tags: List<Tag>, passages: List<Passage>, swipeTagId: String?): List<Tag> {
        val carried = passages.filter { !it.deleted }.flatMapTo(HashSet()) { it.tagIds }
        return tags.filter { !it.deleted && (it.id in carried || it.id == swipeTagId) }
    }

    /** [of] for what [parts] hold, named as [TagNames] shows them with the built-in tag's [selectedName]. Disk work: run it through [Storage]. */
    fun of(parts: Storage.Parts, selectedName: String): List<Tag> =
        TagNames.shown(of(parts.tags.all(), parts.passages.all(), parts.settings.read().swipeTagId), selectedName)
}
