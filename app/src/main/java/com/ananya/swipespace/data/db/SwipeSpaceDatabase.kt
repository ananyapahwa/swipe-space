package com.ananya.swipespace.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * The app's only database, stored privately in the app's own folder (never in the gallery).
 * When a future version changes a table, bump [version] and add a migration, using the schema
 * files Room writes to app/schemas/.
 */
@Database(entities = [DecisionEntity::class], version = 1, exportSchema = true)
abstract class SwipeSpaceDatabase : RoomDatabase() {
    abstract fun decisionDao(): DecisionDao

    companion object {
        fun create(context: Context): SwipeSpaceDatabase =
            Room.databaseBuilder(context, SwipeSpaceDatabase::class.java, "swipespace.db").build()
    }
}
