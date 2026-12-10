package com.irremotelab.app.data.entity;

import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "remote_buttons", indices = {@Index("remoteProfileId"), @Index("infraredCodeId")})
public class RemoteButton {
    @PrimaryKey(autoGenerate = true)
    public long id;

    public long remoteProfileId;
    public Long infraredCodeId;
    public String name = "";
    public String icon = "●";
    public String color = "#244B7E";
    public int sortOrder = 0;
}
