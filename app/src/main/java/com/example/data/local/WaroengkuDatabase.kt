package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        WarungProfileEntity::class,
        ProductEntity::class,
        CartItemEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class WaroengkuDatabase : RoomDatabase() {
    abstract fun dao(): WaroengkuDao

    companion object {
        @Volatile
        private var INSTANCE: WaroengkuDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN pricePcs INTEGER")
                db.execSQL("ALTER TABLE products ADD COLUMN priceRenceng INTEGER")
                db.execSQL("ALTER TABLE products ADD COLUMN priceDus INTEGER")
                db.execSQL("UPDATE products SET pricePcs = price WHERE pricePcs IS NULL")
                db.execSQL("ALTER TABLE cart_items ADD COLUMN unit TEXT NOT NULL DEFAULT 'pcs'")
            }
        }

        fun getInstance(context: Context): WaroengkuDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WaroengkuDatabase::class.java,
                    "waroengku.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
