package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [HouseProjectEntity::class], version = 1, exportSchema = false)
abstract class HouseDatabase : RoomDatabase() {
    abstract fun projectDao(): HouseProjectDao

    companion object {
        @Volatile
        private var INSTANCE: HouseDatabase? = null

        fun getInstance(context: Context): HouseDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    HouseDatabase::class.java,
                    "house_designer_db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
