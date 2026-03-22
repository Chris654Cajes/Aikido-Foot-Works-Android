# ⛩️ Aikido Footwork Detector — Android App

An AI-powered Android application that uses the **selfie camera** and **ML Kit Pose Detection** to analyze and score Aikido footwork (Ashi Sabaki) in real time, with automatic session recording and a filterable history view.

---

## 🎨 UI Theme
- **Colors**: White · Black · Indigo Blue (`#3D27C0`)
- **Style**: Dark martial arts aesthetic — condensed type, glowing skeleton, metric HUD
- **Fully offline** — no internet required after first build

---

## 📱 Screens

### 1. Main Screen (`MainActivity`)
- Select one of 8 Aikido footwork patterns (horizontal scroll cards with kanji)
- View lifetime stats: total sessions, best score, avg relaxation
- Launch training or view records

### 2. Detection Screen (`DetectionActivity`)
- **Selfie camera** with live **virtual skeleton overlay**
  - Green bones/joints = correct lower body form
  - Red bones/joints = incorrect or misaligned
  - Translucent indigo = upper body (arms, shoulders, elbows)
- **30-second session** (slow pace so user has time to adjust arms, shoulders, elbows, hands)
- Live HUD shows:
  - **Score** (0–100) with circular progress ring
  - **Status** — RELAXED / MODERATE / TENSE with color indicator
  - **Feet & Legs %** · **Relaxation %** · **Tension %** — each with progress bars
  - **Countdown timer** (color changes as it approaches 0)
- Pulsing **REC** indicator while session is active
- **Auto-saves** to SQLite when session ends (average of all frames)

### 3. Records Screen (`RecordsActivity`)
Shows all past sessions with full metrics per record:
- Footwork type, status badge, datetime
- Score · Feet/Legs % · Relaxation % · Tension % · Duration

#### Filtering & Sorting
| Control | Options |
|---|---|
| Sort By | Date · Score · Relaxation · Feet & Legs |
| Filter Status | All · Relaxed · Moderate · Tense |
| Reset Filter | Clears all filters back to default |
| Clear All | Deletes all records (with confirmation) |

---

## 🤖 How Detection Works

### Lower Body (Feet & Legs Score — 70% of total)
Uses `PoseLandmark` points: hips, knees, ankles, heels, toe-tips.

Per-footwork heuristics:
| Footwork | Detection Logic |
|---|---|
| **Tsugi-ashi** | Minimal ankle gap (shuffling) |
| **Ayumi-ashi** | Forward-backward foot separation |
| **Okuri-ashi** | Consistent width between feet |
| **Tenkan** | Hip rotation angle detected |
| **Irimi-Tenkan** | Wide stance + hip rotation combined |
| **Tenshin** | Diagonal spread of feet |
| **Tenkai** | Feet close, pivot detected |
| **Kosa-ashi** | Left ankle crosses right in X axis |

Also checks: **hip balance** (level hips), **knee-over-toe alignment**, **heel-toe angle**.

### Upper Body Relaxation (30% of total)
Analyzes shoulders, elbows, wrists to detect tension:
- **Shoulder elevation** ratio to hips (raised = tense)
- **Shoulder symmetry** (asymmetric = tense)
- **Elbow angle** — ideal 100–160° for relaxed guard
- **Wrist position** — hanging naturally below elbow = relaxed

### Status
| Score Range | Status | Color |
|---|---|---|
| Relaxation ≥ 65% | RELAXED | 🟢 Green |
| 35–65% | MODERATE | 🟡 Amber |
| < 35% | TENSE | 🔴 Red |

---

## 🗄️ Database Schema (SQLite)

