package com.demon.streamvault.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.demon.streamvault.data.model.EpgProgram
import kotlinx.coroutines.flow.Flow

@Dao
interface EpgProgramDao {
    @Query(
        "SELECT * FROM epg_programs " +
            "WHERE channelMediaItemId = :channelMediaItemId " +
            "ORDER BY start ASC"
    )
    fun observePrograms(channelMediaItemId: Long): Flow<List<EpgProgram>>

    @Query(
        "SELECT * FROM epg_programs " +
            "WHERE channelMediaItemId = :channelMediaItemId AND start <= :now AND end >= :now " +
            "ORDER BY start DESC LIMIT 1"
    )
    suspend fun getNow(channelMediaItemId: Long, now: Long): EpgProgram?

    @Query(
        "SELECT * FROM epg_programs " +
            "WHERE channelMediaItemId = :channelMediaItemId AND start > :now " +
            "ORDER BY start ASC LIMIT 1"
    )
    suspend fun getNext(channelMediaItemId: Long, now: Long): EpgProgram?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(programs: List<EpgProgram>)

    @Query("DELETE FROM epg_programs WHERE channelMediaItemId = :channelMediaItemId")
    suspend fun deleteByChannel(channelMediaItemId: Long)

    @Query("DELETE FROM epg_programs WHERE serviceId = :serviceId")
    suspend fun deleteByService(serviceId: Long)
}
