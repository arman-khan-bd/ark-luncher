package com.ak.launcher.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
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
import com.ak.launcher.core.database.entity.AppLaunchStatEntity
import com.ak.launcher.core.database.entity.AppNotificationRuleEntity
import com.ak.launcher.core.database.entity.CommandMacroEntity
import com.ak.launcher.core.database.entity.CustomCommandEntity
import com.ak.launcher.core.database.entity.HiddenAppEntity
import com.ak.launcher.core.database.entity.HomeFolderEntity
import com.ak.launcher.core.database.entity.HomeTileEntity
import com.ak.launcher.core.database.entity.HomeWidgetEntity
import com.ak.launcher.core.database.entity.LearnedWordEntity
import com.ak.launcher.core.database.entity.NotificationHistoryEntity
import com.ak.launcher.core.database.entity.PinnedAppEntity
import com.ak.launcher.core.database.entity.QuickNoteEntity

@Database(
    entities = [
        PinnedAppEntity::class,
        LearnedWordEntity::class,
        HomeTileEntity::class,
        HomeFolderEntity::class,
        HiddenAppEntity::class,
        AppLaunchStatEntity::class,
        HomeWidgetEntity::class,
        QuickNoteEntity::class,
        CustomCommandEntity::class,
        CommandMacroEntity::class,
        NotificationHistoryEntity::class,
        AppNotificationRuleEntity::class,
    ],
    version = 8,
    exportSchema = false,
)
abstract class AkDatabase : RoomDatabase() {
    abstract fun pinnedAppDao(): PinnedAppDao
    abstract fun learnedWordDao(): LearnedWordDao
    abstract fun homeLayoutDao(): HomeLayoutDao
    abstract fun hiddenAppDao(): HiddenAppDao
    abstract fun appLaunchStatDao(): AppLaunchStatDao
    abstract fun homeWidgetDao(): HomeWidgetDao
    abstract fun customCommandDao(): CustomCommandDao
    abstract fun commandMacroDao(): CommandMacroDao
    abstract fun notificationHistoryDao(): NotificationHistoryDao
    abstract fun appNotificationRuleDao(): AppNotificationRuleDao
}
