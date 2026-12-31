package de.weightbook.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [ProfileEntity::class, WeightEntryEntity::class],
    version = 2,
    exportSchema = false
)
abstract class WeightBookDatabase : RoomDatabase() {
    abstract fun dao(): WeightBookDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE profiles ADD COLUMN showBmi INTEGER NOT NULL DEFAULT 1")
            }
        }

        fun build(context: Context): WeightBookDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                WeightBookDatabase::class.java,
                "weightbook.db"
            )
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
