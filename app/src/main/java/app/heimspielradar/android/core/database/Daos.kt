package app.heimspielradar.android.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface MatchCacheDao {

    @Query("SELECT * FROM matches_cache ORDER BY kickoffDate ASC, kickoffTime ASC, id ASC")
    fun observeAll(): Flow<List<CachedMatchEntity>>

    @Query("SELECT * FROM matches_cache ORDER BY kickoffDate ASC, kickoffTime ASC, id ASC")
    suspend fun getAll(): List<CachedMatchEntity>

    @Query("SELECT * FROM matches_cache WHERE id = :id LIMIT 1")
    suspend fun getById(id: Int): CachedMatchEntity?

    @Query("DELETE FROM matches_cache")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(matches: List<CachedMatchEntity>)

    @Transaction
    suspend fun replaceAll(matches: List<CachedMatchEntity>) {
        deleteAll()
        if (matches.isNotEmpty()) {
            insertAll(matches)
        }
    }

    @Query("SELECT * FROM cache_meta WHERE `key` = 'masterpool' LIMIT 1")
    suspend fun getMeta(): CacheMetaEntity?

    @Query("SELECT * FROM cache_meta WHERE `key` = 'masterpool' LIMIT 1")
    fun observeMeta(): Flow<CacheMetaEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeta(meta: CacheMetaEntity)
}

@Dao
interface FollowedTeamDao {

    @Query("SELECT * FROM followed_teams ORDER BY createdAtEpochMs DESC, name ASC")
    fun observeAll(): Flow<List<FollowedTeamEntity>>

    @Query("SELECT teamId FROM followed_teams ORDER BY createdAtEpochMs DESC")
    fun observeIds(): Flow<List<Int>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FollowedTeamEntity)

    @Query("DELETE FROM followed_teams WHERE teamId = :teamId")
    suspend fun deleteById(teamId: Int)
}

@Dao
interface MatchReminderDao {

    @Query("SELECT * FROM match_reminders ORDER BY triggerAtEpochMs ASC")
    fun observeAll(): Flow<List<MatchReminderEntity>>

    @Query("SELECT * FROM match_reminders WHERE matchId = :matchId LIMIT 1")
    fun observeByMatchId(matchId: Int): Flow<MatchReminderEntity?>

    @Query("SELECT * FROM match_reminders ORDER BY triggerAtEpochMs ASC")
    suspend fun getAll(): List<MatchReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: MatchReminderEntity)

    @Query("DELETE FROM match_reminders WHERE matchId = :matchId")
    suspend fun deleteByMatchId(matchId: Int)
}
