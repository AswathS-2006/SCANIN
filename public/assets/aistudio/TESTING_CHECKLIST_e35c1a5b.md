# Phase 7: Testing & Verification Checklist

## Automated Checks
1. **JVM Unit Tests (`SmartAttendanceUnitTest.java`)**
   ```bash
   ./gradlew testDebugUnitTest
   ```
   Verifies 256-bit `SecureRandom` token generation, SHA-256 hashing consistency, and POJO model contracts (`User`, `ClassModel`, `Session`, `Attendance`).

2. **Firestore Security Rules Linting**
   ```bash
   npx eslint firestore.rules
   ```
   Verifies Zero-Trust rules: public registration locked to `student`, `sessions` readable only by owning teacher/admin, and direct client writes to `attendance` blocked.

---

## 15 End-to-End Test Cases

| ID | Category | Scenario & Action | Expected Result |
|---|---|---|---|
| **TC-01** | Auth | Register new student with valid Name, Student ID, Email, and Password (`RegisterActivity`). | Firebase Auth user created; `users/{uid}` stored with `role: "student"`; routed to `StudentDashboardActivity`. |
| **TC-02** | Security | Attempt client-side Firestore create in `users/{uid}` with `role: "teacher"`. | Rejected (`PERMISSION_DENIED`) by `firestore.rules`; teacher role requires trusted admin grant. |
| **TC-03** | Auth | Submit login with invalid email format, short password (<6 chars), or wrong credentials. | Inline `TextInputLayout` error or FirebaseAuth error toast shown; no navigation occurs. |
| **TC-04** | Navigation | Sign in as Student vs Teacher (`LoginActivity`). | Student routes to `StudentDashboardActivity`; Teacher/Admin routes to `TeacherDashboardActivity` only. |
| **TC-05** | Auth | Tap "Forgot Password?" and submit a registered email. | Firebase `sendPasswordResetEmail()` dispatches link and confirms via Toast. |
| **TC-06** | Classes | Teacher adds a class (`CSE - Section A`, `CS301 · AI`) in `ClassManagementActivity`. | `classes/{classId}` saved in Firestore and immediately shown in teacher's class list and dashboard spinner. |
| **TC-07** | QR Engine | Teacher selects a class and 2-minute duration, then taps "Generate Dynamic QR". | `sessions/{sessionId}` saved with SHA-256 `tokenHash`, ZXing QR bitmap rendered, and `CountDownTimer` starts. |
| **TC-08** | Session | Teacher taps "End Attendance Session" mid-countdown. | `sessions/{sessionId}.active` set to `false`; QR dimmed; subsequent scans fail with session-ended message. |
| **TC-09** | Permissions | Student denies Camera permission in `QRScannerActivity`. | Shows "Camera Permission Required" card with "Grant Camera Permission" recovery button. |
| **TC-10** | Attendance | Student scans an active valid QR code (`QRScannerActivity`). | `submitAttendance` Cloud Function validates hash & server time; opens `AttendanceConfirmationActivity` (`Present`). |
| **TC-11** | Anti-Proxy | Student scans a QR code after the countdown expires. | Server `Timestamp.now() > expiresAt` fails (`deadline-exceeded`); confirmation screen shows `Rejected`. |
| **TC-12** | Anti-Proxy | Same student scans the same active QR code twice. | Transaction sees existing `attendance/{sessionId}_{studentUid}`; rejects with duplicate-attendance message. |
| **TC-13** | Security | Student scans a third-party URL QR code or modified JSON token. | `QRCodeUtils.parseQrPayload()` rejects malformed payload or Cloud Function rejects mismatched SHA-256 hash. |
| **TC-14** | Reports | Student opens `AttendanceHistoryActivity` and switches subject filter. | Overall & subject-wise % match Firestore records; RecyclerView filters and sorts newest-first without errors. |
| **TC-15** | Reports | Teacher opens `AttendanceReportActivity` and filters by Class & Session; student tries reading `sessions`. | Teacher sees matching student records and counts; student `sessions` query is denied by `firestore.rules`. |
