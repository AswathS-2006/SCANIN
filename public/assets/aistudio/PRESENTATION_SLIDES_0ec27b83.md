# PRESENTATION DECK OUTLINE (10 SLIDES)
## Smart Attendance App Using QR Code

---

### Slide 1: Title Slide
- **Title**: Smart Attendance App Using QR Code
- **Subtitle**: Automated Classroom Attendance Using Java, XML, ZXing & Firebase
- **Presenter**: Student / Project Team
- **Tech Badges**: Android Studio · Java 17 · Cloud Firestore · Cloud Functions

---

### Slide 2: Problem Statement
- Manual roll calls waste 5–10 minutes per lecture.
- Paper registers are error-prone and difficult to audit for monthly attendance shortages.
- Static QR codes can be photographed once and reused across sessions or shared remotely.

---

### Slide 3: Objectives & Proposed Solution
- Automate attendance capture in under 30 seconds per class using dynamic QR codes.
- Enforce strict **Teacher** and **Student** role separation.
- Validate every scan server-side using **Firebase Cloud Functions** and **trusted server time**.
- Deliver instant subject-wise and class-wise `RecyclerView` reports.

---

### Slide 4: Technology Stack
- **Frontend**: Android Native (Java 17 + XML + Material Design 3 + `RecyclerView`)
- **QR Engine**: ZXing Android Embedded (`4.3.0`) & ZXing Core (`3.5.3`)
- **Backend**: Firebase Authentication, Cloud Firestore, Cloud Functions v2 (Node.js 20)
- **Security**: `SecureRandom` 256-bit tokens, `SHA-256` hashing, Zero-Trust `firestore.rules`

---

### Slide 5: System Architecture
- **Teacher Flow**: Dashboard -> Class Management -> QR Generator (`sessions/{id}` with `tokenHash` + `expiresAt`)
- **Student Flow**: Dashboard -> QR Scanner -> Cloud Function `submitAttendance` -> Confirmation Screen
- **Data Flow**: Raw QR token stays in the QR bitmap only; Firestore stores only its `SHA-256` hash.

---

### Slide 6: Database Schema & Zero-Trust Rules
- 5 Collections: `users`, `classes`, `sessions`, `attendance`, `admins`.
- **Privilege Protection**: Public signup strictly enforces `role == "student"`; teacher privileges require admin grant.
- **Write Lock**: `attendance` blocks all client writes (`allow create, update, delete: if false;`) — only `submitAttendance` writes records.

---

### Slide 7: Anti-Proxy Validation Pipeline
1. Verify Firebase Auth UID & `student` role.
2. Constant-time `SHA-256` token hash comparison.
3. Check `session.active == true`.
4. Verify trusted server clock (`Timestamp.now() <= expiresAt`).
5. Atomic Firestore transaction using deterministic ID `${sessionId}_${studentUid}` blocks duplicate scans.

---

### Slide 8: Application Screens (11 Screens)
- **Auth**: Splash, Login (visibility toggle & reset), Student Registration.
- **Teacher**: Dashboard, Class Management, Dynamic QR Generator (`CountDownTimer`), Attendance Report.
- **Student**: Dashboard (% progress bar), QR Scanner (Flashlight + Permission recovery), Confirmation, Attendance History.

---

### Slide 9: Testing & Verification
- **Unit Tests (`SmartAttendanceUnitTest.java`)**: 5/5 JUnit 4 tests passed (`SecureRandom` uniqueness, `SHA-256`, POJO models).
- **Security Rules Audit**: `npx eslint firestore.rules` passed with 0 errors.
- **End-to-End QA Matrix**: 15 test cases (`TC-01` to `TC-15`) covering auth, expired QR, duplicate scans, camera permissions, and reports.

---

### Slide 10: Limitations, Future Scope & Conclusion
- **Limitation**: Live QR photo forwarding inside the classroom cannot be stopped by expiry alone.
- **Future Enhancements**: GPS classroom geofencing, 10-second auto-rotating QR tokens, PDF/CSV export.
- **Conclusion**: Complete, beginner-friendly, production-structured Java Android mini-project ready for deployment.
