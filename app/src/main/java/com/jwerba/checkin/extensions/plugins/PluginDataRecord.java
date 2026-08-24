package com.jwerba.checkin.extensions.plugins;

import androidx.annotation.Nullable;

import java.time.LocalDate;

/**
 * Vista plugin-facing de una fila de {@code PluginData} — nunca expone
 * {@code storage.PluginDataEntity} directamente (mismo criterio que
 * {@code DayTypeInfo}, specs/007-plugin-lifecycle-events/).
 */
public class PluginDataRecord {

    public final String recordType;
    public final String recordId;
    @Nullable
    public final LocalDate date;
    public final String payload;

    public PluginDataRecord(String recordType, String recordId, @Nullable LocalDate date, String payload) {
        this.recordType = recordType;
        this.recordId = recordId;
        this.date = date;
        this.payload = payload;
    }
}
