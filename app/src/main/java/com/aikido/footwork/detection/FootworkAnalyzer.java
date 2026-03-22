package com.aikido.footwork.detection;

import com.google.mlkit.vision.pose.Pose;
import com.google.mlkit.vision.pose.PoseLandmark;

/**
 * Analyzes ML Kit pose landmarks to score Aikido footwork.
 * Focuses on lower body: hips, knees, ankles, heels, toe tips.
 * Also evaluates upper body tension as a relaxation proxy.
 */
public class FootworkAnalyzer {

    public static final String FOOTWORK_TSUGI_ASHI  = "Tsugi-ashi";
    public static final String FOOTWORK_AYUMI_ASHI  = "Ayumi-ashi";
    public static final String FOOTWORK_OKURI_ASHI  = "Okuri-ashi";
    public static final String FOOTWORK_TENKAN      = "Tenkan";
    public static final String FOOTWORK_IRIMI_TENKAN = "Irimi-Tenkan";
    public static final String FOOTWORK_TENSHIN     = "Tenshin";
    public static final String FOOTWORK_TENKAI      = "Tenkai";
    public static final String FOOTWORK_KOSA_ASHI   = "Kosa-ashi";

    public static final String STATUS_RELAXED  = "RELAXED";
    public static final String STATUS_MODERATE = "MODERATE";
    public static final String STATUS_TENSE    = "TENSE";

    public static class AnalysisResult {
        public int score;                  // 0-100
        public float feetLegsPct;          // % correct lower body
        public float relaxationPct;        // % relaxation
        public float tensionPct;           // % tension
        public String status;              // RELAXED / MODERATE / TENSE
        public String detectedFootwork;    // which footwork pattern detected
        public boolean leftFootCorrect;
        public boolean rightFootCorrect;
        public boolean kneeAlignmentOk;
        public boolean hipBalanceOk;
    }

    private final String targetFootwork;

    public FootworkAnalyzer(String targetFootwork) {
        this.targetFootwork = targetFootwork;
    }

    public AnalysisResult analyze(Pose pose) {
        AnalysisResult result = new AnalysisResult();
        result.detectedFootwork = targetFootwork;

        if (pose == null) {
            result.score = 0;
            result.feetLegsPct = 0;
            result.relaxationPct = 50;
            result.tensionPct = 50;
            result.status = STATUS_MODERATE;
            return result;
        }

        // --- LOWER BODY ANALYSIS ---
        PoseLandmark leftHip    = pose.getPoseLandmark(PoseLandmark.LEFT_HIP);
        PoseLandmark rightHip   = pose.getPoseLandmark(PoseLandmark.RIGHT_HIP);
        PoseLandmark leftKnee   = pose.getPoseLandmark(PoseLandmark.LEFT_KNEE);
        PoseLandmark rightKnee  = pose.getPoseLandmark(PoseLandmark.RIGHT_KNEE);
        PoseLandmark leftAnkle  = pose.getPoseLandmark(PoseLandmark.LEFT_ANKLE);
        PoseLandmark rightAnkle = pose.getPoseLandmark(PoseLandmark.RIGHT_ANKLE);
        PoseLandmark leftHeel   = pose.getPoseLandmark(PoseLandmark.LEFT_HEEL);
        PoseLandmark rightHeel  = pose.getPoseLandmark(PoseLandmark.RIGHT_HEEL);
        PoseLandmark leftToe    = pose.getPoseLandmark(PoseLandmark.LEFT_FOOT_INDEX);
        PoseLandmark rightToe   = pose.getPoseLandmark(PoseLandmark.RIGHT_FOOT_INDEX);

        // --- UPPER BODY TENSION ANALYSIS ---
        PoseLandmark leftShoulder  = pose.getPoseLandmark(PoseLandmark.LEFT_SHOULDER);
        PoseLandmark rightShoulder = pose.getPoseLandmark(PoseLandmark.RIGHT_SHOULDER);
        PoseLandmark leftElbow     = pose.getPoseLandmark(PoseLandmark.LEFT_ELBOW);
        PoseLandmark rightElbow    = pose.getPoseLandmark(PoseLandmark.RIGHT_ELBOW);
        PoseLandmark leftWrist     = pose.getPoseLandmark(PoseLandmark.LEFT_WRIST);
        PoseLandmark rightWrist    = pose.getPoseLandmark(PoseLandmark.RIGHT_WRIST);

        float feetLegsScore = analyzeFootwork(
                leftHip, rightHip, leftKnee, rightKnee,
                leftAnkle, rightAnkle, leftHeel, rightHeel, leftToe, rightToe, result);

        float relaxationScore = analyzeTension(
                leftShoulder, rightShoulder, leftElbow, rightElbow,
                leftWrist, rightWrist, leftHip, rightHip);

        result.feetLegsPct = feetLegsScore;
        result.relaxationPct = relaxationScore;
        result.tensionPct = 100f - relaxationScore;

        // Combined score: 70% feet/legs + 30% relaxation
        result.score = (int) (feetLegsScore * 0.70f + relaxationScore * 0.30f);

        // Status based on relaxation
        if (relaxationScore >= 65f) {
            result.status = STATUS_RELAXED;
        } else if (relaxationScore >= 35f) {
            result.status = STATUS_MODERATE;
        } else {
            result.status = STATUS_TENSE;
        }

        return result;
    }

