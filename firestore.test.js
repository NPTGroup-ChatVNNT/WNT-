const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_word_123";
const BOB_UID = "bob_word_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validDocumentPayload(uid, timestamp) {
  return {
    userId: uid,
    title: "Báo cáo quý IV",
    folder: "Công việc",
    starred: false,
    trashed: false,
    blocks: [
      {
        blockId: "blk_1",
        type: "PARAGRAPH",
        style: "HEADING_1",
        alignment: "LEFT",
        lineSpacing: 1.15,
        indentLevel: 0,
        listType: "NONE",
        checked: false,
        text: "Tổng quan dự án",
        spans: [
          {
            start: 0,
            end: 8,
            bold: true,
            italic: false,
            underline: false,
            strikethrough: false,
            superscript: false,
            subscript: false,
            fontFamily: "SANS",
            fontSizeSp: 22,
            colorHex: "#1B56DB",
            highlightHex: "",
            linkUrl: "",
          },
        ],
      },
    ],
    plainTextPreview: "Tổng quan dự án",
    wordCount: 3,
    pageSize: "A4",
    margins: "NORMAL",
    orientation: "PORTRAIT",
    pageColor: "WHITE",
    headerText: "CloudWord Studio",
    footerText: "Tài liệu nội bộ",
    showPageNumbers: true,
    showRuler: true,
    createdAt: timestamp,
    updatedAt: timestamp,
  };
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: cannot list, read, or write documents", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("documents").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("documents")
      .doc("doc_1")
      .set(validDocumentPayload(ALICE_UID, ts))
  );
});

test("Authenticated owner: valid create, list, content update, layout update, and organize update succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const docsCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("documents");

  // Empty list query works without error
  await assertSucceeds(docsCol.get());

  // Create document matching Kotlin payload (no @DocumentId `id` key)
  await assertSucceeds(
    docsCol.doc("doc_1").set(validDocumentPayload(ALICE_UID, created))
  );

  // Content edit partial update
  await assertSucceeds(
    docsCol.doc("doc_1").update({
      title: "Báo cáo quý IV - Đã duyệt",
      blocks: [
        {
          blockId: "blk_1",
          type: "PARAGRAPH",
          style: "NORMAL",
          alignment: "JUSTIFY",
          lineSpacing: 1.5,
          indentLevel: 0,
          listType: "NONE",
          checked: false,
          text: "Nội dung đã cập nhật.",
          spans: [],
        },
      ],
      plainTextPreview: "Nội dung đã cập nhật.",
      wordCount: 4,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Layout edit partial update
  await assertSucceeds(
    docsCol.doc("doc_1").update({
      pageSize: "LETTER",
      margins: "NARROW",
      orientation: "LANDSCAPE",
      pageColor: "CREAM",
      headerText: "Bản chính thức",
      footerText: "Trang",
      showPageNumbers: true,
      showRuler: false,
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Organize partial update (star / folder / trash)
  await assertSucceeds(
    docsCol.doc("doc_1").update({
      starred: true,
      folder: "Lưu trữ",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // List non-empty collection
  await assertSucceeds(docsCol.get());
});

test("Security bounds: reject ghost fields, @DocumentId id field, immutable createdAt change, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const docsCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("documents");

  // Reject `@DocumentId` `id` in payload
  const payloadWithId = { ...validDocumentPayload(ALICE_UID, created), id: "doc_bad" };
  await assertFails(docsCol.doc("doc_bad").set(payloadWithId));

  // Reject ghost field
  const payloadWithGhost = {
    ...validDocumentPayload(ALICE_UID, created),
    isAdmin: true,
  };
  await assertFails(docsCol.doc("doc_ghost").set(payloadWithGhost));

  // Reject future timestamp
  await assertFails(
    docsCol
      .doc("doc_future")
      .set(validDocumentPayload(ALICE_UID, new Date(Date.now() + 60000)))
  );

  // Create valid doc then attempt createdAt mutation & invalid enum
  await assertSucceeds(
    docsCol.doc("doc_valid").set(validDocumentPayload(ALICE_UID, created))
  );
  await assertFails(
    docsCol.doc("doc_valid").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    docsCol.doc("doc_valid").update({
      pageSize: "TABLOID",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user isolation: Bob cannot read, update, or delete Alice's documents", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("documents")
      .doc("alice_doc")
      .set(validDocumentPayload(ALICE_UID, created));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceDocsForBob = bobDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("documents");

  await assertFails(aliceDocsForBob.get());
  await assertFails(aliceDocsForBob.doc("alice_doc").get());
  await assertFails(
    aliceDocsForBob.doc("alice_doc").update({
      title: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDocsForBob.doc("alice_doc").delete());
});

test("Comments and Revisions subcollections: enforce parent existence, immutability, and ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const docRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("documents")
    .doc("doc_with_sub");

  // Creating comment before parent exists must fail
  await assertFails(
    docRef.collection("comments").doc("c_1").set({
      userId: ALICE_UID,
      authorName: "Alice",
      content: "Orphan comment",
      resolved: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create parent document
  await assertSucceeds(docRef.set(validDocumentPayload(ALICE_UID, created)));

  // Comment create & resolve update succeed
  await assertSucceeds(
    docRef.collection("comments").doc("c_1").set({
      userId: ALICE_UID,
      authorName: "Alice",
      content: "Kiểm tra lại số liệu trang 2",
      resolved: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    docRef.collection("comments").doc("c_1").update({
      resolved: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Revision create succeeds, update is strictly forbidden (immutable)
  await assertSucceeds(
    docRef.collection("revisions").doc("rev_1").set({
      userId: ALICE_UID,
      label: "Bản nháp 1",
      wordCount: 3,
      blocks: validDocumentPayload(ALICE_UID, created).blocks,
      createdAt: created,
    })
  );
  await assertFails(
    docRef.collection("revisions").doc("rev_1").update({
      label: "Tampered",
    })
  );

  // Bob cannot access Alice's comments or revisions
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("documents")
      .doc("doc_with_sub")
      .collection("comments")
      .get()
  );
});
