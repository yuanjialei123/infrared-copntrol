package com.irremotelab.app.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Transaction;
import androidx.room.Update;

import com.irremotelab.app.data.entity.RemoteButton;
import com.irremotelab.app.data.entity.RemoteButtonWithCode;

import java.util.List;

@Dao
public interface RemoteButtonDao {
    @Insert
    long insert(RemoteButton button);

    @Update
    void update(RemoteButton button);

    @Delete
    void delete(RemoteButton button);

    @Query("SELECT * FROM remote_buttons WHERE id = :id LIMIT 1")
    RemoteButton getByIdSync(long id);

    @Transaction
    @Query("SELECT * FROM remote_buttons WHERE remoteProfileId = :profileId ORDER BY sortOrder, id")
    LiveData<List<RemoteButtonWithCode>> observeForProfile(long profileId);

    @Transaction
    @Query("SELECT * FROM remote_buttons WHERE remoteProfileId = :profileId ORDER BY sortOrder, id")
    List<RemoteButtonWithCode> getForProfileSync(long profileId);

    @Query("SELECT * FROM remote_buttons WHERE remoteProfileId = :profileId ORDER BY sortOrder, id")
    List<RemoteButton> getButtonsSync(long profileId);

    @Query("UPDATE remote_buttons SET infraredCodeId = :codeId WHERE id = :buttonId")
    void bindCode(long buttonId, Long codeId);

    @Query("DELETE FROM remote_buttons WHERE remoteProfileId = :profileId")
    void deleteForProfile(long profileId);

    @Query("SELECT COUNT(*) FROM remote_buttons WHERE remoteProfileId = :profileId")
    int countForProfile(long profileId);
}