    private float analyzeFootwork(
            PoseLandmark lHip, PoseLandmark rHip,
            PoseLandmark lKnee, PoseLandmark rKnee,
            PoseLandmark lAnkle, PoseLandmark rAnkle,
            PoseLandmark lHeel, PoseLandmark rHeel,
            PoseLandmark lToe, PoseLandmark rToe,
            AnalysisResult result) {

        float total = 0;
        int checks = 0;

        // Hip balance check — hips should be at similar Y height (stable hanmi)
        if (lHip != null && rHip != null) {
            float hipDiff = Math.abs(lHip.getPosition().y - rHip.getPosition().y);
            float hipWidth = Math.abs(lHip.getPosition().x - rHip.getPosition().x);
            float hipRatio = hipWidth > 0 ? hipDiff / hipWidth : 1f;
            result.hipBalanceOk = hipRatio < 0.15f;
            total += result.hipBalanceOk ? 100f : Math.max(0, 100f - hipRatio * 300f);
            checks++;
        }

        // Knee alignment — knees should be over toes (not collapsed inward)
        if (lKnee != null && lToe != null) {
            float kneeToeX = Math.abs(lKnee.getPosition().x - lToe.getPosition().x);
            float ankleX = lAnkle != null ? Math.abs(lAnkle.getPosition().x - lToe.getPosition().x) : 1f;
            boolean leftKneeOk = kneeToeX < ankleX * 1.4f;
            result.leftFootCorrect = leftKneeOk;
            total += leftKneeOk ? 100f : 55f;
            checks++;
        }

        if (rKnee != null && rToe != null) {
            float kneeToeX = Math.abs(rKnee.getPosition().x - rToe.getPosition().x);
            float ankleX = rAnkle != null ? Math.abs(rAnkle.getPosition().x - rToe.getPosition().x) : 1f;
            boolean rightKneeOk = kneeToeX < ankleX * 1.4f;
            result.rightFootCorrect = rightKneeOk;
            result.kneeAlignmentOk = result.leftFootCorrect && rightKneeOk;
            total += rightKneeOk ? 100f : 55f;
            checks++;
        }

        // Footwork-specific scoring
        float footworkBonus = scoreFootworkSpecific(
                targetFootwork, lHip, rHip, lKnee, rKnee,
                lAnkle, rAnkle, lHeel, rHeel, lToe, rToe);
        total += footworkBonus;
        checks++;

        // Ankle stability — heels vs toes vertical alignment
        if (lHeel != null && lToe != null && lAnkle != null) {
            float heelToeAngle = (float) Math.atan2(
                    lToe.getPosition().y - lHeel.getPosition().y,
                    lToe.getPosition().x - lHeel.getPosition().x);
            float normalizedAngle = Math.abs(heelToeAngle) % (float) Math.PI;
            float angleScore = Math.max(0, 100f - Math.abs(normalizedAngle - (float)(Math.PI / 6)) * 80f);
            total += angleScore;
            checks++;
        }

        if (rHeel != null && rToe != null && rAnkle != null) {
            float heelToeAngle = (float) Math.atan2(
                    rToe.getPosition().y - rHeel.getPosition().y,
                    rToe.getPosition().x - rHeel.getPosition().x);
            float normalizedAngle = Math.abs(heelToeAngle) % (float) Math.PI;
            float angleScore = Math.max(0, 100f - Math.abs(normalizedAngle - (float)(Math.PI / 6)) * 80f);
            total += angleScore;
            checks++;
        }

        return checks > 0 ? Math.min(100f, total / checks) : 0f;
    }

