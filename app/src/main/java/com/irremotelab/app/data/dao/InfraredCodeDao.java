package com.irremotelab.app.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.irremotelab.app.data.entity.InfraredCode;

import java.util.List;

@Dao
public interface InfraredCodeDao {
    @Insert
    long insert(InfraredCode code);

    @Update
    void update(InfraredCode code);

    @Delete
    void delete(InfraredCode code);

    @Query("SELECT * FROM infrared_codes ORDER BY favorite DESC, updatedAt DESC, id DESC")
    LiveData<List<InfraredCode>> observeAll();

    @Query("SELECT * FROM infrared_codes ORDER BY favorite DESC, updatedAt DESC, id DESC")
    List<InfraredCode> getAllSync();

    @Query("SELECT * FROM infrared_codes WHERE id = :id LIMIT 1")
    InfraredCode getByIdSync(long id);

    @Query("SELECT * FROM infrared_codes WHERE id = :id LIMIT 1")
    LiveData<InfraredCode> observeById(long id);

    @Query("SELECT * FROM infrared_codes WHERE source = :source ORDER BY sourceProfile, name")
    List<InfraredCode> getBySourceSync(String source);

    @Query("SELECT * FROM infrared_codes WHERE sourceProfile = :profile ORDER BY name")
    List<InfraredCode> getBySourceProfileSync(String profile);

    @Query("SELECT * FROM infrared_codes WHERE sourceProfile = :profile ORDER BY name")
    LiveData<List<InfraredCode>> observeBySourceProfile(String profile);

    @Query("SELECT * FROM infrared_codes WHERE hexData = :hexData AND frequency = :frequency "
            + "AND protocol = :protocol LIMIT 1")
    InfraredCode findDuplicate(String hexData, int frequency, String protocol);

    @Query("SELECT * FROM infrared_codes WHERE name = :name AND sourceProfile = :profile LIMIT 1")
    InfraredCode findByNameAndProfile(String name, String profile);

    @Query("UPDATE infrared_codes SET verified = :verified, verificationStatus = :status, "
            + "updatedAt = :updatedAt WHERE id = :id")
    void setVerified(long id, boolean verified, String status, long updatedAt);

    @Query("UPDATE infrared_codes SET favorite = :favorite, updatedAt = :updatedAt WHERE id = :id")
    void setFavorite(long id, boolean favorite, long updatedAt);

    @Query("UPDATE infrared_codes SET frequency = :frequency, frequencyVerified = :frequencyVerified, "
            + "updatedAt = :updatedAt WHERE id = :id")
    void setFrequency(long id, int frequency, boolean frequencyVerified, long updatedAt);

    @Query("DELETE FROM infrared_codes")
    void deleteAll();

    @Query("SELECT COUNT(*) FROM infrared_codes")
    int count();
}
