package com.ryan.minigames.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.ryan.minigames.data.dao.BlockPuzzleDao
import com.ryan.minigames.data.dao.SudokuDao
import com.ryan.minigames.data.dao.WordleDao
import com.ryan.minigames.data.entity.BlockPuzzleGameEntity
import com.ryan.minigames.data.entity.SudokuGameEntity
import com.ryan.minigames.data.entity.WordleGameEntity

@Database(
    entities = [
        WordleGameEntity::class,
        SudokuGameEntity::class,
        BlockPuzzleGameEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class MiniGamesDatabase : RoomDatabase() {
    abstract fun wordleDao(): WordleDao
    abstract fun sudokuDao(): SudokuDao
    abstract fun blockPuzzleDao(): BlockPuzzleDao

    companion object {
        @Volatile
        private var INSTANCE: MiniGamesDatabase? = null

        fun getDatabase(context: Context): MiniGamesDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    MiniGamesDatabase::class.java,
                    "mini_games_database"
                ).fallbackToDestructiveMigration().build()
                INSTANCE = instance
                instance
            }
        }
    }
}
