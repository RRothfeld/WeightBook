package de.weightbook.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [ProfileEntity::class, WeightEntryEntity::class],
    version = 3,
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

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE profiles ADD COLUMN chartRange TEXT NOT NULL DEFAULT 'DAYS_30'")
                db.execSQL("ALTER TABLE profiles ADD COLUMN chartMode TEXT NOT NULL DEFAULT 'POINTS'")
                db.execSQL("ALTER TABLE profiles ADD COLUMN averageBucket TEXT NOT NULL DEFAULT 'DAY'")
                db.execSQL("ALTER TABLE profiles ADD COLUMN chartXAxisScale TEXT NOT NULL DEFAULT 'TIME_PROPORTIONAL'")
                db.execSQL("ALTER TABLE profiles ADD COLUMN showBmiZone INTEGER NOT NULL DEFAULT 1")
            }
        }

        fun build(context: Context): WeightBookDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                WeightBookDatabase::class.java,
                "weightbook.db"
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}
