package app.bekindrewind.feature.library.data.db

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
internal interface TapeDao {
  @Query("SELECT * FROM tape ORDER BY addedAt DESC")
  fun observeAll(): Flow<List<TapeEntity>>

  @Upsert
  suspend fun upsert(tape: TapeEntity)

  @Query("UPDATE tape SET name = :name WHERE id = :id")
  suspend fun rename(
    id: String,
    name: String,
  )

  @Query("DELETE FROM tape WHERE id = :id")
  suspend fun delete(id: String)
}
