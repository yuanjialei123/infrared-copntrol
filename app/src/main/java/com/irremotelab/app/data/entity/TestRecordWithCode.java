package com.irremotelab.app.data.entity;

import androidx.room.Embedded;
import androidx.room.Relation;

public class TestRecordWithCode {
    @Embedded
    public TestRecord record;

    @Relation(parentColumn = "infraredCodeId", entityColumn = "id")
    public InfraredCode code;
}
