package com.secondbrain.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [ItemEntity::class, ItemFtsEntity::class],
  version = 1,
  exportSchema = true,
)
abstract class SecondBrainDatabase : RoomDatabase() {
  abstract fun itemDao(): ItemDao

  companion object {
    private const val DB_NAME = "second-brain.db"

    @Volatile
    private var instance: SecondBrainDatabase? = null

    fun getInstance(context: Context): SecondBrainDatabase =
      instance ?: synchronized(this) {
        instance ?: Room.databaseBuilder(
          context.applicationContext,
          SecondBrainDatabase::class.java,
          DB_NAME,
        )
          .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
          .build()
          .also { instance = it }
      }
  }
}
