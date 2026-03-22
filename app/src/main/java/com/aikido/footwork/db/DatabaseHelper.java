package com.aikido.footwork.db;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.aikido.footwork.model.SessionRecord;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "aikido_footwork.db";
    private static final int DB_VERSION = 1;

    public static final String TABLE_SESSIONS = "sessions";
    public static final String COL_ID = "_id";
    public static final String COL_SCORE = "score";
    public static final String COL_FEET_LEGS_PCT = "feet_legs_pct";
    public static final String COL_RELAXATION_PCT = "relaxation_pct";
    public static final String COL_TENSION_PCT = "tension_pct";
    public static final String COL_STATUS = "status";
    public static final String COL_FOOTWORK_TYPE = "footwork_type";
    public static final String COL_DATETIME = "datetime_taken";
    public static final String COL_DURATION_SEC = "duration_sec";

    private static final String CREATE_TABLE =
            "CREATE TABLE " + TABLE_SESSIONS + " (" +
            COL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
            COL_SCORE + " INTEGER NOT NULL, " +
            COL_FEET_LEGS_PCT + " REAL NOT NULL, " +
            COL_RELAXATION_PCT + " REAL NOT NULL, " +
            COL_TENSION_PCT + " REAL NOT NULL, " +
            COL_STATUS + " TEXT NOT NULL, " +
            COL_FOOTWORK_TYPE + " TEXT NOT NULL, " +
            COL_DATETIME + " TEXT NOT NULL, " +
            COL_DURATION_SEC + " INTEGER NOT NULL" +
            ")";

    public DatabaseHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(CREATE_TABLE);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_SESSIONS);
        onCreate(db);
    }

    public long insertSession(SessionRecord record) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        String datetime = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                .format(new Date());
        cv.put(COL_SCORE, record.score);
        cv.put(COL_FEET_LEGS_PCT, record.feetLegsPct);
        cv.put(COL_RELAXATION_PCT, record.relaxationPct);
        cv.put(COL_TENSION_PCT, record.tensionPct);
        cv.put(COL_STATUS, record.status);
        cv.put(COL_FOOTWORK_TYPE, record.footworkType);
        cv.put(COL_DATETIME, datetime);
        cv.put(COL_DURATION_SEC, record.durationSec);
        long id = db.insert(TABLE_SESSIONS, null, cv);
        db.close();
        return id;
    }

    public List<SessionRecord> getSessions(String orderBy, String statusFilter) {
        List<SessionRecord> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();

        String where = null;
        String[] whereArgs = null;
        if (statusFilter != null && !statusFilter.isEmpty()) {
            where = COL_STATUS + " = ?";
            whereArgs = new String[]{statusFilter};
        }

        String order = orderBy != null ? orderBy : COL_DATETIME + " DESC";
        Cursor c = db.query(TABLE_SESSIONS, null, where, whereArgs, null, null, order);

        while (c.moveToNext()) {
            SessionRecord r = new SessionRecord();
            r.id = c.getLong(c.getColumnIndexOrThrow(COL_ID));
            r.score = c.getInt(c.getColumnIndexOrThrow(COL_SCORE));
            r.feetLegsPct = c.getFloat(c.getColumnIndexOrThrow(COL_FEET_LEGS_PCT));
            r.relaxationPct = c.getFloat(c.getColumnIndexOrThrow(COL_RELAXATION_PCT));
            r.tensionPct = c.getFloat(c.getColumnIndexOrThrow(COL_TENSION_PCT));
            r.status = c.getString(c.getColumnIndexOrThrow(COL_STATUS));
            r.footworkType = c.getString(c.getColumnIndexOrThrow(COL_FOOTWORK_TYPE));
            r.datetime = c.getString(c.getColumnIndexOrThrow(COL_DATETIME));
            r.durationSec = c.getInt(c.getColumnIndexOrThrow(COL_DURATION_SEC));
            list.add(r);
        }
        c.close();
        db.close();
        return list;
    }

    public int getTotalCount() {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + TABLE_SESSIONS, null);
        int count = 0;
        if (c.moveToFirst()) count = c.getInt(0);
        c.close();
        db.close();
        return count;
    }

    public void clearAll() {
        SQLiteDatabase db = getWritableDatabase();
        db.delete(TABLE_SESSIONS, null, null);
        db.close();
    }
}
