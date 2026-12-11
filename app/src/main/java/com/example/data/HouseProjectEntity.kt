package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "house_projects")
data class HouseProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val areaSqFt: Float,
    val floorCount: Int,
    val payloadJson: String,
    val updatedAt: Long = System.currentTimeMillis()
)
