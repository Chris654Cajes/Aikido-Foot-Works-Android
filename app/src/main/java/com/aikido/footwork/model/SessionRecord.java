package com.aikido.footwork.model;

public class SessionRecord {
    public long id;
    public int score;
    public float feetLegsPct;
    public float relaxationPct;
    public float tensionPct;
    public String status;       // "RELAXED", "MODERATE", "TENSE"
    public String footworkType; // e.g., "Tsugi-ashi"
    public String datetime;
    public int durationSec;

    public SessionRecord() {}

    public SessionRecord(int score, float feetLegsPct, float relaxationPct,
                         float tensionPct, String status, String footworkType, int durationSec) {
        this.score = score;
        this.feetLegsPct = feetLegsPct;
        this.relaxationPct = relaxationPct;
        this.tensionPct = tensionPct;
        this.status = status;
        this.footworkType = footworkType;
        this.durationSec = durationSec;
    }
}
