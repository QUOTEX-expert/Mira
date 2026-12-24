package com.mira.companion
import android.content.Context
import androidx.room.*

@Entity data class Note(@PrimaryKey(autoGenerate = true) val id: Long = 0, val kind: String, val text: String)

@Dao interface NoteDao {
    @Query("SELECT * FROM Note ORDER BY id") suspend fun all(): List<Note>
    @Insert suspend fun add(n: Note)
    @Delete suspend fun delete(n: Note)
    @Query("DELETE FROM Note WHERE kind != 'memory'") suspend fun clearChat()
}

@Database(entities = [Note::class], version = 1, exportSchema = false)
abstract class Db : RoomDatabase() {
    abstract fun notes(): NoteDao
    companion object {
        @Volatile private var db: Db? = null
        fun get(c: Context) = db ?: synchronized(this) {
            db ?: Room.databaseBuilder(c.applicationContext, Db::class.java, "mira.db").build().also { db = it }
        }
    }
}
