package com.irremotelab.app.data.entity;

import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "test_records", indices = {@Index("infraredCodeId"), @Index("testedAt")})
public class TestRecord {
    @PrimaryKey(autoGenerate = true)
    public long id;

    public long infraredCodeId;
    public String targetDeviceModel = "HDT22GFR";
    public int frequency = 38000;
    public int[] rawPatternSnapshot = new int[0];
    public long testedAt = 0;
    public String result = "UNKNOWN";
    public String remark = "";
}
