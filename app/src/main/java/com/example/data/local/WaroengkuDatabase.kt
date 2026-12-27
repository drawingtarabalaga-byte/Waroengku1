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
    version = 5,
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

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN priceLiterQuarter INTEGER")
                db.execSQL("ALTER TABLE products ADD COLUMN priceLiterHalf INTEGER")
                db.execSQL("ALTER TABLE products ADD COLUMN priceLiterThreeQuarter INTEGER")
                db.execSQL("ALTER TABLE products ADD COLUMN priceLiterOne INTEGER")
                db.execSQL("ALTER TABLE products ADD COLUMN priceKgQuarter INTEGER")
                db.execSQL("ALTER TABLE products ADD COLUMN priceKgHalf INTEGER")
                db.execSQL("ALTER TABLE products ADD COLUMN priceKgThreeQuarter INTEGER")
                db.execSQL("ALTER TABLE products ADD COLUMN priceKgOne INTEGER")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN priceSlop INTEGER")
                db.execSQL("ALTER TABLE products ADD COLUMN pricePack INTEGER")
                db.execSQL("ALTER TABLE products ADD COLUMN priceBks INTEGER")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN priceHet INTEGER")
                db.execSQL("ALTER TABLE products ADD COLUMN priceGantung INTEGER")
                db.execSQL("ALTER TABLE products ADD COLUMN priceKarung INTEGER")
            }
        }

        fun getInstance(context: Context): WaroengkuDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WaroengkuDatabase::class.java,
                    "waroengku.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
