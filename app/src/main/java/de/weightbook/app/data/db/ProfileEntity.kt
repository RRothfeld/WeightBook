package de.weightbook.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val heightCm: Double? = null,
    val targetWeightKg: Double? = null,
    val showBmi: Boolean = true,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)
