package com.calmted.biblebyheart.data

/**
 * A database's tables, described as the ordered list of migrations that builds them. The
 * schema version is the number of migrations: a fresh install runs all of them, an older
 * database runs only those after its own version. A migration, once shipped, never changes;
 * a change to the tables is a migration added at the end.
 */
class Schema(val migrations: List<Migration>) {
    val version: Int get() = migrations.size

    /**
     * The migrations a database at [current] still needs, each with the version it brings the
     * database to. A database newer than this schema was written by a later app version and
     * is refused, because running this version's code on it could damage it.
     */
    fun pendingFrom(current: Int): List<Pair<Int, Migration>> {
        require(current >= 0) { "a database version is never negative: $current" }
        if (current > version) throw NewerDatabaseException(current, version)
        return migrations.drop(current).mapIndexed { index, migration -> current + index + 1 to migration }
    }

    /** This schema as it stood at [version]: its first [version] migrations. */
    fun upTo(version: Int): Schema {
        require(version in 0..this.version) { "no version $version in a schema of ${this.version}" }
        return Schema(migrations.take(version))
    }
}

/**
 * One step of a [Schema]: SQL statements run together, all or none. Each statement is its own
 * argument: sqlite runs only the first statement of a string.
 */
class Migration(vararg statements: String) {
    val statements: List<String> = statements.toList()
}

class NewerDatabaseException(val found: Int, val known: Int) :
    IllegalStateException("database version $found is newer than this app's schema version $known")
