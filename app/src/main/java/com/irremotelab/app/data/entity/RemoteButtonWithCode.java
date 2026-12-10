package com.irremotelab.app.data.entity;

import androidx.room.Embedded;
import androidx.room.Relation;

public class RemoteButtonWithCode {
    @Embedded
    public RemoteButton button;

    @Relation(parentColumn = "infraredCodeId", entityColumn = "id")
    public InfraredCode code;
}
