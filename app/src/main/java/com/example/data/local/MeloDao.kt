package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.EpisodeCommentEntity
import com.example.data.model.EpisodeStateEntity
import com.example.data.model.RewardTransactionEntity
import com.example.data.model.SeriesStateEntity
import com.example.data.model.WalletStateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MeloDao {
    @Query("SELECT * FROM series_state ORDER BY updatedAt DESC")
    fun observeSeriesStates(): Flow<List<SeriesStateEntity>>

    @Query("SELECT * FROM series_state WHERE seriesId = :seriesId LIMIT 1")
    suspend fun getSeriesState(seriesId: String): SeriesStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSeriesState(state: SeriesStateEntity)

    @Query("DELETE FROM series_state")
    suspend fun clearSeriesStates()

    @Query("SELECT * FROM episode_state ORDER BY updatedAt DESC")
    fun observeEpisodeStates(): Flow<List<EpisodeStateEntity>>

    @Query("SELECT * FROM episode_state WHERE episodeId = :episodeId LIMIT 1")
    suspend fun getEpisodeState(episodeId: String): EpisodeStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEpisodeState(state: EpisodeStateEntity)

    @Query("DELETE FROM episode_state")
    suspend fun clearEpisodeStates()

    @Query("SELECT * FROM episode_comments ORDER BY createdAt DESC")
    fun observeAllComments(): Flow<List<EpisodeCommentEntity>>

    @Query("SELECT COUNT(*) FROM episode_comments")
    suspend fun getCommentCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComments(comments: List<EpisodeCommentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComment(comment: EpisodeCommentEntity)

    @Query("DELETE FROM episode_comments WHERE id = :id")
    suspend fun deleteCommentById(id: Long)

    @Query("DELETE FROM episode_comments")
    suspend fun clearComments()

    // Wallet & Rewards
    @Query("SELECT * FROM wallet_state WHERE id = 1 LIMIT 1")
    fun observeWallet(): Flow<WalletStateEntity?>

    @Query("SELECT * FROM wallet_state WHERE id = 1 LIMIT 1")
    suspend fun getWallet(): WalletStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWallet(wallet: WalletStateEntity)

    @Query("DELETE FROM wallet_state")
    suspend fun clearWallet()

    @Query("SELECT * FROM reward_transactions ORDER BY createdAt DESC LIMIT 100")
    fun observeTransactions(): Flow<List<RewardTransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(tx: RewardTransactionEntity)

    @Query("DELETE FROM reward_transactions")
    suspend fun clearTransactions()
}
