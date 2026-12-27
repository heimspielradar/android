package app.heimspielradar.android.core.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        CachedMatchEntity::class,
        CacheMetaEntity::class,
        FollowedTeamEntity::class,
        MatchReminderEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class HeimspielRadarDatabase : RoomDatabase() {
    abstract fun matchCacheDao(): MatchCacheDao
    abstract fun followedTeamDao(): FollowedTeamDao
    abstract fun matchReminderDao(): MatchReminderDao

    companion object {
        const val DATABASE_NAME: String = "heimspielradar.db"
    }
}
