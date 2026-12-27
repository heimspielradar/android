package app.heimspielradar.android.core.database

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
    ): HeimspielRadarDatabase = Room.databaseBuilder(
        context,
        HeimspielRadarDatabase::class.java,
        HeimspielRadarDatabase.DATABASE_NAME,
    )
        .fallbackToDestructiveMigration()
        .build()

    @Provides
    fun provideMatchCacheDao(database: HeimspielRadarDatabase): MatchCacheDao =
        database.matchCacheDao()

    @Provides
    fun provideFollowedTeamDao(database: HeimspielRadarDatabase): FollowedTeamDao =
        database.followedTeamDao()

    @Provides
    fun provideMatchReminderDao(database: HeimspielRadarDatabase): MatchReminderDao =
        database.matchReminderDao()
}
