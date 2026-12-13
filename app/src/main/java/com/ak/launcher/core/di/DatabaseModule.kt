package com.ak.launcher.core.di

import android.content.Context
import androidx.room.Room
import com.ak.launcher.core.database.AkDatabase
import com.ak.launcher.core.database.dao.AppLaunchStatDao
import com.ak.launcher.core.database.dao.CommandMacroDao
import com.ak.launcher.core.database.dao.CustomCommandDao
import com.ak.launcher.core.database.dao.HiddenAppDao
import com.ak.launcher.core.database.dao.HomeLayoutDao
import com.ak.launcher.core.database.dao.HomeWidgetDao
import com.ak.launcher.core.database.dao.LearnedWordDao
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

    @Provides
    @Singleton
    fun provideAkDatabase(
        @ApplicationContext context: Context,
    ): AkDatabase = Room.databaseBuilder(
        context,
        AkDatabase::class.java,
        "ak_launcher.db",
    )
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
}
