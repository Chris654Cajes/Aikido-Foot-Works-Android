package com.aikido.footwork.detection;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PointF;
import android.util.AttributeSet;
import android.view.View;

import com.google.mlkit.vision.pose.Pose;
import com.google.mlkit.vision.pose.PoseLandmark;

import java.util.Arrays;
import java.util.List;

/**
 * Transparent overlay view that draws the skeleton over the camera preview.
 * Lower body landmarks are highlighted based on correctness.
 * Upper body drawn in muted color with tension indicator.
 */
public class SkeletonOverlayView extends View {

    private Pose pose;
    private FootworkAnalyzer.AnalysisResult result;
    private float scaleX = 1f, scaleY = 1f;
    private float offsetX = 0f, offsetY = 0f;
    private boolean isFrontCamera = true;

    // Paints
    private final Paint jointPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bonePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint correctPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint incorrectPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint upperBodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // Lower body landmark IDs
    private static final List<Integer> LOWER_BODY = Arrays.asList(
            PoseLandmark.LEFT_HIP, PoseLandmark.RIGHT_HIP,
            PoseLandmark.LEFT_KNEE, PoseLandmark.RIGHT_KNEE,
            PoseLandmark.LEFT_ANKLE, PoseLandmark.RIGHT_ANKLE,
            PoseLandmark.LEFT_HEEL, PoseLandmark.RIGHT_HEEL,
            PoseLandmark.LEFT_FOOT_INDEX, PoseLandmark.RIGHT_FOOT_INDEX
    );

    // Connection pairs
    private static final int[][] CONNECTIONS = {
            // Torso
            {PoseLandmark.LEFT_SHOULDER, PoseLandmark.RIGHT_SHOULDER},
            {PoseLandmark.LEFT_SHOULDER, PoseLandmark.LEFT_HIP},
            {PoseLandmark.RIGHT_SHOULDER, PoseLandmark.RIGHT_HIP},
            {PoseLandmark.LEFT_HIP, PoseLandmark.RIGHT_HIP},
            // Arms
            {PoseLandmark.LEFT_SHOULDER, PoseLandmark.LEFT_ELBOW},
            {PoseLandmark.LEFT_ELBOW, PoseLandmark.LEFT_WRIST},
            {PoseLandmark.RIGHT_SHOULDER, PoseLandmark.RIGHT_ELBOW},
            {PoseLandmark.RIGHT_ELBOW, PoseLandmark.RIGHT_WRIST},
            // Legs
            {PoseLandmark.LEFT_HIP, PoseLandmark.LEFT_KNEE},
            {PoseLandmark.LEFT_KNEE, PoseLandmark.LEFT_ANKLE},
            {PoseLandmark.LEFT_ANKLE, PoseLandmark.LEFT_HEEL},
            {PoseLandmark.LEFT_HEEL, PoseLandmark.LEFT_FOOT_INDEX},
            {PoseLandmark.RIGHT_HIP, PoseLandmark.RIGHT_KNEE},
            {PoseLandmark.RIGHT_KNEE, PoseLandmark.RIGHT_ANKLE},
            {PoseLandmark.RIGHT_ANKLE, PoseLandmark.RIGHT_HEEL},
            {PoseLandmark.RIGHT_HEEL, PoseLandmark.RIGHT_FOOT_INDEX},
    };

    public SkeletonOverlayView(Context context) {
        super(context);
        init();
    }

    public SkeletonOverlayView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        jointPaint.setColor(Color.WHITE);
        jointPaint.setStyle(Paint.Style.FILL);

        bonePaint.setColor(0xFF6B5CE7); // indigo
        bonePaint.setStyle(Paint.Style.STROKE);
        bonePaint.setStrokeWidth(4f);
        bonePaint.setStrokeCap(Paint.Cap.ROUND);

        correctPaint.setColor(0xFF22C55E); // green
        correctPaint.setStyle(Paint.Style.STROKE);
        correctPaint.setStrokeWidth(6f);
        correctPaint.setStrokeCap(Paint.Cap.ROUND);

        incorrectPaint.setColor(0xFFEF4444); // red
        incorrectPaint.setStyle(Paint.Style.STROKE);
        incorrectPaint.setStrokeWidth(6f);
        incorrectPaint.setStrokeCap(Paint.Cap.ROUND);

        upperBodyPaint.setColor(0x996B5CE7); // translucent indigo
        upperBodyPaint.setStyle(Paint.Style.STROKE);
        upperBodyPaint.setStrokeWidth(3f);
        upperBodyPaint.setStrokeCap(Paint.Cap.ROUND);

        glowPaint.setStyle(Paint.Style.FILL);
        glowPaint.setMaskFilter(new android.graphics.BlurMaskFilter(
                12f, android.graphics.BlurMaskFilter.Blur.NORMAL));
    }

    public void updatePose(Pose pose, FootworkAnalyzer.AnalysisResult result,
                           int imageWidth, int imageHeight, boolean isFrontCamera) {
        this.pose = pose;
        this.result = result;
        this.isFrontCamera = isFrontCamera;

        if (imageWidth > 0 && imageHeight > 0) {
            scaleX = (float) getWidth() / imageHeight;
            scaleY = (float) getHeight() / imageWidth;
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (pose == null) return;

        // Draw connections
        for (int[] conn : CONNECTIONS) {
            PoseLandmark start = pose.getPoseLandmark(conn[0]);
            PoseLandmark end = pose.getPoseLandmark(conn[1]);
            if (start == null || end == null) continue;
            if (start.getInFrameLikelihood() < 0.5f || end.getInFrameLikelihood() < 0.5f) continue;

            boolean isLowerBody = LOWER_BODY.contains(conn[0]) || LOWER_BODY.contains(conn[1]);
            PointF p1 = scale(start.getPosition());
            PointF p2 = scale(end.getPosition());

            Paint paint;
            if (isLowerBody && result != null) {
                boolean correct = result.leftFootCorrect && result.rightFootCorrect
                        && result.hipBalanceOk && result.kneeAlignmentOk;
                paint = correct ? correctPaint : incorrectPaint;
            } else {
                paint = upperBodyPaint;
            }
            canvas.drawLine(p1.x, p1.y, p2.x, p2.y, paint);
        }

        // Draw joints
        for (PoseLandmark landmark : pose.getAllPoseLandmarks()) {
            if (landmark.getInFrameLikelihood() < 0.5f) continue;
            PointF pt = scale(landmark.getPosition());
            boolean isLower = LOWER_BODY.contains(landmark.getLandmarkType());

            if (isLower) {
                // Glow
                boolean correct = result != null && result.leftFootCorrect
                        && result.rightFootCorrect && result.hipBalanceOk;
                glowPaint.setColor(correct ? 0x4422C55E : 0x44EF4444);
                canvas.drawCircle(pt.x, pt.y, 18f, glowPaint);

                // Joint dot
                jointPaint.setColor(correct ? 0xFF22C55E : 0xFFEF4444);
                canvas.drawCircle(pt.x, pt.y, 8f, jointPaint);
            } else {
                jointPaint.setColor(0xAAFFFFFF);
                canvas.drawCircle(pt.x, pt.y, 5f, jointPaint);
            }
        }
    }

    private PointF scale(PointF original) {
        float x = isFrontCamera
                ? getWidth() - original.x * scaleX
                : original.x * scaleX;
        float y = original.y * scaleY;
        return new PointF(x, y);
    }
}
