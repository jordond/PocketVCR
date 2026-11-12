package app.bekindrewind.feature.library.data.db

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
internal interface TapeDao {
  @Query("SELECT * FROM tape ORDER BY addedAt DESC")
  fun observeAll(): Flow<List<TapeEntity>>

  @Query("SELECT * FROM tape WHERE id = :id")
  fun observe(id: String): Flow<TapeEntity?>

  @Query("SELECT * FROM tape WHERE video = :video LIMIT 1")
  suspend fun findByVideo(video: String): TapeEntity?

  @Upsert
  suspend fun upsert(tape: TapeEntity)

  @Query("UPDATE tape SET name = :name, sleeve = :sleeve WHERE id = :id")
  suspend fun relabel(
    id: String,
    name: String?,
    sleeve: String,
  )

  @Query("UPDATE tape SET recordedAt = :recordedAt WHERE id = :id")
  suspend fun setRecordedAt(
    id: String,
    recordedAt: Long,
  )

  @Query("SELECT COUNT(*) FROM tape")
  suspend fun count(): Int

  @Query("UPDATE tape SET look = :look WHERE id = :id")
  suspend fun setLook(
    id: String,
    look: String,
  )

  @Query("UPDATE tape SET lastPlayedAt = :playedAt, ejectedRewound = 0 WHERE id = :id")
  suspend fun markPlayed(
    id: String,
    playedAt: Long,
  )

  @Query("UPDATE tape SET ejectedRewound = :rewound WHERE id = :id")
  suspend fun markEjected(
    id: String,
    rewound: Boolean,
  )

  @Query("DELETE FROM tape WHERE id = :id")
  suspend fun delete(id: String)
}