    /**
     * Footwork-specific heuristics for each Ashi Sabaki pattern.
     */
    private float scoreFootworkSpecific(String fw,
            PoseLandmark lHip, PoseLandmark rHip,
            PoseLandmark lKnee, PoseLandmark rKnee,
            PoseLandmark lAnkle, PoseLandmark rAnkle,
            PoseLandmark lHeel, PoseLandmark rHeel,
            PoseLandmark lToe, PoseLandmark rToe) {

        if (lAnkle == null || rAnkle == null) return 50f;

        float ankleXDiff = Math.abs(lAnkle.getPosition().x - rAnkle.getPosition().x);
        float ankleYDiff = Math.abs(lAnkle.getPosition().y - rAnkle.getPosition().y);

        switch (fw) {
            case FOOTWORK_TSUGI_ASHI:
                // Feet should be close together in shuffle (minimal gap)
                return ankleXDiff < 80f ? 90f : Math.max(40f, 90f - (ankleXDiff - 80f) * 0.5f);

            case FOOTWORK_AYUMI_ASHI:
                // Alternating: one foot ahead, natural stride
                return ankleYDiff > 40f ? 85f : Math.max(40f, 85f - (40f - ankleYDiff) * 0.8f);

            case FOOTWORK_OKURI_ASHI:
                // Maintain consistent distance: similar spread
                float ideal = 100f;
                return ankleXDiff > 60f && ankleXDiff < 140f ? ideal : 65f;

            case FOOTWORK_TENKAN:
                // Wide hip rotation; hips should show angular offset
                if (lHip != null && rHip != null) {
                    float hipAngle = (float) Math.atan2(
                            rHip.getPosition().y - lHip.getPosition().y,
                            rHip.getPosition().x - lHip.getPosition().x);
                    return Math.abs(hipAngle) > 0.1f ? 88f : 60f;
                }
                return 70f;

            case FOOTWORK_IRIMI_TENKAN:
                // Entry step then pivot — wide stance + hip rotation
                return (ankleYDiff > 50f && ankleXDiff > 50f) ? 90f : 65f;

            case FOOTWORK_TENSHIN:
                // Retreat diagonal — both feet should be separated diagonally
                return (ankleXDiff > 40f && ankleYDiff > 30f) ? 88f : 60f;

            case FOOTWORK_TENKAI:
                // Pivot on spot — feet close X, pivoting angle
                return ankleXDiff < 60f ? 85f : 60f;

            case FOOTWORK_KOSA_ASHI:
                // Cross step — one ankle crosses over the other in X
                if (lAnkle != null && rAnkle != null) {
                    // In a cross, left ankle X may be to the right of right ankle
                    boolean crossed = lAnkle.getPosition().x > rAnkle.getPosition().x;
                    return crossed ? 90f : 55f;
                }
                return 60f;

            default:
                return 70f;
        }
    }