**Table: `sessions`**
| Column | Type | Description |
|---|---|---|
| `_id` | INTEGER PK | Auto-increment |
| `score` | INTEGER | 0–100 combined score |
| `feet_legs_pct` | REAL | % lower body correctness |
| `relaxation_pct` | REAL | % relaxation |
| `tension_pct` | REAL | % tension |
| `status` | TEXT | RELAXED / MODERATE / TENSE |
| `footwork_type` | TEXT | e.g., "Tsugi-ashi" |
| `datetime_taken` | TEXT | yyyy-MM-dd HH:mm:ss |
| `duration_sec` | INTEGER | Session duration in seconds |

---

## 🏗️ Project Structure

```
app/src/main/
├── java/com/aikido/footwork/
│   ├── ui/
│   │   ├── MainActivity.java          # Home / footwork selector
│   │   ├── DetectionActivity.java     # Camera + live scoring
│   │   ├── RecordsActivity.java       # History + filter/sort
│   │   └── RecordsAdapter.java        # RecyclerView adapter
│   ├── detection/
│   │   ├── FootworkAnalyzer.java      # Pose → score + status logic
│   │   └── SkeletonOverlayView.java   # Canvas drawing on camera
│   ├── db/
│   │   └── DatabaseHelper.java        # SQLite CRUD
│   └── model/
│       └── SessionRecord.java         # Data model
└── res/
    ├── layout/
    │   ├── activity_main.xml
    │   ├── activity_detection.xml
    │   ├── activity_records.xml
    │   ├── item_record.xml
    │   └── item_footwork_card.xml
    ├── values/
    │   ├── colors.xml
    │   ├── strings.xml
    │   └── styles.xml
    └── drawable/
        └── (all gradient/shape drawables)
```

---

## ⚙️ Setup in Android Studio

1. **Open** Android Studio → `File > Open` → select the `AikidoFootwork` folder
2. **Sync** Gradle (`File > Sync Project with Gradle Files`)
3. **Connect** an Android device (API 24+) or start an emulator
4. **Run** the app (`Shift+F10` or green ▶ button)

> **Note**: The app uses the `CAMERA` permission. On first launch it will automatically request it. The selfie (front-facing) camera is used by default.

---

## 📦 Key Dependencies

```gradle
// ML Kit Pose Detection (accurate mode for body landmark tracking)
implementation 'com.google.mlkit:pose-detection-accurate:18.0.0-beta4'

// CameraX (lifecycle-aware camera)
implementation 'androidx.camera:camera-camera2:1.3.1'
implementation 'androidx.camera:camera-view:1.3.1'

// Material Design 3
implementation 'com.google.android.material:material:1.11.0'

// RecyclerView + CardView
implementation 'androidx.recyclerview:recyclerview:1.3.2'
implementation 'androidx.cardview:cardview:1.0.0'
```

---

## 🔧 Customization

- **Session Duration**: Change `SESSION_DURATION_MS` in `DetectionActivity.java` (default: 30,000ms)
- **Score Weights**: In `FootworkAnalyzer.analyze()`, adjust the 70/30 split:
  ```java
  result.score = (int)(feetLegsScore * 0.70f + relaxationScore * 0.30f);
  ```
- **Relaxation Thresholds**: Adjust `65f` (RELAXED) and `35f` (MODERATE) cutoffs
- **Add New Footwork**: Add to `FOOTWORK_NAMES[]` in `MainActivity` and a case in `FootworkAnalyzer.scoreFootworkSpecific()`

---

## 🥋 Aikido Footwork Covered

| # | Name | Japanese | Description |
|---|---|---|---|
| 1 | Tsugi-ashi | 継足 | Shuffling Step |
| 2 | Ayumi-ashi | 歩足 | Walking Step |
| 3 | Okuri-ashi | 送足 | Sliding Foot |
| 4 | Tenkan | 転換 | 180° Turning Pivot |
| 5 | Irimi-Tenkan | 入身転換 | Entering + Turning |
| 6 | Tenshin | 転身 | Diagonal Retreat |
| 7 | Tenkai | 転回 | Stationary Pivot |
| 8 | Kosa-ashi | 交足 | Cross Step |
