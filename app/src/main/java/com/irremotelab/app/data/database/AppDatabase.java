package com.irremotelab.app.data.database;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;

import android.content.Context;

import com.irremotelab.app.data.converter.IntArrayConverter;
import com.irremotelab.app.data.dao.InfraredCodeDao;
import com.irremotelab.app.data.dao.RemoteButtonDao;
import com.irremotelab.app.data.dao.RemoteProfileDao;
import com.irremotelab.app.data.dao.TestRecordDao;
import com.irremotelab.app.data.entity.InfraredCode;
import com.irremotelab.app.data.entity.RemoteButton;
import com.irremotelab.app.data.entity.RemoteProfile;
import com.irremotelab.app.data.entity.TestRecord;

@Database(entities = {InfraredCode.class, RemoteProfile.class,
        RemoteButton.class, TestRecord.class}, version = 1, exportSchema = false)
@TypeConverters({IntArrayConverter.class})
public abstract class AppDatabase extends RoomDatabase {
    private static volatile AppDatabase instance;

    public abstract InfraredCodeDao infraredCodeDao();

    public abstract RemoteProfileDao remoteProfileDao();

    public abstract RemoteButtonDao remoteButtonDao();

    public abstract TestRecordDao testRecordDao();

    public static AppDatabase get(Context context) {
        if (instance == null) {
            synchronized (AppDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(context.getApplicationContext(),
                                    AppDatabase.class, "ir_remote_lab.db")
                            .fallbackToDestructiveMigration()
                            .build();
                }
            }
        }
        return instance;
    }
}
