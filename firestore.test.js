const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const SUPER_ADMIN_UID = "super_admin_uid";
const SUPER_ADMIN_EMAIL = "saputragadel@gmail.com";

const OPERATOR_UID = "operator_uid";
const OPERATOR_EMAIL = "danru.shift1@gmail.com";
const OPERATOR_KEY = "danru_shift1_gmail_com";

const GUARD_UID = "guard_uid";
const GUARD_EMAIL = "satpam.patrol@gmail.com";
const GUARD_KEY = "satpam_patrol_gmail_com";

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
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

// --- 1. UNAUTHENTICATED ACCESS DENIAL ---

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb
      .collection("pocket_book_sections")
      .where("hospitalCode", "==", "RSMPP")
      .get()
  );
  await assertFails(
    unauthDb
      .collection("fire_alarm_floors")
      .where("hospitalCode", "==", "RSMPP")
      .get()
  );
  await assertFails(unauthDb.collection("authorized_controllers").get());
  await assertFails(
    unauthDb.collection("pocket_book_sections").doc("sec_lobby").set({
      hospitalCode: "RSMPP",
      title: "LOBBY",
      subtitle: "Pos Lobby Utama",
      category: "AREA_KHUSUS",
      sortOrder: 0,
      blocks: [],
      createdBy: "anon",
      updatedBy: "anon",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

// --- 2. SUPER ADMIN & EMAIL SPOOFING TESTS ---

test("Email spoofing: unverified saputragadel@gmail.com is rejected", async () => {
  const spoofedDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: SUPER_ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();

  await assertFails(spoofedDb.collection("authorized_controllers").get());
  await assertFails(
    spoofedDb.collection("authorized_controllers").doc(OPERATOR_KEY).set({
      email: OPERATOR_EMAIL,
      displayName: "Spoofed Operator",
      canEdit: true,
      grantedBy: SUPER_ADMIN_EMAIL,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Super Admin saputragadel@gmail.com: exclusive control of authorized_controllers", async () => {
  const adminDb = testEnv
    .authenticatedContext(SUPER_ADMIN_UID, {
      email: SUPER_ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  const created = pastDate(5000);
  await assertSucceeds(
    adminDb.collection("authorized_controllers").doc(OPERATOR_KEY).set({
      email: OPERATOR_EMAIL,
      displayName: "Danru Shift Pagi",
      canEdit: true,
      grantedBy: SUPER_ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(adminDb.collection("authorized_controllers").get());

  // Partial update toggle canEdit
  await assertSucceeds(
    adminDb.collection("authorized_controllers").doc(OPERATOR_KEY).update({
      canEdit: false,
      updatedAt: pastDate(1000),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    adminDb.collection("authorized_controllers").doc(OPERATOR_KEY).update({
      canEdit: true,
      isSuperAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    adminDb.collection("authorized_controllers").doc(OPERATOR_KEY).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  await assertSucceeds(
    adminDb.collection("authorized_controllers").doc(OPERATOR_KEY).delete()
  );
});

test("PII isolation: non-admin cannot list authorized_controllers or read another user's grant", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("authorized_controllers").doc(OPERATOR_KEY).set({
      email: OPERATOR_EMAIL,
      displayName: "Danru Shift 1",
      canEdit: true,
      grantedBy: SUPER_ADMIN_EMAIL,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    });
  });

  const guardDb = testEnv
    .authenticatedContext(GUARD_UID, {
      email: GUARD_EMAIL,
      email_verified: true,
    })
    .firestore();

  const operatorDb = testEnv
    .authenticatedContext(OPERATOR_UID, {
      email: OPERATOR_EMAIL,
      email_verified: true,
    })
    .firestore();

  // Neither guard nor delegated operator can list all emails or write access grants
  await assertFails(guardDb.collection("authorized_controllers").get());
  await assertFails(operatorDb.collection("authorized_controllers").get());
  await assertFails(
    guardDb.collection("authorized_controllers").doc(OPERATOR_KEY).get()
  );
  await assertFails(
    operatorDb.collection("authorized_controllers").doc(GUARD_KEY).set({
      email: GUARD_EMAIL,
      displayName: "Escalated",
      canEdit: true,
      grantedBy: OPERATOR_EMAIL,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  // Each user CAN check their own emailKey doc to detect remote-control grant
  await assertSucceeds(
    operatorDb.collection("authorized_controllers").doc(OPERATOR_KEY).get()
  );
  await assertSucceeds(
    guardDb.collection("authorized_controllers").doc(GUARD_KEY).get()
  );
});

// --- 3. POCKET BOOK & FIRE ALARM REMOTE CONTROL RBAC ---

test("Pocket Book: Super Admin & active Operator can CRUD; Guard is read-only for own unit; unfiltered list rejected", async () => {
  const adminDb = testEnv
    .authenticatedContext(SUPER_ADMIN_UID, {
      email: SUPER_ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  // Grant operator access (ALL units, canEdit: true)
  await assertSucceeds(
    adminDb.collection("authorized_controllers").doc(OPERATOR_KEY).set({
      email: OPERATOR_EMAIL,
      displayName: "Danru Shift 1",
      canEdit: true,
      unitId: "ALL",
      grantedBy: SUPER_ADMIN_EMAIL,
      createdAt: pastDate(6000),
      updatedAt: pastDate(6000),
    })
  );

  // Register guard specifically for unit_satpam (read-only)
  await assertSucceeds(
    adminDb.collection("authorized_controllers").doc(GUARD_KEY).set({
      email: GUARD_EMAIL,
      displayName: "Petugas Satpam",
      canEdit: false,
      unitId: "unit_satpam",
      grantedBy: SUPER_ADMIN_EMAIL,
      createdAt: pastDate(6000),
      updatedAt: pastDate(6000),
    })
  );

  const operatorDb = testEnv
    .authenticatedContext(OPERATOR_UID, {
      email: OPERATOR_EMAIL,
      email_verified: true,
    })
    .firestore();

  const guardDb = testEnv
    .authenticatedContext(GUARD_UID, {
      email: GUARD_EMAIL,
      email_verified: true,
    })
    .firestore();

  const created = pastDate(4000);
  const sectionPayload = {
    hospitalCode: "RSMPP",
    title: "LANTAI 1",
    subtitle: "Poliklinik & Farmasi",
    category: "LANTAI",
    unitId: "unit_satpam",
    sortOrder: 3,
    blocks: [
      {
        blockId: "blk_1",
        type: "TEXT",
        text: "SOP Patroli Lantai 1 RS Mitra Plumbon",
        fontFamily: "SANS",
        fontSizeSp: 16,
        bold: true,
        italic: false,
        underlined: false,
        alignment: "CENTER",
        textColorHex: "#0B2545",
        highlightHex: "",
        bulletStyle: "NONE",
        mediaUrl: "",
        caption: "",
      },
    ],
    createdBy: OPERATOR_UID,
    updatedBy: OPERATOR_EMAIL,
    createdAt: created,
    updatedAt: created,
  };

  // Guard cannot create
  await assertFails(
    guardDb.collection("pocket_book_sections").doc("sec_lt1").set({
      ...sectionPayload,
      createdBy: GUARD_UID,
      updatedBy: GUARD_EMAIL,
    })
  );

  // Authorized operator CAN create
  await assertSucceeds(
    operatorDb.collection("pocket_book_sections").doc("sec_lt1").set(sectionPayload)
  );

  // Unit-filtered Kotlin query succeeds for registered SATPAM guard
  await assertSucceeds(
    guardDb
      .collection("pocket_book_sections")
      .where("hospitalCode", "==", "RSMPP")
      .where("unitId", "==", "unit_satpam")
      .get()
  );

  // Cross-unit or non-unit-filtered list query MUST fail for single-unit guard
  await assertFails(
    guardDb
      .collection("pocket_book_sections")
      .where("hospitalCode", "==", "RSMPP")
      .get()
  );
  await assertFails(
    guardDb
      .collection("pocket_book_sections")
      .where("hospitalCode", "==", "RSMPP")
      .where("unitId", "==", "unit_parkir")
      .get()
  );

  // Unfiltered list query MUST fail
  await assertFails(guardDb.collection("pocket_book_sections").get());

  // Operator CAN partial-update
  await assertSucceeds(
    operatorDb.collection("pocket_book_sections").doc("sec_lt1").update({
      title: "LANTAI 1 - POLI",
      updatedBy: OPERATOR_EMAIL,
      updatedAt: pastDate(1000),
    })
  );

  // Reject future timestamp tampering
  await assertFails(
    operatorDb.collection("pocket_book_sections").doc("sec_lt1").update({
      title: "Future Tamper",
      updatedBy: OPERATOR_EMAIL,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject @DocumentId 'id' injected into payload
  await assertFails(
    operatorDb.collection("pocket_book_sections").doc("sec_bad_id").set({
      id: "sec_bad_id",
      ...sectionPayload,
    })
  );

  // Revoke operator edit access -> operator immediately loses write capability!
  await assertSucceeds(
    adminDb.collection("authorized_controllers").doc(OPERATOR_KEY).update({
      canEdit: false,
      updatedAt: pastDate(500),
    })
  );

  await assertFails(
    operatorDb.collection("pocket_book_sections").doc("sec_lt1").update({
      title: "Should Fail After Revoke",
      updatedBy: OPERATOR_EMAIL,
      updatedAt: pastDate(200),
    })
  );
  await assertFails(
    operatorDb.collection("pocket_book_sections").doc("sec_lt1").delete()
  );

  // Super Admin can still delete
  await assertSucceeds(
    adminDb.collection("pocket_book_sections").doc("sec_lt1").delete()
  );
});

test("Fire Alarm Floors: CRUD & filtered query alignment", async () => {
  const adminDb = testEnv
    .authenticatedContext(SUPER_ADMIN_UID, {
      email: SUPER_ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  await assertSucceeds(
    adminDb.collection("authorized_controllers").doc(GUARD_KEY).set({
      email: GUARD_EMAIL,
      displayName: "Petugas Satpam",
      canEdit: false,
      unitId: "unit_satpam",
      grantedBy: SUPER_ADMIN_EMAIL,
      createdAt: pastDate(6000),
      updatedAt: pastDate(6000),
    })
  );

  const guardDb = testEnv
    .authenticatedContext(GUARD_UID, {
      email: GUARD_EMAIL,
      email_verified: true,
    })
    .firestore();

  const created = pastDate(4000);
  await assertSucceeds(
    adminDb.collection("fire_alarm_floors").doc("floor_2").set({
      hospitalCode: "RSMPP",
      floorNumber: 2,
      floorName: "LANTAI 2",
      description: "Rawat Inap & ICU",
      zones: [
        {
          zoneId: "z_4",
          zoneNumber: 4,
          zoneLabel: "ZONA 4",
          rooms: ["Ruang ICU", "Ruang Isolasi B", "Koridor Timur"],
          notes: "Hydrant Box #2 dekat tangga darurat timur",
        },
      ],
      createdBy: SUPER_ADMIN_UID,
      updatedBy: SUPER_ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Registered Guard can read via filtered hospitalCode query
  await assertSucceeds(
    guardDb
      .collection("fire_alarm_floors")
      .where("hospitalCode", "==", "RSMPP")
      .get()
  );
  // Guard cannot run unfiltered query or modify floor
  await assertFails(guardDb.collection("fire_alarm_floors").get());
  await assertFails(
    guardDb.collection("fire_alarm_floors").doc("floor_2").delete()
  );

  // Super Admin can update zones
  await assertSucceeds(
    adminDb.collection("fire_alarm_floors").doc("floor_2").update({
      zones: [
        {
          zoneId: "z_4",
          zoneNumber: 4,
          zoneLabel: "ZONA 4",
          rooms: ["Ruang ICU", "Ruang Isolasi B", "Koridor Timur", "Panel Listrik"],
          notes: "APAR CO2 tersedia di samping panel",
        },
      ],
      updatedBy: SUPER_ADMIN_EMAIL,
      updatedAt: pastDate(1000),
    })
  );
});

test("Approval Signatures (TTD Struktur 1-4): Admin CRUD, Guard read-only & filtered query", async () => {
  const adminDb = testEnv
    .authenticatedContext(SUPER_ADMIN_UID, {
      email: SUPER_ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  await assertSucceeds(
    adminDb.collection("authorized_controllers").doc(GUARD_KEY).set({
      email: GUARD_EMAIL,
      displayName: "Petugas Satpam",
      canEdit: false,
      unitId: "unit_satpam",
      grantedBy: SUPER_ADMIN_EMAIL,
      createdAt: pastDate(6000),
      updatedAt: pastDate(6000),
    })
  );

  const guardDb = testEnv
    .authenticatedContext(GUARD_UID, {
      email: GUARD_EMAIL,
      email_verified: true,
    })
    .firestore();

  const created = pastDate(4000);
  const direkturPayload = {
    hospitalCode: "RSMPP",
    rank: 1,
    roleTitle: "DIREKTUR",
    signerName: "dr. H. Direktur RSMPP",
    nipOrTitle: "Direktur RS Mitra Plumbon Patrol",
    signatureDataUrl: "data:image/png;base64,iVBORw0KGgo=",
    signedDate: "11 Desember 2026",
    status: "DISAHKAN",
    notes: "Disahkan untuk operasional Satpam RSMPP",
    createdBy: SUPER_ADMIN_UID,
    updatedBy: SUPER_ADMIN_EMAIL,
    createdAt: created,
    updatedAt: created,
  };

  // Guard cannot create or edit TTD
  await assertFails(
    guardDb.collection("approval_signatures").doc("ttd_1_direktur").set({
      ...direkturPayload,
      createdBy: GUARD_UID,
      updatedBy: GUARD_EMAIL,
    })
  );

  // Super Admin creates TTD slot 1 (Direktur)
  await assertSucceeds(
    adminDb.collection("approval_signatures").doc("ttd_1_direktur").set(direkturPayload)
  );

  // Registered Guard can read via filtered hospitalCode query
  await assertSucceeds(
    guardDb
      .collection("approval_signatures")
      .where("hospitalCode", "==", "RSMPP")
      .get()
  );

  // Unfiltered list rejected
  await assertFails(guardDb.collection("approval_signatures").get());

  // Super Admin partial update succeeds
  await assertSucceeds(
    adminDb.collection("approval_signatures").doc("ttd_1_direktur").update({
      signerName: "dr. H. Direktur Utama RSMPP",
      updatedBy: SUPER_ADMIN_EMAIL,
      updatedAt: pastDate(1000),
    })
  );

  // Reject immutable rank tampering or ghost field
  await assertFails(
    adminDb.collection("approval_signatures").doc("ttd_1_direktur").update({
      rank: 2,
      updatedBy: SUPER_ADMIN_EMAIL,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    adminDb.collection("approval_signatures").doc("ttd_1_direktur").update({
      signerName: "Tamper",
      ghostKey: true,
      updatedBy: SUPER_ADMIN_EMAIL,
      updatedAt: pastDate(500),
    })
  );
});

test("Operational Units (SATPAM, PARKIR, SUPIR): strict per-unit isolation & unregistered account blocked", async () => {
  const adminDb = testEnv
    .authenticatedContext(SUPER_ADMIN_UID, {
      email: SUPER_ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  const parkirEmail = "petugas.parkir@gmail.com";
  const parkirKey = "petugas_parkir_gmail_com";
  const unregisteredEmail = "stranger@gmail.com";

  // Admin creates SATPAM & PARKIR units with distinct rules
  const created = pastDate(4000);
  await assertSucceeds(
    adminDb.collection("operational_units").doc("unit_satpam").set({
      hospitalCode: "RSMPP",
      name: "SATPAM",
      description: "Unit Pengamanan",
      rules: "Aturan khusus SATPAM.",
      sortOrder: 0,
      createdBy: SUPER_ADMIN_UID,
      updatedBy: SUPER_ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    adminDb.collection("operational_units").doc("unit_parkir").set({
      hospitalCode: "RSMPP",
      name: "PARKIR",
      description: "Unit Parkir",
      rules: "Aturan khusus PARKIR.",
      sortOrder: 1,
      createdBy: SUPER_ADMIN_UID,
      updatedBy: SUPER_ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Admin creates SATPAM SOP and PARKIR SOP
  await assertSucceeds(
    adminDb.collection("pocket_book_sections").doc("sec_satpam_lobby").set({
      hospitalCode: "RSMPP",
      title: "LOBBY",
      subtitle: "SOP Satpam",
      category: "AREA_KHUSUS",
      unitId: "unit_satpam",
      sortOrder: 0,
      blocks: [],
      createdBy: SUPER_ADMIN_UID,
      updatedBy: SUPER_ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    adminDb.collection("pocket_book_sections").doc("sec_parkir_gate").set({
      hospitalCode: "RSMPP",
      title: "GERBANG PARKIR",
      subtitle: "SOP Parkir",
      category: "AREA_KHUSUS",
      unitId: "unit_parkir",
      sortOrder: 0,
      blocks: [],
      createdBy: SUPER_ADMIN_UID,
      updatedBy: SUPER_ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Register petugas.parkir@gmail.com ONLY for unit_parkir
  await assertSucceeds(
    adminDb.collection("authorized_controllers").doc(parkirKey).set({
      email: parkirEmail,
      displayName: "Petugas Parkir 1",
      canEdit: false,
      unitId: "unit_parkir",
      grantedBy: SUPER_ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );

  const parkirDb = testEnv
    .authenticatedContext("parkir_uid", {
      email: parkirEmail,
      email_verified: true,
    })
    .firestore();

  const unregisteredDb = testEnv
    .authenticatedContext("unreg_uid", {
      email: unregisteredEmail,
      email_verified: true,
    })
    .firestore();

  // Unregistered Google account CANNOT read any unit or SOP
  await assertFails(unregisteredDb.collection("operational_units").doc("unit_parkir").get());
  await assertFails(
    unregisteredDb
      .collection("pocket_book_sections")
      .where("hospitalCode", "==", "RSMPP")
      .where("unitId", "==", "unit_parkir")
      .get()
  );

  // PARKIR account CAN read its own unit & SOP
  await assertSucceeds(parkirDb.collection("operational_units").doc("unit_parkir").get());
  await assertSucceeds(
    parkirDb
      .collection("pocket_book_sections")
      .where("hospitalCode", "==", "RSMPP")
      .where("unitId", "==", "unit_parkir")
      .get()
  );
  await assertSucceeds(parkirDb.collection("pocket_book_sections").doc("sec_parkir_gate").get());

  // PARKIR account CANNOT read SATPAM unit, CANNOT list all units, CANNOT read SATPAM SOP
  await assertFails(parkirDb.collection("operational_units").doc("unit_satpam").get());
  await assertFails(
    parkirDb
      .collection("operational_units")
      .where("hospitalCode", "==", "RSMPP")
      .get()
  );
  await assertFails(parkirDb.collection("pocket_book_sections").doc("sec_satpam_lobby").get());
  await assertFails(
    parkirDb
      .collection("pocket_book_sections")
      .where("hospitalCode", "==", "RSMPP")
      .where("unitId", "==", "unit_satpam")
      .get()
  );

  // Admin CAN list all units and update/delete unit_parkir
  await assertSucceeds(
    adminDb
      .collection("operational_units")
      .where("hospitalCode", "==", "RSMPP")
      .get()
  );
  await assertSucceeds(
    adminDb.collection("operational_units").doc("unit_parkir").update({
      name: "PARKIR & LALU LINTAS",
      rules: "Aturan terbaru PARKIR.",
      updatedBy: SUPER_ADMIN_EMAIL,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(parkirDb.collection("operational_units").doc("unit_parkir").delete());
  await assertSucceeds(adminDb.collection("operational_units").doc("unit_parkir").delete());
});

test("Original Uncompressed Media Assets (/media_assets + chunks): unit isolation & binary Blob validation", async () => {
  const adminDb = testEnv
    .authenticatedContext(SUPER_ADMIN_UID, {
      email: SUPER_ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  const parkirEmail = "petugas.parkir2@gmail.com";
  const parkirKey = "petugas_parkir2_gmail_com";
  const satpamEmail = "petugas.satpam2@gmail.com";
  const satpamKey = "petugas_satpam2_gmail_com";
  const created = pastDate(4000);

  await assertSucceeds(
    adminDb.collection("authorized_controllers").doc(parkirKey).set({
      email: parkirEmail,
      displayName: "Petugas Parkir 2",
      canEdit: false,
      unitId: "unit_parkir",
      grantedBy: SUPER_ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    adminDb.collection("authorized_controllers").doc(satpamKey).set({
      email: satpamEmail,
      displayName: "Petugas Satpam 2",
      canEdit: false,
      unitId: "unit_satpam",
      grantedBy: SUPER_ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );

  const satpamDb = testEnv
    .authenticatedContext("satpam2_uid", { email: satpamEmail, email_verified: true })
    .firestore();
  const parkirDb = testEnv
    .authenticatedContext("parkir2_uid", { email: parkirEmail, email_verified: true })
    .firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const BlobCtor = adminDb.app?.firebase_?.firestore?.Blob;
  const rawBytes = BlobCtor
    ? BlobCtor.fromUint8Array(new Uint8Array([0xff, 0xd8, 0xff, 0xe0, 0x00, 0x10]))
    : require(require.resolve("@firebase/firestore", {
        paths: [require.resolve("@firebase/rules-unit-testing")],
      })).Bytes.fromUint8Array(new Uint8Array([0xff, 0xd8, 0xff, 0xe0, 0x00, 0x10]));

  // Admin uploads an original uncompressed SATPAM photo (metadata + chunk_0)
  await assertSucceeds(
    adminDb.collection("media_assets").doc("img_satpam_orig").set({
      hospitalCode: "RSMPP",
      unitId: "unit_satpam",
      mimeType: "image/jpeg",
      byteSize: 6,
      chunkCount: 1,
      createdBy: SUPER_ADMIN_UID,
      createdAt: created,
    })
  );
  await assertSucceeds(
    adminDb
      .collection("media_assets")
      .doc("img_satpam_orig")
      .collection("chunks")
      .doc("chunk_0")
      .set({
        hospitalCode: "RSMPP",
        unitId: "unit_satpam",
        index: 0,
        data: rawBytes,
        createdBy: SUPER_ADMIN_UID,
        createdAt: created,
      })
  );

  // Admin uploads a shared ALL-unit TTD signature photo
  await assertSucceeds(
    adminDb.collection("media_assets").doc("img_ttd_shared").set({
      hospitalCode: "RSMPP",
      unitId: "ALL",
      mimeType: "image/png",
      byteSize: 6,
      chunkCount: 1,
      createdBy: SUPER_ADMIN_UID,
      createdAt: created,
    })
  );

  // SATPAM user CAN read SATPAM photo & chunk + shared ALL photo
  await assertSucceeds(satpamDb.collection("media_assets").doc("img_satpam_orig").get());
  await assertSucceeds(
    satpamDb.collection("media_assets").doc("img_satpam_orig").collection("chunks").doc("chunk_0").get()
  );
  await assertSucceeds(satpamDb.collection("media_assets").doc("img_ttd_shared").get());

  // PARKIR user CANNOT read SATPAM photo or its chunk, CANNOT list media_assets, CANNOT upload
  await assertFails(parkirDb.collection("media_assets").doc("img_satpam_orig").get());
  await assertFails(
    parkirDb.collection("media_assets").doc("img_satpam_orig").collection("chunks").doc("chunk_0").get()
  );
  await assertFails(parkirDb.collection("media_assets").get());
  await assertFails(
    parkirDb.collection("media_assets").doc("img_unauthorized").set({
      hospitalCode: "RSMPP",
      unitId: "unit_parkir",
      mimeType: "image/jpeg",
      byteSize: 6,
      chunkCount: 1,
      createdBy: "parkir2_uid",
      createdAt: created,
    })
  );

  // PARKIR user CAN read shared ALL TTD photo
  await assertSucceeds(parkirDb.collection("media_assets").doc("img_ttd_shared").get());

  // Unauthenticated user CANNOT read anything
  await assertFails(unauthDb.collection("media_assets").doc("img_ttd_shared").get());

  // Admin can delete asset and chunk
  await assertSucceeds(
    adminDb.collection("media_assets").doc("img_satpam_orig").collection("chunks").doc("chunk_0").delete()
  );
  await assertSucceeds(adminDb.collection("media_assets").doc("img_satpam_orig").delete());
});

test("Security Archives (/security_archives): strict account-to-account incident isolation, Super Admin read/confirm & docs", async () => {
  const adminDb = testEnv
    .authenticatedContext(SUPER_ADMIN_UID, {
      email: SUPER_ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  const created = pastDate(5000);
  const satpamViewerEmail = "satpam.arsip@gmail.com";
  const satpamViewerKey = "satpam_arsip_gmail_com";
  const satpamCtrlEmail = "danru.arsip@gmail.com";
  const satpamCtrlKey = "danru_arsip_gmail_com";
  const parkirEmail = "parkir.arsip@gmail.com";
  const parkirKey = "parkir_arsip_gmail_com";

  await assertSucceeds(
    adminDb.collection("authorized_controllers").doc(satpamViewerKey).set({
      email: satpamViewerEmail,
      displayName: "Satpam Arsip Viewer",
      canEdit: false,
      unitId: "unit_satpam",
      grantedBy: SUPER_ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    adminDb.collection("authorized_controllers").doc(satpamCtrlKey).set({
      email: satpamCtrlEmail,
      displayName: "Danru Arsip Editor",
      canEdit: true,
      unitId: "unit_satpam",
      grantedBy: SUPER_ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    adminDb.collection("authorized_controllers").doc(parkirKey).set({
      email: parkirEmail,
      displayName: "Petugas Parkir",
      canEdit: false,
      unitId: "unit_parkir",
      grantedBy: SUPER_ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );

  const satpamViewerDb = testEnv
    .authenticatedContext("satpam_viewer_uid", { email: satpamViewerEmail, email_verified: true })
    .firestore();
  const satpamCtrlDb = testEnv
    .authenticatedContext("satpam_ctrl_uid", { email: satpamCtrlEmail, email_verified: true })
    .firestore();
  const parkirDb = testEnv
    .authenticatedContext("parkir_uid", { email: parkirEmail, email_verified: true })
    .firestore();

  // Super Admin creates shared Security Document
  await assertSucceeds(
    adminDb.collection("security_archives").doc("doc_sop_keamanan").set({
      hospitalCode: "RSMPP",
      unitId: "unit_satpam",
      archiveType: "SECURITY_DOCUMENT",
      title: "SOP Patroli Malam",
      eventDate: "2026-12-11",
      eventTime: "",
      location: "",
      documentNumber: "SOP/01/2026",
      documentSubCategory: "SOP / Kebijakan",
      officerName: "Admin Utama RSMPP",
      status: "ARSIP",
      description: "Dokumen resmi unit keamanan.",
      attachmentUrl: "",
      attachmentFileName: "",
      attachmentMimeType: "",
      attachmentByteSize: 0,
      attachmentRotationDegrees: 0,
      reporterEmail: SUPER_ADMIN_EMAIL,
      reporterUnitName: "SEMUA UNIT",
      readByAdmin: true,
      adminReadBy: SUPER_ADMIN_EMAIL,
      adminConfirmed: true,
      adminConfirmedBy: SUPER_ADMIN_EMAIL,
      createdBy: SUPER_ADMIN_UID,
      updatedBy: SUPER_ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Registered Satpam Viewer uploads an isolated incident report + isolated incident attachment
  await assertSucceeds(
    satpamViewerDb.collection("media_assets").doc("img_satpam_inc").set({
      hospitalCode: "RSMPP",
      unitId: "INCIDENT_satpam_viewer_uid",
      mimeType: "image/jpeg",
      byteSize: 1024,
      chunkCount: 1,
      createdBy: "satpam_viewer_uid",
      createdAt: created,
    })
  );
  const satpamIncidentPayload = {
    hospitalCode: "RSMPP",
    unitId: "unit_satpam",
    archiveType: "INCIDENT_REPORT",
    title: "Laporan Pintu Darurat Terbuka",
    eventDate: "2026-12-21",
    eventTime: "02:15 WIB",
    location: "Pintu Belakang IGD",
    documentNumber: "",
    documentSubCategory: "",
    officerName: "Budi Satpam",
    status: "TINDAK_LANJUT",
    description: "Segera diamankan dan dikunci kembali.",
    attachmentUrl: "rsmpp-media://img_satpam_inc",
    attachmentFileName: "bukti.jpg",
    attachmentMimeType: "image/jpeg",
    attachmentByteSize: 1024,
    attachmentRotationDegrees: 0,
    reporterEmail: satpamViewerEmail,
    reporterUnitName: "SATPAM",
    readByAdmin: false,
    adminReadBy: "",
    adminConfirmed: false,
    adminConfirmedBy: "",
    createdBy: "satpam_viewer_uid",
    updatedBy: satpamViewerEmail,
    createdAt: created,
    updatedAt: created,
  };
  await assertSucceeds(
    satpamViewerDb.collection("security_archives").doc("inc_satpam_1").set(satpamIncidentPayload)
  );

  // Officer CANNOT forge readByAdmin=true or adminConfirmed=true on create, nor create SECURITY_DOCUMENT
  await assertFails(
    satpamCtrlDb.collection("security_archives").doc("inc_forged").set({
      ...satpamIncidentPayload,
      createdBy: "satpam_ctrl_uid",
      readByAdmin: true,
    })
  );
  await assertFails(
    satpamCtrlDb.collection("security_archives").doc("doc_forged").set({
      ...satpamIncidentPayload,
      archiveType: "SECURITY_DOCUMENT",
      createdBy: "satpam_ctrl_uid",
    })
  );

  // Registered Officer CAN query ONLY their own incident reports
  await assertSucceeds(
    satpamViewerDb
      .collection("security_archives")
      .where("hospitalCode", "==", "RSMPP")
      .where("archiveType", "==", "INCIDENT_REPORT")
      .where("createdBy", "==", "satpam_viewer_uid")
      .get()
  );

  // STRICT ISOLATION: Another registered SATPAM controller or PARKIR officer CANNOT read or list satpam_viewer_uid's incident report or attachment!
  await assertFails(satpamCtrlDb.collection("security_archives").doc("inc_satpam_1").get());
  await assertFails(parkirDb.collection("security_archives").doc("inc_satpam_1").get());
  await assertFails(satpamCtrlDb.collection("media_assets").doc("img_satpam_inc").get());
  await assertFails(
    satpamCtrlDb
      .collection("security_archives")
      .where("hospitalCode", "==", "RSMPP")
      .where("archiveType", "==", "INCIDENT_REPORT")
      .get()
  );
  await assertFails(
    satpamCtrlDb.collection("security_archives").where("hospitalCode", "==", "RSMPP").get()
  );

  // Registered officers CANNOT update or delete incident reports (even their own) after submission
  await assertFails(
    satpamViewerDb.collection("security_archives").doc("inc_satpam_1").update({
      adminConfirmed: true,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(satpamViewerDb.collection("security_archives").doc("inc_satpam_1").delete());

  // All registered users (SATPAM & PARKIR) can view/download shared SECURITY_DOCUMENT; unregistered CANNOT
  await assertSucceeds(
    satpamViewerDb
      .collection("security_archives")
      .where("hospitalCode", "==", "RSMPP")
      .where("archiveType", "==", "SECURITY_DOCUMENT")
      .where("unitId", "==", "unit_satpam")
      .get()
  );
  await assertSucceeds(
    parkirDb
      .collection("security_archives")
      .where("hospitalCode", "==", "RSMPP")
      .where("archiveType", "==", "SECURITY_DOCUMENT")
      .where("unitId", "==", "unit_satpam")
      .get()
  );
  const unauthDocDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDocDb
      .collection("security_archives")
      .where("hospitalCode", "==", "RSMPP")
      .where("archiveType", "==", "SECURITY_DOCUMENT")
      .where("unitId", "==", "unit_satpam")
      .get()
  );

  // PARKIR registered officer CAN still create and read their own isolated INCIDENT_REPORT
  await assertSucceeds(
    parkirDb.collection("security_archives").doc("inc_parkir_1").set({
      ...satpamIncidentPayload,
      reporterEmail: parkirEmail,
      reporterUnitName: "PARKIR",
      createdBy: "parkir_uid",
      updatedBy: parkirEmail,
    })
  );
  await assertSucceeds(
    parkirDb
      .collection("security_archives")
      .where("hospitalCode", "==", "RSMPP")
      .where("archiveType", "==", "INCIDENT_REPORT")
      .where("createdBy", "==", "parkir_uid")
      .get()
  );

  // Super Admin (saputragadel@gmail.com) sees EVERYTHING across all accounts, marks read, confirms, and deletes
  await assertSucceeds(
    adminDb.collection("security_archives").where("hospitalCode", "==", "RSMPP").get()
  );
  await assertSucceeds(adminDb.collection("security_archives").doc("inc_satpam_1").get());
  await assertSucceeds(adminDb.collection("security_archives").doc("inc_parkir_1").get());
  await assertSucceeds(adminDb.collection("media_assets").doc("img_satpam_inc").get());
  await assertSucceeds(
    adminDb.collection("security_archives").doc("inc_satpam_1").update({
      readByAdmin: true,
      adminReadBy: SUPER_ADMIN_EMAIL,
      adminConfirmed: true,
      adminConfirmedBy: SUPER_ADMIN_EMAIL,
      status: "SELESAI",
      updatedBy: SUPER_ADMIN_EMAIL,
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(adminDb.collection("security_archives").doc("inc_satpam_1").delete());
});

test("Registration Requests (/registration_requests): applicant submits PENDING, cannot self-approve or read others; Super Admin confirms & grants access", async () => {
  const adminDb = testEnv
    .authenticatedContext(SUPER_ADMIN_UID, {
      email: SUPER_ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  const applicantEmail = "petugas.baru@gmail.com";
  const applicantKey = "petugas_baru_gmail_com";
  const applicantUid = "applicant_baru_uid";

  const otherEmail = "petugas.lain@gmail.com";
  const otherUid = "applicant_lain_uid";

  const applicantDb = testEnv
    .authenticatedContext(applicantUid, { email: applicantEmail, email_verified: true })
    .firestore();
  const otherDb = testEnv
    .authenticatedContext(otherUid, { email: otherEmail, email_verified: true })
    .firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const created = pastDate(4000);
  const requestPayload = {
    uid: applicantUid,
    email: applicantEmail,
    fullName: "Ahmad Fauzi",
    jobTitle: "Anggota SATPAM",
    requestedUnitId: "unit_satpam",
    requestedUnitName: "SATPAM",
    status: "PENDING",
    reviewedBy: "",
    reviewNote: "",
    createdAt: created,
    updatedAt: created,
  };

  await assertFails(
    unauthDb.collection("registration_requests").doc(applicantKey).set(requestPayload)
  );
  await assertFails(
    otherDb.collection("registration_requests").doc(applicantKey).set({
      ...requestPayload,
      uid: otherUid,
    })
  );
  await assertFails(
    applicantDb.collection("registration_requests").doc(applicantKey).set({
      ...requestPayload,
      status: "APPROVED",
    })
  );

  await assertSucceeds(
    applicantDb.collection("registration_requests").doc(applicantKey).set(requestPayload)
  );
  await assertSucceeds(
    applicantDb.collection("registration_requests").doc(applicantKey).get()
  );
  await assertFails(applicantDb.collection("registration_requests").get());
  await assertFails(otherDb.collection("registration_requests").doc(applicantKey).get());

  await assertFails(
    applicantDb.collection("registration_requests").doc(applicantKey).update({
      status: "APPROVED",
      reviewedBy: SUPER_ADMIN_EMAIL,
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    applicantDb.collection("registration_requests").doc(applicantKey).update({
      jobTitle: "Danru Shift Malam",
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(adminDb.collection("registration_requests").get());
  const batch = adminDb.batch();
  batch.set(adminDb.collection("authorized_controllers").doc(applicantKey), {
    email: applicantEmail,
    displayName: "Ahmad Fauzi — Danru Shift Malam",
    canEdit: false,
    unitId: "unit_satpam",
    grantedBy: SUPER_ADMIN_EMAIL,
    createdAt: pastDate(500),
    updatedAt: pastDate(500),
  });
  batch.update(adminDb.collection("registration_requests").doc(applicantKey), {
    status: "APPROVED",
    reviewedBy: SUPER_ADMIN_EMAIL,
    reviewNote: "Disetujui oleh Admin Utama",
    updatedAt: pastDate(500),
  });
  await assertSucceeds(batch.commit());

  await assertSucceeds(
    applicantDb.collection("authorized_controllers").doc(applicantKey).get()
  );
});

test("Incident Templates (/incident_templates): registered users can read, ONLY Super Admin can manage", async () => {
  const adminDb = testEnv
    .authenticatedContext(SUPER_ADMIN_UID, {
      email: SUPER_ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  const created = pastDate(3000);
  const userEmail = "petugas.templet@gmail.com";
  const userKey = "petugas_templet_gmail_com";
  const ctrlEmail = "danru.templet@gmail.com";
  const ctrlKey = "danru_templet_gmail_com";

  await assertSucceeds(
    adminDb.collection("authorized_controllers").doc(userKey).set({
      email: userEmail,
      displayName: "Petugas Templet",
      canEdit: false,
      unitId: "unit_parkir",
      grantedBy: SUPER_ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    adminDb.collection("authorized_controllers").doc(ctrlKey).set({
      email: ctrlEmail,
      displayName: "Danru Templet",
      canEdit: true,
      unitId: "unit_satpam",
      grantedBy: SUPER_ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );

  const userDb = testEnv
    .authenticatedContext("user_tpl_uid", { email: userEmail, email_verified: true })
    .firestore();
  const ctrlDb = testEnv
    .authenticatedContext("ctrl_tpl_uid", { email: ctrlEmail, email_verified: true })
    .firestore();
  const strangerDb = testEnv
    .authenticatedContext("stranger_tpl_uid", { email: "asing@gmail.com", email_verified: true })
    .firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const templatePayload = {
    hospitalCode: "RSMPP",
    templateName: "Templet Kejadian Parkir",
    category: "Lalu Lintas & Parkir",
    defaultTitle: "Laporan Insiden Area Parkir",
    defaultLocation: "Area Parkir Utama RSMPP",
    defaultStatus: "TINDAK_LANJUT",
    bodyTemplate: "1. Waktu & Lokasi:\n2. Kendaraan Terlibat:\n3. Kronologi:\n4. Tindakan:",
    sortOrder: 0,
    active: true,
    createdBy: SUPER_ADMIN_UID,
    updatedBy: SUPER_ADMIN_EMAIL,
    createdAt: created,
    updatedAt: created,
  };

  // Super Admin creates template
  await assertSucceeds(
    adminDb.collection("incident_templates").doc("tpl_parkir_1").set(templatePayload)
  );

  // Registered users (even PARKIR or Danru) can query and read active templates
  await assertSucceeds(
    userDb.collection("incident_templates").where("hospitalCode", "==", "RSMPP").get()
  );
  await assertSucceeds(
    userDb.collection("incident_templates").doc("tpl_parkir_1").get()
  );

  // Unregistered / unauthenticated CANNOT read or list templates
  await assertFails(
    strangerDb.collection("incident_templates").where("hospitalCode", "==", "RSMPP").get()
  );
  await assertFails(unauthDb.collection("incident_templates").doc("tpl_parkir_1").get());

  // Non-Super-Admin (even canEdit controller) CANNOT create, update, or delete templates
  await assertFails(
    ctrlDb.collection("incident_templates").doc("tpl_ctrl").set({
      ...templatePayload,
      createdBy: "ctrl_tpl_uid",
      updatedBy: ctrlEmail,
    })
  );
  await assertFails(
    ctrlDb.collection("incident_templates").doc("tpl_parkir_1").update({
      templateName: "Diubah Paksa",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(ctrlDb.collection("incident_templates").doc("tpl_parkir_1").delete());

  // Super Admin CAN update and delete template
  await assertSucceeds(
    adminDb.collection("incident_templates").doc("tpl_parkir_1").update({
      templateName: "Templet Kejadian Parkir & Gerbang",
      active: false,
      updatedBy: SUPER_ADMIN_EMAIL,
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(adminDb.collection("incident_templates").doc("tpl_parkir_1").delete());
});

test("Document Categories (/document_categories): registered users can read, ONLY Super Admin can add/edit/delete", async () => {
  const adminDb = testEnv
    .authenticatedContext(SUPER_ADMIN_UID, {
      email: SUPER_ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  const created = pastDate(2500);
  const userEmail = "petugas.kat@gmail.com";
  const userKey = "petugas_kat_gmail_com";

  await assertSucceeds(
    adminDb.collection("authorized_controllers").doc(userKey).set({
      email: userEmail,
      displayName: "Petugas Kategori",
      canEdit: true,
      unitId: "unit_satpam",
      grantedBy: SUPER_ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );

  const userDb = testEnv
    .authenticatedContext("user_kat_uid", { email: userEmail, email_verified: true })
    .firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const catPayload = {
    hospitalCode: "RSMPP",
    name: "Laporan Mingguan",
    sortOrder: 0,
    createdBy: SUPER_ADMIN_UID,
    updatedBy: SUPER_ADMIN_EMAIL,
    createdAt: created,
    updatedAt: created,
  };

  await assertSucceeds(adminDb.collection("document_categories").doc("cat_1").set(catPayload));
  await assertSucceeds(
    userDb.collection("document_categories").where("hospitalCode", "==", "RSMPP").get()
  );
  await assertFails(
    unauthDb.collection("document_categories").where("hospitalCode", "==", "RSMPP").get()
  );
  await assertFails(
    userDb.collection("document_categories").doc("cat_unauth").set({
      ...catPayload,
      createdBy: "user_kat_uid",
      updatedBy: userEmail,
    })
  );
  await assertFails(
    userDb.collection("document_categories").doc("cat_1").update({
      name: "Diubah User",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    adminDb.collection("document_categories").doc("cat_1").update({
      name: "Laporan Bulanan",
      sortOrder: 1,
      updatedBy: SUPER_ADMIN_EMAIL,
      updatedAt: pastDate(400),
    })
  );
  await assertSucceeds(adminDb.collection("document_categories").doc("cat_1").delete());
});

test("Emergency Contacts (/emergency_contacts): registered users read, controllers/admin manage, invalid payloads denied", async () => {
  const adminDb = testEnv
    .authenticatedContext(SUPER_ADMIN_UID, {
      email: SUPER_ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  const created = pastDate(2500);
  await assertSucceeds(
    adminDb.collection("authorized_controllers").doc(OPERATOR_KEY).set({
      email: OPERATOR_EMAIL,
      displayName: "Danru Shift 1",
      canEdit: true,
      unitId: "unit_satpam",
      grantedBy: SUPER_ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    adminDb.collection("authorized_controllers").doc(GUARD_KEY).set({
      email: GUARD_EMAIL,
      displayName: "Satpam Patrol",
      canEdit: false,
      unitId: "unit_satpam",
      grantedBy: SUPER_ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );

  const operatorDb = testEnv
    .authenticatedContext(OPERATOR_UID, { email: OPERATOR_EMAIL, email_verified: true })
    .firestore();
  const guardDb = testEnv
    .authenticatedContext(GUARD_UID, { email: GUARD_EMAIL, email_verified: true })
    .firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const damkarPayload = {
    hospitalCode: "RSMPP",
    name: "Damkar Kab. Cirebon",
    phoneNumber: "113",
    alternatePhone: "0231-321113",
    category: "DARURAT",
    unitOrAgency: "Dinas Pemadam Kebakaran",
    addressOrLocation: "Pos Damkar Palimanan",
    notes: "Siaga 24 jam kebakaran gedung",
    pinned: true,
    sortOrder: 0,
    createdBy: OPERATOR_UID,
    updatedBy: OPERATOR_EMAIL,
    createdAt: created,
    updatedAt: created,
  };

  await assertFails(
    unauthDb.collection("emergency_contacts").where("hospitalCode", "==", "RSMPP").get()
  );
  await assertFails(
    unauthDb.collection("emergency_contacts").doc("c_unauth").set(damkarPayload)
  );

  await assertSucceeds(
    operatorDb.collection("emergency_contacts").doc("c_damkar").set(damkarPayload)
  );

  await assertFails(
    operatorDb.collection("emergency_contacts").doc("c_bad_cat").set({
      ...damkarPayload,
      category: "INVALID_CAT",
    })
  );
  await assertFails(
    operatorDb.collection("emergency_contacts").doc("c_blank_phone").set({
      ...damkarPayload,
      phoneNumber: "",
    })
  );

  await assertSucceeds(
    guardDb.collection("emergency_contacts").where("hospitalCode", "==", "RSMPP").get()
  );
  await assertSucceeds(guardDb.collection("emergency_contacts").doc("c_damkar").get());
  await assertFails(
    guardDb.collection("emergency_contacts").doc("c_guard").set({
      ...damkarPayload,
      createdBy: GUARD_UID,
      updatedBy: GUARD_EMAIL,
    })
  );
  await assertFails(
    guardDb.collection("emergency_contacts").doc("c_damkar").update({
      phoneNumber: "999",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(guardDb.collection("emergency_contacts").doc("c_damkar").delete());

  await assertSucceeds(
    adminDb.collection("emergency_contacts").doc("c_damkar").update({
      phoneNumber: "0231-321113",
      notes: "Nomor langsung pos terdekat",
      pinned: true,
      updatedBy: SUPER_ADMIN_EMAIL,
      updatedAt: pastDate(400),
    })
  );
  await assertSucceeds(adminDb.collection("emergency_contacts").doc("c_damkar").delete());
});






