const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const crypto = require("node:crypto");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const TEACHER_UID = "teacher_uid_1";
const STUDENT_UID = "student_uid_1";
const OTHER_STUDENT_UID = "student_uid_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function sha256Hex(raw) {
  return crypto.createHash("sha256").update(raw, "utf8").digest("hex");
}

async function seedTeacherAndClass(classId = "class_1") {
  const nowPast = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(TEACHER_UID).set({
      userId: TEACHER_UID,
      name: "Prof. Rao",
      email: "rao@college.edu",
      studentId: "FAC-101",
      role: "teacher",
      createdAt: nowPast,
      updatedAt: nowPast,
    });
    await db.collection("users").doc(STUDENT_UID).set({
      userId: STUDENT_UID,
      name: "Ananya S",
      email: "ananya@college.edu",
      studentId: "22CS001",
      role: "student",
      createdAt: nowPast,
      updatedAt: nowPast,
    });
    await db.collection("classes").doc(classId).set({
      className: "CSE - Section A",
      subjectName: "Artificial Intelligence",
      subjectCode: "CS301",
      teacherId: TEACHER_UID,
      createdAt: nowPast,
      updatedAt: nowPast,
    });
  });
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users are denied all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(STUDENT_UID).get());
  await assertFails(unauth.collection("classes").where("teacherId", "==", TEACHER_UID).get());
  await assertFails(unauth.collection("sessions").where("teacherId", "==", TEACHER_UID).get());
  await assertFails(unauth.collection("attendance").where("studentUid", "==", STUDENT_UID).get());
});

test("Users collection isolates profiles per owner and forbids list", async () => {
  await seedTeacherAndClass();
  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID).firestore();

  await assertSucceeds(studentDb.collection("users").doc(STUDENT_UID).get());
  await assertFails(studentDb.collection("users").doc(TEACHER_UID).get());
  await assertFails(teacherDb.collection("users").get());

  // Valid partial update preserving email & createdAt
  await assertSucceeds(
    studentDb.collection("users").doc(STUDENT_UID).update({
      name: "Ananya Sharma",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject email tampering
  await assertFails(
    studentDb.collection("users").doc(STUDENT_UID).update({
      email: "spoof@college.edu",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Teacher manages classes and sessions; students cannot read tokenHash or create classes", async () => {
  await seedTeacherAndClass();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID).firestore();
  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const past = new Date(Date.now() - 2000);
  const expires = new Date(Date.now() + 5 * 60_000);
  const rawToken = "a".repeat(64);
  const tokenHash = sha256Hex(rawToken);

  // Student cannot create class
  await assertFails(
    studentDb.collection("classes").doc("class_2").set({
      className: "Fake Class",
      subjectName: "Fake Subject",
      subjectCode: "X01",
      teacherId: STUDENT_UID,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Teacher filtered list succeeds; unfiltered fails
  await assertSucceeds(
    teacherDb.collection("classes").where("teacherId", "==", TEACHER_UID).get()
  );
  await assertFails(teacherDb.collection("classes").get());

  // Teacher creates dynamic QR session
  await assertSucceeds(
    teacherDb.collection("sessions").doc("sess_1").set({
      classId: "class_1",
      className: "CSE - Section A",
      subjectName: "Artificial Intelligence",
      teacherId: TEACHER_UID,
      tokenHash,
      durationMinutes: 5,
      active: true,
      expiresAt: expires,
      createdAt: past,
    })
  );

  // Student cannot read session tokenHash directly
  await assertFails(studentDb.collection("sessions").doc("sess_1").get());
  await assertFails(studentDb.collection("sessions").where("teacherId", "==", TEACHER_UID).get());

  // Teacher can end active session (terminal lock)
  await assertSucceeds(
    teacherDb.collection("sessions").doc("sess_1").update({ active: false })
  );

  // Teacher CANNOT reopen an ended session
  await assertFails(
    teacherDb.collection("sessions").doc("sess_1").update({ active: true })
  );
});

test("Attendance creation verifies SHA-256 tokenHash, active status, expiry, and blocks duplicates", async () => {
  await seedTeacherAndClass();
  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_STUDENT_UID).firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID).firestore();

  const rawToken = "secret_qr_token_256bit_hex_0123456789abcdef";
  const goodHash = sha256Hex(rawToken);
  const badHash = sha256Hex("wrong_token");
  const past = new Date(Date.now() - 10_000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("sessions").doc("sess_active").set({
      classId: "class_1",
      className: "CSE - Section A",
      subjectName: "Artificial Intelligence",
      teacherId: TEACHER_UID,
      tokenHash: goodHash,
      durationMinutes: 5,
      active: true,
      expiresAt: new Date(Date.now() + 5 * 60_000),
      createdAt: past,
    });
    await db.collection("sessions").doc("sess_expired").set({
      classId: "class_1",
      className: "CSE - Section A",
      subjectName: "Artificial Intelligence",
      teacherId: TEACHER_UID,
      tokenHash: goodHash,
      durationMinutes: 1,
      active: true,
      expiresAt: new Date(Date.now() - 2000),
      createdAt: new Date(Date.now() - 62_000),
    });
  });

  const validPayload = {
    studentUid: STUDENT_UID,
    studentId: "22CS001",
    studentName: "Ananya S",
    classId: "class_1",
    className: "CSE - Section A",
    subjectName: "Artificial Intelligence",
    teacherId: TEACHER_UID,
    sessionId: "sess_active",
    tokenHash: goodHash,
    status: "present",
    attendanceTime: new Date(Date.now() - 1000),
  };

  // Reject wrong tokenHash
  await assertFails(
    studentDb.collection("attendance").doc(`sess_active_${STUDENT_UID}`).set({
      ...validPayload,
      tokenHash: badHash,
    })
  );

  // Reject non-deterministic ID
  await assertFails(
    studentDb.collection("attendance").doc("custom_id_123").set(validPayload)
  );

  // Reject expired session (server clock check)
  await assertFails(
    studentDb.collection("attendance").doc(`sess_expired_${STUDENT_UID}`).set({
      ...validPayload,
      sessionId: "sess_expired",
    })
  );

  // Reject future tampered attendanceTime
  await assertFails(
    studentDb.collection("attendance").doc(`sess_active_${STUDENT_UID}`).set({
      ...validPayload,
      attendanceTime: new Date(Date.now() + 60_000),
    })
  );

  // Valid attendance mark succeeds
  await assertSucceeds(
    studentDb.collection("attendance").doc(`sess_active_${STUDENT_UID}`).set(validPayload)
  );

  // Duplicate scan rejected (immutable create-only)
  await assertFails(
    studentDb.collection("attendance").doc(`sess_active_${STUDENT_UID}`).set(validPayload)
  );

  // Student cannot update or delete attendance
  await assertFails(
    studentDb.collection("attendance").doc(`sess_active_${STUDENT_UID}`).update({ studentName: "Tampered" })
  );
  await assertFails(
    studentDb.collection("attendance").doc(`sess_active_${STUDENT_UID}`).delete()
  );

  // Scoped reads match Kotlin repository queries
  await assertSucceeds(
    studentDb.collection("attendance").where("studentUid", "==", STUDENT_UID).get()
  );
  await assertSucceeds(
    teacherDb.collection("attendance").where("teacherId", "==", TEACHER_UID).get()
  );
  // Other student cannot read Ananya's attendance
  await assertFails(
    otherDb.collection("attendance").doc(`sess_active_${STUDENT_UID}`).get()
  );
  // Unfiltered list rejected
  await assertFails(studentDb.collection("attendance").get());
});
