package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        WarungProfileEntity::class,
        ProductEntity::class,
        CartItemEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class WaroengkuDatabase : RoomDatabase() {
    abstract fun dao(): WaroengkuDao

    companion object {
        @Volatile
        private var INSTANCE: WaroengkuDatabase? = null

        fun getInstance(context: Context): WaroengkuDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WaroengkuDatabase::class.java,
                    "waroengku.db"
                ).build().also { INSTANCE = it }
            }
    }
}