    /**
     * Analyze upper body for tension/relaxation.
     * Tense: shoulders raised, arms rigid, elbows locked.
     * Relaxed: shoulders natural, arms loose, elbows slightly bent.
     */
    private float analyzeTension(
            PoseLandmark lShoulder, PoseLandmark rShoulder,
            PoseLandmark lElbow, PoseLandmark rElbow,
            PoseLandmark lWrist, PoseLandmark rWrist,
            PoseLandmark lHip, PoseLandmark rHip) {

        float total = 0;
        int checks = 0;

        // Shoulder elevation — raised shoulders = tension
        if (lShoulder != null && lHip != null && rShoulder != null && rHip != null) {
            float lShoulderHipDist = Math.abs(lShoulder.getPosition().y - lHip.getPosition().y);
            float rShoulderHipDist = Math.abs(rShoulder.getPosition().y - rHip.getPosition().y);
            float avgDist = (lShoulderHipDist + rShoulderHipDist) / 2f;
            float shoulderWidth = Math.abs(lShoulder.getPosition().x - rShoulder.getPosition().x);
            // Relaxed: shoulder-hip distance is proportionally tall relative to width
            float ratio = shoulderWidth > 0 ? avgDist / shoulderWidth : 1f;
            float shoulderScore = ratio > 1.1f ? 85f : Math.max(40f, ratio * 70f);
            total += shoulderScore;
            checks++;

            // Shoulder symmetry — asymmetric = tension
            float symDiff = Math.abs(lShoulderHipDist - rShoulderHipDist);
            float symScore = Math.max(50f, 100f - symDiff * 0.4f);
            total += symScore;
            checks++;
        }

        // Elbow angle — locked straight = tension; naturally bent = relaxed
        if (lShoulder != null && lElbow != null && lWrist != null) {
            float angle = getAngle(lShoulder, lElbow, lWrist);
            // Ideal elbow angle for relaxed aikido guard: 100-160 degrees
            float elScore = (angle > 90f && angle < 170f) ? 85f : Math.max(40f, 85f - Math.abs(angle - 130f) * 0.4f);
            total += elScore;
            checks++;
        }

        if (rShoulder != null && rElbow != null && rWrist != null) {
            float angle = getAngle(rShoulder, rElbow, rWrist);
            float elScore = (angle > 90f && angle < 170f) ? 85f : Math.max(40f, 85f - Math.abs(angle - 130f) * 0.4f);
            total += elScore;
            checks++;
        }

        // Wrist relaxation proxy — wrist below elbow in natural hang
        if (lElbow != null && lWrist != null) {
            boolean wristBelow = lWrist.getPosition().y > lElbow.getPosition().y;
            total += wristBelow ? 80f : 55f;
            checks++;
        }

        if (rElbow != null && rWrist != null) {
            boolean wristBelow = rWrist.getPosition().y > rElbow.getPosition().y;
            total += wristBelow ? 80f : 55f;
            checks++;
        }

        return checks > 0 ? Math.min(100f, total / checks) : 60f;
    }

    private float getAngle(PoseLandmark a, PoseLandmark b, PoseLandmark c) {
        float ax = a.getPosition().x - b.getPosition().x;
        float ay = a.getPosition().y - b.getPosition().y;
        float cx = c.getPosition().x - b.getPosition().x;
        float cy = c.getPosition().y - b.getPosition().y;
        float dot = ax * cx + ay * cy;
        float magA = (float) Math.sqrt(ax * ax + ay * ay);
        float magC = (float) Math.sqrt(cx * cx + cy * cy);
        if (magA == 0 || magC == 0) return 0f;
        float cosAngle = dot / (magA * magC);
        cosAngle = Math.max(-1f, Math.min(1f, cosAngle));
        return (float) Math.toDegrees(Math.acos(cosAngle));
    }
}
