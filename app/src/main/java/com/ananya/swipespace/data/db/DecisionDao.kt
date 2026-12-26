package com.ananya.swipespace.data.db

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * The SQL that reads and writes decisions. Room checks every query here when the app is built,
 * so a typo in a column name is a build error, not a crash on the user's phone.
 */
@Dao
interface DecisionDao {
    @Upsert
    suspend fun upsert(decision: DecisionEntity)

    @Query("DELETE FROM decisions WHERE mediaId = :mediaId")
    suspend fun delete(mediaId: Long)

    @Query("DELETE FROM decisions WHERE mediaId IN (:mediaIds)")
    suspend fun deleteAll(mediaIds: List<Long>)

    @Query("SELECT mediaId FROM decisions")
    suspend fun allIds(): List<Long>

    @Query("SELECT mediaId FROM decisions WHERE status = :status")
    suspend fun idsWithStatus(status: DecisionStatus): List<Long>

    /** Change status only for rows currently in [from], so a stale screen can't undo a newer change. */
    @Query("UPDATE decisions SET status = :to, updatedAt = :now WHERE mediaId IN (:mediaIds) AND status = :from")
    suspend fun moveStatus(mediaIds: List<Long>, from: DecisionStatus, to: DecisionStatus, now: Long): Int

    @Query("DELETE FROM decisions WHERE status = :status")
    suspend fun deleteWithStatus(status: DecisionStatus): Int

    /** One page at a time, largest first, for the Review grid. */
    @Query("SELECT * FROM decisions WHERE status = :status ORDER BY sizeBytes DESC, mediaId DESC")
    fun pagingWithStatus(status: DecisionStatus): PagingSource<Int, DecisionEntity>

    /** Live count and size; the Flow emits again whenever the table changes. */
    @Query("SELECT COUNT(*) AS count, COALESCE(SUM(sizeBytes), 0) AS bytes FROM decisions WHERE status = :status")
    fun countAndSize(status: DecisionStatus): Flow<CountAndSize>
}
