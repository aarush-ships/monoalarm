package com.aarush.monoalarm.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [AlarmEntity::class], version = 1, exportSchema = true)
abstract class AlarmDatabase : RoomDatabase() {
    abstract fun alarmDao(): AlarmDao

    companion object {
        @Volatile
        private var instance: AlarmDatabase? = null

        fun get(context: Context): AlarmDatabase =
            instance ?: synchronized(this) {
                instance ?: buildDb(context).also { instance = it }
            }

        private fun buildDb(context: Context): AlarmDatabase {
            val deCtx = context.applicationContext.createDeviceProtectedStorageContext()
            return Room.databaseBuilder(deCtx, AlarmDatabase::class.java, "monoalarm.db")
                // No destructive fallback: losing alarms on update means missed alarms.
                // Add a Migration for every future version bump.
                .build()
        }
    }
}
