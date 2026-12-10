package com.irremotelab.app.data.entity;

import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "remote_profiles", indices = {@Index("isPreset")})
public class RemoteProfile {
    @PrimaryKey(autoGenerate = true)
    public long id;

    public String name = "";
    public String brand = "";
    public String model = "";
    public String deviceType = "";
    public int defaultFrequency = 38000;
    public boolean verified = false;
    public long createdAt = 0;
    public long updatedAt = 0;
    public String remark = "";
    public boolean isPreset = false;
}
