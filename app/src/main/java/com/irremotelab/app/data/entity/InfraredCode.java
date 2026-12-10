package com.irremotelab.app.data.entity;

import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "infrared_codes", indices = {@Index("sourceProfile"), @Index("verified")})
public class InfraredCode {
    @PrimaryKey(autoGenerate = true)
    public long id;

    public String name = "";
    public String brand = "";
    public String deviceType = "";
    public String deviceModel = "";
    public String function = "";
    public String protocol = "";
    public int frequency = 38000;
    public boolean frequencyVerified = false;
    public String address = "";
    public String command = "";
    public String hexData = "";
    public int[] rawPattern = new int[0];
    public int bitCount = 0;
    public String bitOrder = "LSB_FIRST";
    public int repeatCount = 0;
    public int repeatInterval = 0;
    public String source = "";
    public String sourceUrl = "";
    public String sourceProfile = "";
    public String license = "";
    public boolean verified = false;
    public String verificationStatus = "UNVERIFIED";
    public long createdAt = 0;
    public long updatedAt = 0;
    public String remark = "";
    public boolean favorite = false;
}
