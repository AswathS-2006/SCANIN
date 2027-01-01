# Smart Attendance — Dynamic QR Code Classroom Attendance App

Smart Attendance is a native Android application built with **Kotlin**, **Jetpack Compose**, **Material Design 3**, **CameraX**, **ZXing**, **Firebase Authentication (Google Sign-In)**, and **Cloud Firestore**.

Teachers create classes and generate time-bound dynamic QR codes backed by 256-bit cryptographically random tokens. Students scan the live QR code with their smartphone camera (or paste the session payload when testing in an emulator without a webcam). Every check-in is validated against **server expiry time**, **SHA-256 token hash**, **active session lock**, and **atomic duplicate prevention** directly inside Zero-Trust Firestore Security Rules—with a full **Local Guest Mode** available to try the entire workflow without signing in.

---

## Table of Contents

1. [Key Features](#key-features)
2. [Technology Stack](#technology-stack)
3. [Project Folder Structure](#project-folder-structure)
4. [Step-by-Step Working Flow](#step-by-step-working-flow)
   - [Step 1: Launching & Authentication (Google Sign-In vs. Guest Mode)](#step-1-launching--authentication-google-sign-in-vs-guest-mode)
   - [Step 2: Account Setup & Role Selection](#step-2-account-setup--role-selection)
   - [Step 3: Teacher Workflow — Managing Classes](#step-3-teacher-workflow--managing-classes)
   - [Step 4: Teacher Workflow — Generating a Dynamic QR Session](#step-4-teacher-workflow--generating-a-dynamic-qr-session)
   - [Step 5: Student Workflow — Scanning & Verifying QR Attendance](#step-5-student-workflow--scanning--verifying-qr-attendance)
   - [Step 6: Attendance Confirmation (Verified vs. Rejected)](#step-6-attendance-confirmation-verified-vs-rejected)
   - [Step 7: Viewing Student History & Teacher Reports](#step-7-viewing-student-history--teacher-reports)
   - [Step 8: Switching Roles, Editing Profile & Signing Out](#step-8-switching-roles-editing-profile--signing-out)
5. [Testing Both Roles Quickly in Guest Mode](#testing-both-roles-quickly-in-guest-mode)
6. [How the Anti-Proxy QR Security Works](#how-the-anti-proxy-qr-security-works)
7. [Cloud Firestore Database Schema](#cloud-firestore-database-schema)
8. [Firestore Security Rules Summary](#firestore-security-rules-summary)
9. [Running Security Rule Tests Locally](#running-security-rule-tests-locally)
10. [Adaptive UI, Typography & Visual Polish](#adaptive-ui-typography--visual-polish)
11. [Known Limitations & Future Enhancements](#known-limitations--future-enhancements)

---

## Key Features

### Authentication & Access
- **Google Sign-In** via Jetpack Credential Manager (`GetSignInWithGoogleOption`) with silent startup auto sign-in (`GetGoogleIdOption`) for returning users.
- **Continue as Guest** local in-memory mode (`LocalGuestAttendanceStore`) that mirrors every security check (SHA-256 hash verification, expiry checking, terminal session lock, and duplicate rejection) with zero unauthenticated network calls.
- **Role Switcher** inside the top-right account menu so users can seamlessly move between **Teacher** and **Student** workspaces.

### Teacher Workspace
- **Dashboard (`TeacherDashboardScreen`)**: Live KPI tiles for total classes, active QR sessions right now, and total verified student scans, plus quick navigation cards and recent session history with one-tap **End** buttons.
- **Class Management (`ClassManagementScreen`)**: Create classes/subjects with validation (subject name, class/section, optional subject code), delete classes, or jump straight to QR generation for any class.
- **Dynamic QR Generator (`QRGeneratorScreen`)**: Pick a class, choose a validity window (`1`, `2`, `5`, `10`, or `15` minutes), generate a crisp ZXing QR code with a live `JetBrains Mono` countdown timer, linear progress bar, real-time scanned count, **Copy Code** button for emulator testing, and **End Now** terminal session lock.
- **Attendance Reports (`AttendanceReportScreen`)**: Filter verified check-ins by class/subject chip, view KPI totals (Present Scans, Unique Students, Sessions), and inspect newest-first student attendance records.

### Student Workspace
- **Dashboard (`StudentDashboardScreen`)**: Displays student ID badge, verified present count, subjects tracked, prominent **Scan Attendance QR** action button, and recent check-ins.
- **QR Scanner (`QRScannerScreen`)**: Runtime `CAMERA` permission handling with a friendly recovery card if denied, live CameraX `PreviewView` + ZXing Y-plane `ImageAnalysis` decoder, flashlight/torch toggle, and a **Paste Code** dialog for emulators without a webcam.
- **Attendance Confirmation (`AttendanceConfirmationScreen`)**: Clear **Attendance Verified** (emerald) or **Attendance Rejected / Invalid / Already Marked** (crimson) outcome card showing subject, class, timestamp, and retry/done actions.
- **Attendance History (`AttendanceHistoryScreen`)**: Subject filter chips, present & subject counters, and a date-wise list of verified records.

---

## Technology Stack

| Layer | Technology |
|---|---|
| Language | Kotlin |
| UI Framework | Jetpack Compose + Material Design 3 + Edge-to-Edge (`WindowInsets`) |
| Adaptive Layout | `BoxWithConstraints` (`NavigationBar` on phones, `NavigationRail` on tablets/foldables) |
| Architecture | MVVM (`ViewModel` + `StateFlow` + `AttendanceDataSource` repository abstraction) |
| QR Engine | ZXing Core `3.5.3` (QR encoding & YUV frame decoding) |
| Camera | CameraX (`camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view` `1.5.0`) |
| Image Loading | Coil Compose `2.7.0` |
| Typography | Bundled local Google Fonts (`Plus Jakarta Sans` & `JetBrains Mono`) |
| Authentication | Firebase Authentication + Jetpack Credential Manager (Google Sign-In) |
| Cloud Database | Cloud Firestore (named database configured via `firebase_applet_config.xml`) |
| Security & Testing | Zero-Trust `firestore.rules`, `firebase-blueprint.json`, `firestore.test.js` (`@firebase/rules-unit-testing`) |

---

## Project Folder Structure

```text
SmartAttendance/
├── README.md                          # Complete documentation & step-by-step guide
├── firebase.json                      # Single-database Firestore emulator config (port 8085)
├── firebase-blueprint.json            # Intermediate Representation schema for all collections
├── firestore.rules                    # Zero-Trust Firestore security rules
├── firestore.test.js                  # Automated emulator security tests (node:test)
├── metadata.json                      # Platform identity metadata
├── settings.gradle.kts                # Project root name ("SmartAttendance")
├── gradle/libs.versions.toml          # Version catalog (includes ZXing, CameraX, Firebase, etc.)
└── app/
    ├── build.gradle.kts               # App module configuration & dependencies
    ├── google-services.json           # Provisioned Firebase Android config
    └── src/main/
        ├── AndroidManifest.xml        # INTERNET & CAMERA permissions
        ├── res/
        │   ├── drawable/              # Adaptive icon layers & auth hero illustration
        │   ├── font/                  # plus_jakarta_sans.ttf & jetbrains_mono.ttf
        │   ├── mipmap-*/              # Custom adaptive & round launcher icons
        │   └── values/
        │       ├── strings.xml        # app_name = "Smart Attendance"
        │       └── firebase_applet_config.xml  # Named firestore_database_id
        └── java/com/example/
            ├── MainActivity.kt        # Edge-to-edge host, auth gating, key(uid) ViewModel factory
            ├── data/
            │   ├── AttendanceDataSource.kt     # Common interface for Cloud & Guest stores
            │   ├── SmartAttendanceRepository.kt # Cloud Firestore implementation (snapshots() Flows)
            │   ├── LocalGuestAttendanceStore.kt # In-memory Guest Mode implementation
            │   ├── Models.kt                   # @Keep @IgnoreExtraProperties data classes & UiState
            │   └── FirestoreErrorHandler.kt    # Structured JSON Firestore error logger
            ├── util/
            │   └── QRCodeUtils.kt     # SecureRandom token, SHA-256 hash, JSON codec, ZXing bitmap
            └── ui/
                ├── AppShell.kt        # Adaptive NavigationBar/Rail, TopAppBar, role menu, BackHandler
                ├── auth/
                │   ├── AuthHelpers.kt # Credential Manager sign-in, auto-login & NonCancellable sign-out
                │   └── AuthScreen.kt  # Welcome screen with Google Sign-In & Continue as Guest
                ├── components/
                │   └── SharedComponents.kt # StatTile, StatusBadge, AttendanceRecordCard, QrCodeImage
                ├── screens/
                │   ├── ProfileSetupScreen.kt
                │   ├── TeacherDashboardScreen.kt
                │   ├── ClassManagementScreen.kt
                │   ├── QRGeneratorScreen.kt
                │   ├── AttendanceReportScreen.kt
                │   ├── StudentDashboardScreen.kt
                │   ├── QRScannerScreen.kt
                │   ├── AttendanceConfirmationScreen.kt
                │   └── AttendanceHistoryScreen.kt
                ├── viewmodel/
                │   └── SmartAttendanceViewModel.kt # Two-tier Flow error handling, countdown timer, actions
                └── theme/
                    ├── Color.kt       # Academic Indigo + Emerald Verified semantic palette
                    ├── Type.kt        # Plus Jakarta Sans + JetBrains Mono Typography
                    └── Theme.kt       # Light/Dark Material 3 theme & Shapes
```

---

## Step-by-Step Working Flow

### Step 1: Launching & Authentication (Google Sign-In vs. Guest Mode)
1. When the app launches, `MainActivity` enables edge-to-edge rendering and listens to `FirebaseAuth.AuthStateListener`.
2. While unauthenticated (and not in Guest Mode), the app renders **`AuthScreen`** with two options:
   - **Sign in with Google**: Uses Jetpack Credential Manager (`GetSignInWithGoogleOption`). Returning users also trigger silent auto sign-in (`GetGoogleIdOption`). All data syncs to Cloud Firestore under the user's verified Google UID.
   - **Continue as Guest**: Enters a purely local, in-memory workspace (`LocalGuestAttendanceStore`) without touching Firebase Auth or Firestore. Data resets when the user selects **Exit Guest Mode**.
3. No unauthenticated Firestore queries or snapshot listeners are ever attached on cold start.

### Step 2: Account Setup & Role Selection
1. **Google Sign-In (First Time)**: If no profile exists in `users/{uid}`, `ProfileSetupScreen` prompts the user to:
   - Select their starting role (**Student** or **Teacher**).
   - Enter their **Full Name** (2–100 characters).
   - Enter their **Roll Number / Student ID** or optional **Faculty ID** (up to 40 characters).
2. Saving creates `users/{uid}` using server timestamps (`FieldValue.serverTimestamp()`).
3. **Guest Mode**: Opens immediately with a pre-configured `Guest User` profile (`GUEST-01`) marked by an amber **`GUEST · TEACHER`** / **`GUEST · STUDENT`** badge in the top bar. Users can edit the name/ID or switch roles anytime.

### Step 3: Teacher Workflow — Managing Classes
1. Open the **Classes** tab (or tap the **Classes** quick card on the Home dashboard).
2. Tap the **+** floating action button to open the **Add New Class** dialog.
3. Fill in:
   - **Subject Name** (required, 2–120 characters, e.g., `Artificial Intelligence`).
   - **Class / Section** (required, 2–100 characters, e.g., `CSE - Section A`).
   - **Subject Code** (optional, up to 40 characters, e.g., `CS301`).
4. Tap **Create**. The class is saved to `classes/{classId}` (or in-memory store in Guest Mode) and immediately appears in the list.
5. Each class card provides:
   - **QR Icon**: Jumps directly to **QR Code** generation with that class pre-selected.
   - **Delete Icon**: Removes the class record.

### Step 4: Teacher Workflow — Generating a Dynamic QR Session
1. Open the **QR Code** tab (or tap **Generate QR Session** on the Home dashboard).
2. Select a class from the **Class & Subject** dropdown.
3. Choose a **Validity Duration** chip: `1 min`, `2 min`, `5 min`, `10 min`, or `15 min`.
4. Tap **Generate Dynamic QR**:
   - The app generates a cryptographically random **256-bit token** (`SecureRandom`, 64 lowercase hex characters).
   - Computes its **SHA-256 hash** (`tokenHash`).
   - Writes the session document to `sessions/{sessionId}` with **`tokenHash` only** (the raw token never leaves the teacher's QR bitmap/payload!).
   - Encodes the QR payload JSON into a crisp high-contrast ZXing bitmap:
     ```json
     {
       "v": 1,
       "sid": "<sessionId>",
       "tok": "<raw-256-bit-hex-token>",
       "cid": "<classId>",
       "cls": "<className>",
       "sub": "<subjectName>",
       "tid": "<teacherUid>"
     }
     ```
5. While active, the screen displays:
   - Status badge: **`LIVE SESSION`** (emerald), **`EXPIRING SOON`** (amber at ≤30s remaining), **`EXPIRED`** / **`SESSION ENDED`** (crimson).
   - Live scanned student count (`X scanned`).
   - Live `MM:SS` countdown timer and progress bar.
   - **Copy Code**: Copies the QR JSON payload to the clipboard for testing on emulators without a camera.
   - **End Now**: Updates `sessions/{sessionId}.active` to `false`. Due to the **terminal state lock** in `firestore.rules`, once ended, a session can never be reopened.

### Step 5: Student Workflow — Scanning & Verifying QR Attendance
1. Open the **Scan** tab (or tap **Scan Attendance QR** on the Student Home dashboard).
2. On first visit, the app requests the runtime **`CAMERA`** permission:
   - **Granted**: Launches the live CameraX back-camera preview with a centered emerald viewfinder frame and a real-time ZXing YUV frame analyzer.
   - **Denied**: Shows a **Camera Permission Required** card with a **Grant Camera Permission** recovery button and an **Enter / Paste Session Code** button.
3. Additional scanner controls:
   - **Flash On / Flash Off**: Toggles the device camera torch.
   - **Paste Code**: Opens a dialog pre-filled with the clipboard JSON payload (if one starts with `{`) so emulator users can verify sessions without pointing a physical webcam.
4. Once a QR payload is decoded:
   - `QRCodeUtils.parseQrPayload()` verifies the JSON structure.
   - Checks locally if the student's history already contains that `sessionId` for instant duplicate feedback.
   - Computes `tokenHash = sha256Hex(payload.token)`.
   - Writes the immutable attendance record to the deterministic path **`attendance/{sessionId}_{studentUid}`**.

### Step 6: Attendance Confirmation (Verified vs. Rejected)
Immediately after validation completes, `AttendanceConfirmationScreen` displays the result:
- **Verified (Emerald Checkmark)**: Shows subject name, class/section, and verified timestamp. Pressing **Back to Dashboard** returns to the Student Home screen.
- **Rejected (Crimson Cross)**: Explains the failure reason (invalid QR format, already marked present, expired timer, ended session, mismatched token hash, or connectivity error) and provides both **Back to Dashboard** and **Try Scanning Again** buttons.

### Step 7: Viewing Student History & Teacher Reports
- **Student History (`History` tab)**:
  - Summary KPI tiles for total **Present** check-ins and **Subjects** tracked.
  - Horizontal **Subject Filter Chips** (`All Subjects` + each unique subject).
  - Chronological list (newest first) of verified check-in cards.
- **Teacher Reports (`Reports` tab)**:
  - Horizontal **Class Filter Chips** (`All Classes` + each owned class).
  - Summary KPI tiles for **Present Scans**, unique **Students**, and **Sessions**.
  - Live-updating list (newest first) showing student name, roll number/ID, subject, class, timestamp, and `PRESENT` badge.

### Step 8: Switching Roles, Editing Profile & Signing Out
Tap the **profile icon** in the top-right app bar to open the account menu:
- Displays current user's name and email (or `guest@local.demo` in Guest Mode).
- **Switch to Student / Switch to Teacher**: Instantly switches the workspace role and navigation tabs.
- **Edit Profile**: Opens `ProfileSetupScreen` to update Name, Student/Faculty ID, or default role.
- **Sign Out / Exit Guest Mode**:
  - For Google users: clears Credential Manager state and signs out of Firebase Auth safely inside `withContext(NonCancellable)`.
  - For Guest users: clears the in-memory guest session and returns to `AuthScreen`.

---

## Testing Both Roles Quickly in Guest Mode

You can test the full Teacher → QR → Student → Reports lifecycle on a single phone or emulator in under a minute:

1. Tap **Continue as Guest** on the sign-in screen.
2. You start in **`GUEST · TEACHER`** mode → open **Classes** → tap **+** → add a class (e.g., `Artificial Intelligence`, `CSE - A`, `CS301`).
3. Open **QR Code** → select the class → pick `5 min` → tap **Generate Dynamic QR**.
4. Tap **Copy Code** under the QR image.
5. Tap the top-right **profile icon** → **Switch to Student**.
6. Open **Scan** → tap **Paste Code** → tap **Verify**.
7. Observe the emerald **Attendance Verified** screen, then check **History**.
8. Try pasting the same code again → rejected as **Already Marked**.
9. Switch back to **Teacher** → open **Reports** → confirm your verified scan appears live!

---

## How the Anti-Proxy QR Security Works

Even without separate Cloud Functions, Smart Attendance enforces **Zero-Trust server-side verification** directly in `firestore.rules` (and mirrors the exact same checks in `LocalGuestAttendanceStore` for Guest Mode):

1. **Private Session Tokens**: Only the owning teacher can `get` or `list` documents in `sessions/{sessionId}`. Students cannot read `tokenHash` from Firestore.
2. **SHA-256 Proof of Scan**: Only someone who physically saw the live QR bitmap has the raw 256-bit `tok`. When submitting `attendance`, the client hashes `tok` into `tokenHash`, and Firestore rules verify `incoming().tokenHash == get(session).data.tokenHash`.
3. **Server-Clock Expiry Enforcement**: Rules check `request.time <= get(session).data.expiresAt`. Changing the phone's system clock backwards cannot bypass expiry.
4. **Terminal Session Lock**: When a teacher taps **End Now**, `active` becomes `false` permanently (`existing().active == true && incoming().active == false`). Rules reject any scan once `active == false` and forbid teachers from reopening ended sessions.
5. **Atomic Duplicate Prevention**: Document IDs are strictly enforced as `{sessionId}_{studentUid}` and `allow update, delete: if false;` ensures each student can only record attendance once per session.

---

## Cloud Firestore Database Schema

All collection paths and field names match 1:1 across `firebase-blueprint.json`, `firestore.rules`, `Models.kt`, `SmartAttendanceRepository.kt`, and `firestore.test.js`.

### 1. `/users/{userId}`
| Field | Type | Constraints |
|---|---|---|
| `userId` | string | Matches `request.auth.uid` (immutable) |
| `name` | string | 2–100 characters |
| `email` | string | 5–160 characters (immutable on update) |
| `studentId` | string | 0–40 characters |
| `role` | string | `"student"` or `"teacher"` |
| `createdAt` | timestamp | Server timestamp (`<= request.time`, immutable) |
| `updatedAt` | timestamp | Server timestamp (`<= request.time`) |

### 2. `/classes/{classId}`
| Field | Type | Constraints |
|---|---|---|
| `className` | string | 2–100 characters |
| `subjectName` | string | 2–120 characters |
| `subjectCode` | string | Optional, 0–40 characters |
| `teacherId` | string | Matches owning teacher UID (immutable) |
| `createdAt` | timestamp | Server timestamp (`<= request.time`, immutable) |
| `updatedAt` | timestamp | Server timestamp (`<= request.time`) |

### 3. `/sessions/{sessionId}`
| Field | Type | Constraints |
|---|---|---|
| `classId` | string | Existing class ID owned by teacher |
| `className` | string | Denormalized class label (2–100 chars) |
| `subjectName` | string | Denormalized subject title (2–120 chars) |
| `teacherId` | string | Owning teacher UID (immutable) |
| `tokenHash` | string | 64-char lowercase hex SHA-256 digest (immutable) |
| `durationMinutes` | integer | `1` to `60` |
| `active` | boolean | Starts `true`; terminal lock once set to `false` |
| `expiresAt` | timestamp | `> request.time` and `<= request.time + 65m` on create |
| `createdAt` | timestamp | Server timestamp (`<= request.time`, immutable) |

### 4. `/attendance/{sessionId}_{studentUid}`
| Field | Type | Constraints |
|---|---|---|
| `studentUid` | string | Matches `request.auth.uid` |
| `studentId` | string | 0–40 characters |
| `studentName` | string | 2–100 characters |
| `classId` | string | Matches `session.classId` |
| `className` | string | Matches `session.className` |
| `subjectName` | string | Matches `session.subjectName` |
| `teacherId` | string | Matches `session.teacherId` |
| `sessionId` | string | Associated session document ID |
| `tokenHash` | string | 64-char lowercase hex matching `session.tokenHash` |
| `status` | string | Strictly `"present"` |
| `attendanceTime` | timestamp | Server timestamp (`<= request.time`) |

---

## Firestore Security Rules Summary

- **Global Default Deny**: `match /{document=**} { allow read, write: if false; }`.
- **`users/{userId}`**: Strictly owner-only `get`, `create`, `update`, `delete`. Collection `list` is forbidden to prevent email/PII enumeration.
- **`classes/{classId}`**: Owner-only read/list/update/delete; `create` requires `role == 'teacher'`.
- **`sessions/{sessionId}`**: Strictly owner-only `get`/`list`/`delete`; `create` verifies parent class ownership and expiry bounds; `update` allows only `active: true → false`.
- **`attendance/{attendanceId}`**: Read/list scoped strictly to `studentUid == uid` or `teacherId == uid`. `create` validates exact deterministic ID, active session, server clock expiry, and SHA-256 `tokenHash`. `update` and `delete` are forbidden.

---

## Running Security Rule Tests Locally

Automated emulator tests live in `firestore.test.js` and verify unauthenticated denial, profile isolation, role restrictions, private `tokenHash` protection, terminal session locking, server-clock expiry rejection, SHA-256 mismatch rejection, duplicate-scan locking, and query filter alignment.

1. Start the Firestore emulator (configured in `firebase.json` on port `8085`):
   ```bash
   firebase emulators:start --only firestore --project demo-no-project
   ```
2. Run the Node test suite:
   ```bash
   FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
   ```
3. Build the Android project:
   ```bash
   ./gradlew :app:compileDebugKotlin
   ```

---

## Adaptive UI, Typography & Visual Polish

- **Brand Palette**: Academic Deep Indigo (`#1E3A8A`) & Royal Blue (`#2563EB`) paired with Verified Emerald (`#059669`), Amber Warning (`#B45309`), and Crimson Error (`#DC2626`), with full Light & Dark Material 3 theme support.
- **Typography**: `Plus Jakarta Sans` for crisp UI headings and body copy, paired with `JetBrains Mono` for countdown timers, student IDs, status badges, and KPI counters.
- **Custom Launcher Icon**: Adaptive square and round launcher icons centered inside the safe zone on `#1E3882`.
- **Responsive Navigation**: Automatically switches between bottom `NavigationBar` on compact screens and side `NavigationRail` on medium/expanded screens (`>= 600.dp`).
- **Accessibility**: Minimum `48.dp` interactive touch targets, descriptive content descriptions, proper `WindowInsets.safeDrawing` / `navigationBars` handling, and `testTag` identifiers across all primary controls.

---

## Known Limitations & Future Enhancements

- **Known Limitation**: Time-bound expiry, SHA-256 hashing, and one-scan locking stop late reuse, guessing, and duplicates—but a student inside the classroom could still photograph and forward a live QR code before it expires. Also, Guest Mode keeps data strictly in memory for the current session.
- **Planned Enhancements**:
  1. **Classroom GPS / Wi-Fi Geofencing** to verify physical proximity during scanning.
  2. **Auto-Rotating QR Tokens** refreshing every 10–15 seconds automatically.
  3. **CSV / PDF Attendance Export** from the Teacher Reports screen for institutional records.
  4. **Institutional Role Verification** (invite codes or admin approval) for multi-faculty campus deployments.
