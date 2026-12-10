package com.irremotelab.app.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.irremotelab.app.data.entity.RemoteProfile;

import java.util.List;

@Dao
public interface RemoteProfileDao {
    @Insert
    long insert(RemoteProfile profile);

    @Update
    void update(RemoteProfile profile);

    @Delete
    void delete(RemoteProfile profile);

    @Query("SELECT * FROM remote_profiles ORDER BY isPreset DESC, updatedAt DESC, id DESC")
    LiveData<List<RemoteProfile>> observeAll();

    @Query("SELECT * FROM remote_profiles ORDER BY isPreset DESC, updatedAt DESC, id DESC")
    List<RemoteProfile> getAllSync();

    @Query("SELECT * FROM remote_profiles WHERE id = :id LIMIT 1")
    RemoteProfile getByIdSync(long id);

    @Query("SELECT * FROM remote_profiles WHERE isPreset = 1 LIMIT 1")
    RemoteProfile getPresetSync();

    @Query("SELECT COUNT(*) FROM remote_profiles")
    int count();
}
