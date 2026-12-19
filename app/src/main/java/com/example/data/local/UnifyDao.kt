package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.SocialAppEntity
import com.example.data.model.WorkspacePresetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UnifyDao {
    @Query("SELECT * FROM social_apps ORDER BY isSelected DESC, sortOrder ASC, name ASC")
    fun observeAllApps(): Flow<List<SocialAppEntity>>

    @Query("SELECT COUNT(*) FROM social_apps")
    suspend fun getAppCount(): Int

    @Query("SELECT id FROM social_apps")
    suspend fun getExistingAppIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertApps(apps: List<SocialAppEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertApp(app: SocialAppEntity)

    @Update
    suspend fun updateApps(apps: List<SocialAppEntity>)

    @Query("UPDATE social_apps SET isSelected = :selected WHERE id = :id")
    suspend fun setAppSelected(id: String, selected: Boolean)

    @Query("UPDATE social_apps SET preferDesktop = :preferDesktop WHERE id = :id")
    suspend fun setAppPreferDesktop(id: String, preferDesktop: Boolean)

    @Query("DELETE FROM social_apps WHERE id = :id")
    suspend fun deleteAppById(id: String)

    @Query("DELETE FROM social_apps")
    suspend fun clearAllApps()

    @Query("SELECT * FROM workspace_presets ORDER BY isDefault DESC, createdAt DESC")
    fun observePresets(): Flow<List<WorkspacePresetEntity>>

    @Query("SELECT COUNT(*) FROM workspace_presets")
    suspend fun getPresetCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPresets(presets: List<WorkspacePresetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPreset(preset: WorkspacePresetEntity)

    @Query("DELETE FROM workspace_presets WHERE id = :id")
    suspend fun deletePresetById(id: String)

    @Query("DELETE FROM workspace_presets")
    suspend fun clearAllPresets()
}
