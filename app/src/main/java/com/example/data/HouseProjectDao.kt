package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HouseProjectDao {
    @Query("SELECT * FROM house_projects ORDER BY updatedAt DESC")
    fun getAllProjects(): Flow<List<HouseProjectEntity>>

    @Query("SELECT * FROM house_projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): HouseProjectEntity?

    @Query("SELECT * FROM house_projects ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getLatestProject(): HouseProjectEntity?

    @Query("SELECT COUNT(*) FROM house_projects")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(project: HouseProjectEntity): Long

    @Query("UPDATE house_projects SET name = :newName, updatedAt = :updatedAt WHERE id = :id")
    suspend fun rename(id: Long, newName: String, updatedAt: Long)

    @Query("DELETE FROM house_projects WHERE id = :id")
    suspend fun deleteById(id: Long)
}
