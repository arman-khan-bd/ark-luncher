package com.ak.launcher.core.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.ak.launcher.core.database.AkDatabase
import com.ak.launcher.core.database.dao.AppLaunchStatDao
import com.ak.launcher.core.database.dao.AppNotificationRuleDao
import com.ak.launcher.core.database.dao.CommandMacroDao
import com.ak.launcher.core.database.dao.CustomCommandDao
import com.ak.launcher.core.database.dao.HiddenAppDao
import com.ak.launcher.core.database.dao.HomeLayoutDao
import com.ak.launcher.core.database.dao.HomeWidgetDao
import com.ak.launcher.core.database.dao.LearnedWordDao
import com.ak.launcher.core.database.dao.NotificationHistoryDao
import com.ak.launcher.core.database.dao.PinnedAppDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    private val MIGRATION_7_8 = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `notification_history` (
                    `historyKey` TEXT NOT NULL,
                    `notificationKey` TEXT NOT NULL,
                    `packageName` TEXT NOT NULL,
                    `appName` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `subText` TEXT NOT NULL,
                    `bodyText` TEXT NOT NULL,
                    `isConversation` INTEGER NOT NULL,
                    `isOngoing` INTEGER NOT NULL,
                    `isSilent` INTEGER NOT NULL,
                    `postedAtMs` INTEGER NOT NULL,
                    `updatedAtMs` INTEGER NOT NULL,
                    `removedAtMs` INTEGER NOT NULL,
                    `status` TEXT NOT NULL,
                    PRIMARY KEY(`historyKey`)
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `app_notification_rules` (
                    `packageName` TEXT NOT NULL,
                    `appName` TEXT NOT NULL,
                    `isPinned` INTEGER NOT NULL,
                    `isHidden` INTEGER NOT NULL,
                    `updatedAtMs` INTEGER NOT NULL,
                    PRIMARY KEY(`packageName`)
                )
                """.trimIndent(),
            )
        }
    }

    @Provides
    @Singleton
    fun provideAkDatabase(
        @ApplicationContext context: Context,
    ): AkDatabase = Room.databaseBuilder(
        context,
        AkDatabase::class.java,
        "ak_launcher.db",
    )
        .addMigrations(MIGRATION_7_8)
        .fallbackToDestructiveMigration(dropAllTables = true)
        .build()

    @Provides
    fun providePinnedAppDao(database: AkDatabase): PinnedAppDao = database.pinnedAppDao()

    @Provides
    fun provideLearnedWordDao(database: AkDatabase): LearnedWordDao = database.learnedWordDao()

    @Provides
    fun provideHomeLayoutDao(database: AkDatabase): HomeLayoutDao = database.homeLayoutDao()

    @Provides
    fun provideHomeWidgetDao(database: AkDatabase): HomeWidgetDao = database.homeWidgetDao()

    @Provides
    fun provideHiddenAppDao(database: AkDatabase): HiddenAppDao = database.hiddenAppDao()

    @Provides
    fun provideAppLaunchStatDao(database: AkDatabase): AppLaunchStatDao = database.appLaunchStatDao()

    @Provides
    fun provideCustomCommandDao(database: AkDatabase): CustomCommandDao = database.customCommandDao()

    @Provides
    fun provideCommandMacroDao(database: AkDatabase): CommandMacroDao = database.commandMacroDao()

    @Provides
    fun provideNotificationHistoryDao(database: AkDatabase): NotificationHistoryDao =
        database.notificationHistoryDao()

    @Provides
    fun provideAppNotificationRuleDao(database: AkDatabase): AppNotificationRuleDao =
        database.appNotificationRuleDao()
}
