const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("transcriptEntries").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("resumeEntries").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("jobPlans").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Anon",
      gpaScale: "4.0",
      resumeTemplate: "CLASSIC",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, read, and partially update UserProfile; rejects ghost fields and immutable mutations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Elena Vance",
      headline: "B.S. Computer Science",
      email: "elena@university.edu",
      phone: "555-0192",
      location: "Berkeley, CA",
      website: "github.com/elenavance",
      institution: "UC Berkeley",
      degreeProgram: "B.S. Computer Science",
      graduationYear: "May 2026",
      studentId: "SID-99421",
      summary: "Systems engineer focused on distributed storage and compilers.",
      skills: ["Kotlin", "Rust", "Distributed Systems"],
      gpaScale: "4.0",
      resumeTemplate: "CLASSIC",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      headline: "Systems Software Engineer",
      resumeTemplate: "MODERN",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner can create, list, update, and delete TranscriptEntry; rejects @DocumentId 'id' and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("transcriptEntries");

  await assertSucceeds(
    col.doc("course_cs162").set({
      userId: ALICE_UID,
      termName: "Fall 2025",
      termOrder: 202503,
      courseCode: "CS 162",
      courseTitle: "Operating Systems",
      credits: 4.0,
      grade: "A",
      gradePoints: 4.0,
      countsForGpa: true,
      category: "Major Core",
      notes: "Honors project",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(col.get());

  await assertSucceeds(
    col.doc("course_cs162").update({
      grade: "A-",
      gradePoints: 3.7,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    col.doc("course_bad").set({
      id: "course_bad",
      userId: ALICE_UID,
      termName: "Fall 2025",
      termOrder: 202503,
      courseCode: "CS 170",
      courseTitle: "Algorithms",
      credits: 4.0,
      grade: "A",
      gradePoints: 4.0,
      countsForGpa: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    col.doc("course_future").set({
      userId: ALICE_UID,
      termName: "Spring 2026",
      termOrder: 202601,
      courseCode: "CS 186",
      courseTitle: "Databases",
      credits: 4.0,
      grade: "A",
      gradePoints: 4.0,
      countsForGpa: true,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(col.doc("course_cs162").delete());
});

test("Owner can create, list, toggle inclusion, and delete ResumeEntry", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("resumeEntries");

  await assertSucceeds(
    col.doc("exp_1").set({
      userId: ALICE_UID,
      sectionType: "EXPERIENCE",
      title: "Software Engineering Intern",
      organization: "CloudScale Labs",
      location: "San Francisco, CA",
      dateRange: "May 2025 - Aug 2025",
      sortOrder: 1,
      bullets: [
        "Reduced p99 query latency by 38% across distributed cache nodes.",
        "Implemented automated schema migration checks in Kotlin.",
      ],
      includedInResume: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(col.get());

  await assertSucceeds(
    col.doc("exp_1").update({
      includedInResume: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    col.doc("exp_bad").set({
      userId: ALICE_UID,
      sectionType: "INVALID_SECTION",
      title: "Unknown",
      sortOrder: 1,
      bullets: [],
      includedInResume: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(col.doc("exp_1").delete());
});

test("Owner can create, list, update status/steps, and delete JobPlan", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("jobPlans");

  await assertSucceeds(
    col.doc("plan_1").set({
      userId: ALICE_UID,
      targetRole: "Backend Engineer",
      targetCompany: "Stripe",
      industry: "FinTech",
      targetTimeline: "Fall 2026",
      status: "PREPARING",
      strategyNotes: "Highlight distributed systems coursework and internship metrics.",
      actionSteps: ["Tailor resume bullets", "Complete 3 system design mocks"],
      completedSteps: ["Tailor resume bullets"],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(col.get());

  await assertSucceeds(
    col.doc("plan_1").update({
      status: "INTERVIEWING",
      completedSteps: ["Tailor resume bullets", "Complete 3 system design mocks"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    col.doc("plan_bad").set({
      userId: ALICE_UID,
      targetRole: "Engineer",
      status: "BAD_STATUS",
      actionSteps: [],
      completedSteps: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(col.doc("plan_1").delete());
});

test("Cross-user isolation: Alice cannot read or modify Bob's profile, transcript, resume, or job plans", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    const ts = new Date(Date.now() - 10000);
    await db.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      fullName: "Bob Builder",
      gpaScale: "4.0",
      resumeTemplate: "CLASSIC",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(BOB_UID).collection("transcriptEntries").doc("t1").set({
      userId: BOB_UID,
      termName: "Fall 2025",
      termOrder: 202503,
      courseCode: "MATH 54",
      courseTitle: "Linear Algebra",
      credits: 4.0,
      grade: "B+",
      gradePoints: 3.3,
      countsForGpa: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(BOB_UID).collection("resumeEntries").doc("r1").set({
      userId: BOB_UID,
      sectionType: "PROJECT",
      title: "Compiler",
      sortOrder: 0,
      bullets: ["Built LLVM backend"],
      includedInResume: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(BOB_UID).collection("jobPlans").doc("j1").set({
      userId: BOB_UID,
      targetRole: "ML Engineer",
      status: "APPLIED",
      actionSteps: ["Follow up with recruiter"],
      completedSteps: [],
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).update({ fullName: "Hacked", updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("transcriptEntries").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("transcriptEntries").doc("t1").delete());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("resumeEntries").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("resumeEntries").doc("r1").update({ title: "Hijacked", updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("jobPlans").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("jobPlans").doc("j1").delete());
});
