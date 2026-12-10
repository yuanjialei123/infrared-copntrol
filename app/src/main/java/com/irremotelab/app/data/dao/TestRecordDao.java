package com.irremotelab.app.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Transaction;

import com.irremotelab.app.data.entity.TestRecord;
import com.irremotelab.app.data.entity.TestRecordWithCode;

import java.util.List;

@Dao
public interface TestRecordDao {
    @Insert
    long insert(TestRecord record);

    @Transaction
    @Query("SELECT * FROM test_records ORDER BY testedAt DESC, id DESC")
    LiveData<List<TestRecordWithCode>> observeAll();

    @Transaction
    @Query("SELECT * FROM test_records ORDER BY testedAt DESC, id DESC")
    List<TestRecordWithCode> getAllSync();

    @Query("SELECT * FROM test_records WHERE infraredCodeId = :codeId ORDER BY testedAt DESC")
    List<TestRecord> getForCodeSync(long codeId);

    @Query("SELECT COUNT(*) FROM test_records WHERE infraredCodeId = :codeId")
    int countForCode(long codeId);

    @Query("DELETE FROM test_records")
    void clear();

    @Query("SELECT COUNT(*) FROM test_records")
    int count();
}
