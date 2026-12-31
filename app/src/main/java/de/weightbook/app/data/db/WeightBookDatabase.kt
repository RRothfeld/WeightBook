package de.weightbook.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ProfileEntity::class, WeightEntryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class WeightBookDatabase : RoomDatabase() {
    abstract fun dao(): WeightBookDao

    companion object {
        fun build(context: Context): WeightBookDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                WeightBookDatabase::class.java,
                "weightbook.db"
            ).build()
    }
}
