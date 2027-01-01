# MINI-PROJECT REPORT
## SMART ATTENDANCE APP USING QR CODE

---

### ABSTRACT
Classroom attendance management in educational institutions is traditionally conducted through manual roll calls or paper sign-in sheets. These approaches consume valuable lecture time, suffer from clerical errors, and are vulnerable to proxy attendance. The **Smart Attendance App Using QR Code** is an Android mobile application developed in **Java** and **XML** using **Firebase Authentication**, **Cloud Firestore**, **Firebase Cloud Functions**, and the **ZXing** barcode library to automate classroom attendance securely. Teachers generate unique, time-bound dynamic QR codes for each session, while students scan the code on their Android devices. All attendance submissions are validated server-side against trusted server timestamps and duplicate-prevention transactions, providing real-time subject-wise history and faculty reports.

---

### 1. INTRODUCTION & PROBLEM STATEMENT
Manual attendance consumes 5–10 minutes per lecture and introduces administrative overhead when aggregating monthly percentages. Existing static QR or spreadsheet workarounds fail when students share static QR images outside class or submit duplicate entries.

**Problems Addressed:**
- Time lost during daily manual roll calls.
- Lack of instant subject-wise attendance visibility for students.
- Proxy attendance caused by shared static codes or client-clock manipulation.
- Manual calculation errors in end-of-semester attendance reports.

---

### 2. OBJECTIVES
1. Design an intuitive Material Design 3 Android application strictly in **Java** and **XML** with 11 dedicated screens.
2. Enforce strict role separation between **Teacher/Admin** and **Student** accounts via Zero-Trust Firestore security rules.
3. Generate cryptographically random dynamic QR session codes (`SecureRandom` + `SHA-256`) with configurable expiry timers.
4. Validate scanned QR codes on trusted Firebase Cloud Functions (`submitAttendance`) to eliminate client-clock tampering and duplicate submissions.
5. Provide real-time `RecyclerView`-based attendance history and faculty class reports.

---

### 3. EXISTING VS. PROPOSED SYSTEM

| Aspect | Existing Manual System | Proposed Smart Attendance System |
|---|---|---|
| Speed | 5–10 minutes per class | Under 30 seconds for entire class |
| Proxy Protection | Minimal (verbal or paper proxy) | Dynamic token + server expiry + atomic 1-scan lock |
| Storage & Backup | Paper registers / local sheets | Real-time Cloud Firestore database |
| Analytics | Manual end-of-term calculation | Instant overall & subject-wise % |
| Role Security | Shared sheets | Firebase Auth + Zero-Trust Firestore rules |

---

### 4. SYSTEM ARCHITECTURE & WORKFLOW
1. **Authentication & Role Routing**: `SplashActivity` and `LoginActivity` authenticate credentials via Firebase Auth and inspect `users/{uid}.role` to route to `TeacherDashboardActivity` or `StudentDashboardActivity`.
2. **Class & Session Creation**: Teachers create classes in `ClassManagementActivity` and start sessions in `QRGeneratorActivity`, which generates a 256-bit `SecureRandom` token, computes its `SHA-256` digest (`tokenHash`), stores the session in `sessions/{sessionId}`, and renders the QR bitmap via ZXing.
3. **Server-Side Attendance Verification**: Students scan the QR via `QRScannerActivity` (`DecoratedBarcodeView`). The app calls the `submitAttendance` HTTPS Callable Cloud Function (`us-central1`), which executes an atomic Firestore transaction checking:
   - Authenticated student role (`role == "student"`)
   - Constant-time `SHA-256(token) == session.tokenHash`
   - `session.active == true`
   - Server clock check: `Timestamp.now() <= session.expiresAt`
   - Duplicate prevention via deterministic ID `attendance/${sessionId}_${studentUid}`
4. **Reporting**: `AttendanceHistoryActivity` and `AttendanceReportActivity` query role-scoped `attendance` documents and render sorted records through `AttendanceAdapter` (`RecyclerView`).

---

### 5. DATABASE DESIGN (CLOUD FIRESTORE)
- **`users/{userId}`**: `userId`, `name`, `email`, `studentId`, `role` (`student` | `teacher` | `admin`), `createdAt`.
- **`classes/{classId}`**: `classId`, `className`, `subjectName`, `classDetails`, `teacherId`, `createdAt`.
- **`sessions/{sessionId}`**: `sessionId`, `classId`, `teacherId`, `tokenHash`, `createdAt`, `expiresAt`, `active`.
- **`attendance/{sessionId}_{studentUid}`**: `attendanceId`, `studentUid`, `studentId`, `studentName`, `classId`, `teacherId`, `sessionId`, `subjectName`, `attendanceTime`, `status`.
- **`admins/{adminId}`**: Trusted administrator registry for privilege assignment.

---

### 6. APPLICATION MODULES (11 SCREENS)
1. **Splash Screen** (`SplashActivity`) — Branded launch & active auth routing.
2. **Login Screen** (`LoginActivity`) — Email/password login, visibility toggle, password reset.
3. **Registration Screen** (`RegisterActivity`) — Student profile registration locked to `student` role.
4. **Teacher Dashboard** (`TeacherDashboardActivity`) — Live class/session/rate summary & subject selector.
5. **Class Management** (`ClassManagementActivity`) — Create & view subjects in Firestore.
6. **QR Generation** (`QRGeneratorActivity`) — Select validity (`1–10` min), display QR bitmap, live `CountDownTimer`, End Session button.
7. **Student Dashboard** (`StudentDashboardActivity`) — Overall attendance %, Present/Total counts, Scan QR trigger.
8. **QR Scanner** (`QRScannerActivity`) — Camera viewfinder, flashlight toggle, permission denial recovery.
9. **Attendance Confirmation** (`AttendanceConfirmationActivity`) — Verified Present or Rejected status card.
10. **Student Attendance History** (`AttendanceHistoryActivity`) — Subject breakdown, filter dropdown, `RecyclerView`.
11. **Teacher Attendance Report** (`AttendanceReportActivity`) — Class/Session filters, Present/Absent counts, `RecyclerView`.

---

### 7. SOFTWARE & HARDWARE REQUIREMENTS
- **Software**: Android Studio (JDK 17, AGP 8.2.2, SDK 34), Java, XML, Node.js 20 LTS, Firebase CLI.
- **Target Device**: Android 7.0+ (API 24+), Camera hardware for QR scanning, Internet connectivity.

---

### 8. LIMITATIONS & FUTURE ENHANCEMENTS
- **Limitation**: While server-side expiry and one-time deterministic records block late reuse and duplicate scans, a student physically present in the room could forward a photo of the live QR code before it expires.
- **Future Enhancements**:
  1. **GPS / Wi-Fi Geofencing** inside `submitAttendance` to verify physical classroom proximity.
  2. **Rapid Rotating QR Tokens** refreshing every 10–15 seconds automatically.
  3. **CSV / PDF Attendance Export** for institutional ERP integration.

---

### 9. CONCLUSION
The **Smart Attendance App Using QR Code** successfully modernizes classroom attendance tracking with clean Java + XML architecture, Material Design 3 ergonomics, ZXing QR processing, and Cloud Functions security. Automated JUnit tests (`SmartAttendanceUnitTest.java`), ESLint Firestore rule checks, and 15 end-to-end test cases confirm reliability across normal, expired, duplicate, and permission-denied workflows.
