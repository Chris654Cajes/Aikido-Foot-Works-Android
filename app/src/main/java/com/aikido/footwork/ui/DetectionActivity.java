package com.aikido.footwork.ui;

import android.animation.ValueAnimator;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.aikido.footwork.R;
import com.aikido.footwork.db.DatabaseHelper;
import com.aikido.footwork.detection.FootworkAnalyzer;
import com.aikido.footwork.detection.SkeletonOverlayView;
import com.aikido.footwork.model.SessionRecord;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.pose.Pose;
import com.google.mlkit.vision.pose.PoseDetection;
import com.google.mlkit.vision.pose.PoseDetector;
import com.google.mlkit.vision.pose.accurate.AccuratePoseDetectorOptions;

import android.annotation.SuppressLint;
import android.content.pm.ActivityInfo;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DetectionActivity extends AppCompatActivity {

    public static final String EXTRA_FOOTWORK = "extra_footwork";

    // Session is 60 seconds total — slower pace gives user time to adjust
    private static final int SESSION_DURATION_MS = 60_000;

    // Pose analysis throttle — only analyze every 2 seconds so the user
    // has time to see feedback and correct their footwork before the next read
    private static final long ANALYSIS_INTERVAL_MS = 2_000;

    private static final int CAMERA_PERMISSION_CODE = 100;

    // UI
    private PreviewView cameraPreview;
    private SkeletonOverlayView skeletonOverlay;
    private TextView tvFootworkName, tvDetectionStatus, tvStatusLabel, tvStatusSubtitle;
    private TextView tvScoreValue, tvFeetLegs, tvRelaxation, tvTension, tvCountdown;
    private View statusColorBar, dotRecording, layoutRecording;
    private CircularProgressIndicator scoreProgress;
    private LinearProgressIndicator progressFeetLegs, progressRelaxation, progressTension;
    private MaterialButton btnStartStop;

    // Camera & ML
    private ExecutorService cameraExecutor;
    private PoseDetector poseDetector;
    private FootworkAnalyzer analyzer;
    private String targetFootwork;

    // Throttle — tracks when the last analysis was run
    private long lastAnalysisTime = 0;

    // Session state
    private boolean isSessionRunning = false;
    private CountDownTimer sessionTimer;
    private int remainingSeconds = SESSION_DURATION_MS / 1000;
    private DatabaseHelper db;
    private FootworkAnalyzer.AnalysisResult lastResult;

    private float accScore = 0, accFeet = 0, accRelax = 0, accTension = 0;
    private int frameCount = 0;
    private String lastStatus = FootworkAnalyzer.STATUS_MODERATE;

    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    // ---- Lifecycle ----------------------------------------------------------

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        targetFootwork = getIntent().getStringExtra(EXTRA_FOOTWORK);
        if (targetFootwork == null) targetFootwork = FootworkAnalyzer.FOOTWORK_TSUGI_ASHI;

        db = new DatabaseHelper(this);
        analyzer = new FootworkAnalyzer(targetFootwork);
        cameraExecutor = Executors.newSingleThreadExecutor();
        setupPoseDetector();

        inflateLayout();

        if (hasCameraPermission()) {
            startCamera();
        } else {
            ActivityCompat.requestPermissions(this,
                    new String[]{android.Manifest.permission.CAMERA}, CAMERA_PERMISSION_CODE);
        }
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        inflateLayout();
        startCamera();
        if (lastResult != null) updateHUD(lastResult, true);
        restoreSessionUI();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (sessionTimer != null) sessionTimer.cancel();
        if (cameraExecutor != null) cameraExecutor.shutdown();
        if (poseDetector != null) poseDetector.close();
    }

    // ---- Layout & views -----------------------------------------------------

    private void inflateLayout() {
        boolean isLandscape = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        setContentView(isLandscape
                ? R.layout.activity_detection_land
                : R.layout.activity_detection);
        bindViews();
        tvFootworkName.setText(targetFootwork);
        tvCountdown.setText(String.valueOf(remainingSeconds));
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        btnStartStop.setOnClickListener(v -> toggleSession());
        findViewById(R.id.btnRotate).setOnClickListener(v -> toggleOrientation());
    }

    private void bindViews() {
        cameraPreview      = findViewById(R.id.cameraPreview);
        skeletonOverlay    = findViewById(R.id.skeletonOverlay);
        tvFootworkName     = findViewById(R.id.tvFootworkName);
        tvDetectionStatus  = findViewById(R.id.tvDetectionStatus);
        tvStatusLabel      = findViewById(R.id.tvStatusLabel);
        tvStatusSubtitle   = findViewById(R.id.tvStatusSubtitle);
        tvScoreValue       = findViewById(R.id.tvScoreValue);
        tvFeetLegs         = findViewById(R.id.tvFeetLegs);
        tvRelaxation       = findViewById(R.id.tvRelaxation);
        tvTension          = findViewById(R.id.tvTension);
        tvCountdown        = findViewById(R.id.tvCountdown);
        statusColorBar     = findViewById(R.id.statusColorBar);
        dotRecording       = findViewById(R.id.dotRecording);
        layoutRecording    = findViewById(R.id.layoutRecording);
        scoreProgress      = findViewById(R.id.scoreProgress);
        progressFeetLegs   = findViewById(R.id.progressFeetLegs);
        progressRelaxation = findViewById(R.id.progressRelaxation);
        progressTension    = findViewById(R.id.progressTension);
        btnStartStop       = findViewById(R.id.btnStartStop);
    }

    // ---- Camera -------------------------------------------------------------

    private void setupPoseDetector() {
        AccuratePoseDetectorOptions options = new AccuratePoseDetectorOptions.Builder()
                .setDetectorMode(AccuratePoseDetectorOptions.STREAM_MODE)
                .build();
        poseDetector = PoseDetection.getClient(options);
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> future =
                ProcessCameraProvider.getInstance(this);

        future.addListener(() -> {
            try {
                ProcessCameraProvider provider = future.get();

                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(cameraPreview.getSurfaceProvider());

                CameraSelector cameraSelector = new CameraSelector.Builder()
                        .requireLensFacing(CameraSelector.LENS_FACING_FRONT)
                        .build();

                ImageAnalysis imageAnalysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build();

                imageAnalysis.setAnalyzer(cameraExecutor, this::analyzeFrame);

                provider.unbindAll();
                provider.bindToLifecycle(this, cameraSelector, preview, imageAnalysis);

                uiHandler.post(() ->
                        tvDetectionStatus.setText("Camera ready — position yourself fully"));

            } catch (Exception e) {
                uiHandler.post(() ->
                        tvDetectionStatus.setText("Camera error: " + e.getMessage()));
            }
        }, ContextCompat.getMainExecutor(this));
    }

    @androidx.camera.core.ExperimentalGetImage
    private void analyzeFrame(ImageProxy imageProxy) {
        if (imageProxy.getImage() == null) {
            imageProxy.close();
            return;
        }

        long now = System.currentTimeMillis();

        // Throttle: only run pose analysis every ANALYSIS_INTERVAL_MS (2 seconds).
        // The camera preview still streams live — only the scoring/HUD update is slowed.
        // This gives the user time to see the feedback and adjust before the next read.
        if (now - lastAnalysisTime < ANALYSIS_INTERVAL_MS) {
            imageProxy.close();
            return;
        }
        lastAnalysisTime = now;

        InputImage image = InputImage.fromMediaImage(
                imageProxy.getImage(),
                imageProxy.getImageInfo().getRotationDegrees()
        );

        poseDetector.process(image)
                .addOnSuccessListener(pose -> {
                    FootworkAnalyzer.AnalysisResult result = analyzer.analyze(pose);
                    lastResult = result;

                    skeletonOverlay.updatePose(pose, result,
                            imageProxy.getWidth(), imageProxy.getHeight(), true);

                    if (isSessionRunning && pose.getAllPoseLandmarks().size() > 0) {
                        accScore   += result.score;
                        accFeet    += result.feetLegsPct;
                        accRelax   += result.relaxationPct;
                        accTension += result.tensionPct;
                        frameCount++;
                        lastStatus = result.status;
                    }

                    uiHandler.post(() -> updateHUD(result, pose.getAllPoseLandmarks().size() > 0));
                })
                .addOnFailureListener(e ->
                        uiHandler.post(() -> tvDetectionStatus.setText("Detection error")))
                .addOnCompleteListener(t -> imageProxy.close());
    }

    // ---- HUD ----------------------------------------------------------------

    private void updateHUD(FootworkAnalyzer.AnalysisResult result, boolean poseDetected) {
        if (!poseDetected) {
            boolean isLandscape = getResources().getConfiguration().orientation
                    == Configuration.ORIENTATION_LANDSCAPE;
            tvDetectionStatus.setText(isLandscape
                    ? "Step back — show full body (landscape helps!)"
                    : "Step back — show full body in frame");
            return;
        }

        boolean isLandscape = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        tvDetectionStatus.setText(isLandscape
                ? "Landscape · Full-body tracking active"
                : "Pose detected · Tracking active");

        animateProgress(scoreProgress, result.score);
        tvScoreValue.setText(String.valueOf(result.score));
        animateColorForScore(tvScoreValue, result.score);

        tvFeetLegs.setText((int) result.feetLegsPct + "%");
        progressFeetLegs.setProgress((int) result.feetLegsPct);

        tvRelaxation.setText((int) result.relaxationPct + "%");
        progressRelaxation.setProgress((int) result.relaxationPct);

        tvTension.setText((int) result.tensionPct + "%");
        progressTension.setProgress((int) result.tensionPct);

        applyStatus(result.status);
    }

    private void applyStatus(String status) {
        int color;
        String label, subtitle;
        switch (status) {
            case FootworkAnalyzer.STATUS_RELAXED:
                color    = getColor(R.color.status_relaxed);
                label    = "RELAXED";
                subtitle = "Body is fluid — great form!";
                break;
            case FootworkAnalyzer.STATUS_TENSE:
                color    = getColor(R.color.status_tense);
                label    = "TENSE";
                subtitle = "Relax shoulders & hands";
                break;
            default:
                color    = getColor(R.color.status_moderate);
                label    = "MODERATE";
                subtitle = "Breathe, soften upper body";
                break;
        }
        tvStatusLabel.setText(label);
        tvStatusLabel.setTextColor(color);
        tvStatusSubtitle.setText(subtitle);
        statusColorBar.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(color));

        saveSession();
    }

    // ---- Session ------------------------------------------------------------

    private void toggleSession() {
        if (isSessionRunning) stopSession(true);
        else startSession();
    }

    private void startSession() {
        isSessionRunning = true;
        accScore = accFeet = accRelax = accTension = 0;
        frameCount = 0;
        remainingSeconds = SESSION_DURATION_MS / 1000;
        lastStatus = FootworkAnalyzer.STATUS_MODERATE;
        lastAnalysisTime = 0; // reset throttle so first read is immediate
        restoreSessionUI();

        sessionTimer = new CountDownTimer(SESSION_DURATION_MS, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                remainingSeconds = (int)(millisUntilFinished / 1000);
                tvCountdown.setText(String.valueOf(remainingSeconds));
                if (remainingSeconds <= 10)
                    tvCountdown.setTextColor(getColor(R.color.status_tense));
                else if (remainingSeconds <= 20)
                    tvCountdown.setTextColor(getColor(R.color.status_moderate));
                else
                    tvCountdown.setTextColor(getColor(R.color.white_pure));
            }
            @Override
            public void onFinish() { stopSession(false); }
        }.start();
    }

    private void stopSession(boolean manual) {
        isSessionRunning = false;
        if (sessionTimer != null) sessionTimer.cancel();
        remainingSeconds = SESSION_DURATION_MS / 1000;

        btnStartStop.setText("START SESSION");
        btnStartStop.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(getColor(R.color.indigo_600)));
        btnStartStop.setVisibility(View.VISIBLE); // always keep button visible
        layoutRecording.setVisibility(View.INVISIBLE);
        dotRecording.clearAnimation();
        tvCountdown.setText("60");
        tvCountdown.setTextColor(getColor(R.color.white_pure));

        // Only save if we actually captured frames
        if (frameCount > 0) saveSession();
    }

    private void restoreSessionUI() {
        if (isSessionRunning) {
            btnStartStop.setText("STOP SESSION");
            btnStartStop.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(getColor(R.color.status_tense)));
            layoutRecording.setVisibility(View.VISIBLE);
            startRecordingBlink();
        } else {
            btnStartStop.setText("START SESSION");
            btnStartStop.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(getColor(R.color.indigo_600)));
            layoutRecording.setVisibility(View.INVISIBLE);
        }
        tvCountdown.setText(String.valueOf(remainingSeconds));
    }

    private void saveSession() {
        float avgScore   = accScore / frameCount;
        float avgFeet    = accFeet / frameCount;
        float avgRelax   = accRelax / frameCount;
        float avgTension = accTension / frameCount;
        SessionRecord record = new SessionRecord(
                (int) avgScore, avgFeet, avgRelax, avgTension,
                lastStatus, targetFootwork, SESSION_DURATION_MS / 1000);
        db.insertSession(record);
        uiHandler.post(() ->
                tvDetectionStatus.setText("Session saved! Score: " + (int) avgScore));
    }

    // ---- Helpers ------------------------------------------------------------

    private void startRecordingBlink() {
        dotRecording.clearAnimation();
        AlphaAnimation blink = new AlphaAnimation(0.2f, 1.0f);
        blink.setDuration(600);
        blink.setRepeatMode(Animation.REVERSE);
        blink.setRepeatCount(Animation.INFINITE);
        dotRecording.startAnimation(blink);
    }

    private void animateProgress(CircularProgressIndicator indicator, int target) {
        ValueAnimator anim = ValueAnimator.ofInt(indicator.getProgress(), target);
        anim.setDuration(400);
        anim.addUpdateListener(a -> indicator.setProgress((int) a.getAnimatedValue()));
        anim.start();
    }

    private void animateColorForScore(TextView tv, int score) {
        int color;
        if (score >= 80)      color = getColor(R.color.indigo_300);
        else if (score >= 60) color = getColor(R.color.status_relaxed);
        else if (score >= 40) color = getColor(R.color.status_moderate);
        else                  color = getColor(R.color.status_tense);
        tv.setTextColor(color);
    }

    @SuppressLint("SourceLockedOrientationActivity")
    private void toggleOrientation() {
        int current = getResources().getConfiguration().orientation;
        if (current == Configuration.ORIENTATION_LANDSCAPE) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        } else {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        }
    }

    private boolean hasCameraPermission() {
        return ContextCompat.checkSelfPermission(this, android.Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == CAMERA_PERMISSION_CODE
                && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        }
    }
}