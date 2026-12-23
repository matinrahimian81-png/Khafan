package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        MemberEntity::class,
        ProgramEntity::class,
        ProgramRegistrationEntity::class,
        ShiftEntity::class,
        NoticeEntity::class,
        BaseProfileEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class BasijDatabase : RoomDatabase() {
    abstract fun basijDao(): BasijDao

    companion object {
        @Volatile
        private var INSTANCE: BasijDatabase? = null

        fun getInstance(context: Context): BasijDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BasijDatabase::class.java,
                    "basij_base_db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
