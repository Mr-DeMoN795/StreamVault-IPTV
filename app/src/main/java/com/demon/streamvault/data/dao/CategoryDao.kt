package com.demon.streamvault.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.demon.streamvault.data.model.Category
import com.demon.streamvault.data.model.ContentType
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query(
        "SELECT * FROM categories " +
            "WHERE serviceId = :serviceId AND type = :type " +
            "ORDER BY `order` ASC, name ASC"
    )
    fun observeCategories(serviceId: Long, type: ContentType): Flow<List<Category>>

    @Query(
        "SELECT * FROM categories " +
            "WHERE serviceId = :serviceId AND type = :type " +
            "ORDER BY `order` ASC, name ASC"
    )
    suspend fun getCategoriesOnce(serviceId: Long, type: ContentType): List<Category>

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun getCategoryById(id: Long): Category?

    @Query(
        "SELECT * FROM categories " +
            "WHERE serviceId = :serviceId AND type = :type AND externalId = :externalId " +
            "LIMIT 1"
    )
    suspend fun getByExternalId(serviceId: Long, type: ContentType, externalId: String?): Category?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: Category): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<Category>)

    @Query("DELETE FROM categories WHERE serviceId = :serviceId AND type = :type")
    suspend fun deleteByServiceAndType(serviceId: Long, type: ContentType)

    @Query("DELETE FROM categories WHERE serviceId = :serviceId")
    suspend fun deleteByService(serviceId: Long)

    @Query("SELECT COUNT(*) FROM categories WHERE serviceId = :serviceId AND type = :type")
    suspend fun countByType(serviceId: Long, type: ContentType): Int

    @Query("SELECT COUNT(*) FROM categories WHERE serviceId = :serviceId AND type = :type")
    fun observeCountByType(serviceId: Long, type: ContentType): Flow<Int>
}
