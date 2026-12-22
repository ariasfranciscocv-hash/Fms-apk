const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_1";
const BOB_UID = "bob_user_2";
const ADMIN_UID = "7aFXbgvVxbXXusy6vRWcnl1otSa2";
const ADMIN_EMAIL = "arias.francisco.cv@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validOrderPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    clientName: "Carlos Mendoza",
    clientPhone: "4421234567",
    vehicleInfo: "Nissan Versa 2022 Blanco",
    category: "Hojalatería y Pintura",
    faultOrService: "Rayón en fascia delantera",
    date: "22/12/2026 11:45",
    status: "Nueva",
    diagnosis: "",
    quoteAmount: 0,
    internalNotes: "Registro manual en taller FMS.",
    photos: [],
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

function validCouponPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    codigo: "FMS20OFF",
    titulo: "20% en afinación",
    descuento: "20% OFF",
    urlImagen: "",
    activo: true,
    fechaCreacion: "22/12/2026 11:45",
    createdAt: past,
    updatedAt: past,
    ...overrides,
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

test("Unauthenticated users are denied on all collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("solicitudes").get());
  await assertFails(
    db.collection("solicitudes").doc("FMS-100001").set(validOrderPayload(ALICE_UID))
  );
  await assertFails(db.collection("cupones").get());
  await assertFails(
    db.collection("cupones").doc("CPN_1").set(validCouponPayload(ALICE_UID))
  );
  await assertFails(db.collection("configuracion").doc("whatsapp").get());
});

test("ServiceOrder: owner create, partial update, filtered list, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("solicitudes").doc("FMS-123456").set(validOrderPayload(ALICE_UID))
  );

  // Filtered query matching Kotlin non-admin query
  await assertSucceeds(
    aliceDb.collection("solicitudes").where("userId", "==", ALICE_UID).get()
  );

  // Unfiltered list denied for non-admin
  await assertFails(aliceDb.collection("solicitudes").get());

  // Cross-user read & update denied
  await assertFails(bobDb.collection("solicitudes").doc("FMS-123456").get());
  await assertFails(
    bobDb.collection("solicitudes").doc("FMS-123456").update({
      status: "Cotizada",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Partial update by owner succeeds
  await assertSucceeds(
    aliceDb.collection("solicitudes").doc("FMS-123456").update({
      status: "Cotizada",
      diagnosis: "Fascia requiere pintura",
      quoteAmount: 2500,
      internalNotes: "Cotización enviada",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable field change
  await assertFails(
    aliceDb.collection("solicitudes").doc("FMS-123456").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject extra ghost field / @DocumentId id
  await assertFails(
    aliceDb.collection("solicitudes").doc("FMS-123457").set({
      ...validOrderPayload(ALICE_UID),
      id: "FMS-123457",
    })
  );

  // Mark as Entregada (terminal state for non-admin)
  await assertSucceeds(
    aliceDb.collection("solicitudes").doc("FMS-123456").update({
      status: "Entregada",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("solicitudes").doc("FMS-123456").update({
      status: "Nueva",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Coupon: owner create, filtered list, validation, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("cupones").doc("CPN_1001").set(validCouponPayload(ALICE_UID))
  );

  await assertSucceeds(
    aliceDb.collection("cupones").where("userId", "==", ALICE_UID).get()
  );

  await assertFails(aliceDb.collection("cupones").get());
  await assertFails(bobDb.collection("cupones").doc("CPN_1001").get());

  // Tampered future timestamp rejected
  await assertFails(
    aliceDb.collection("cupones").doc("CPN_1002").set(
      validCouponPayload(ALICE_UID, {
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
    )
  );

  // Shadow field rejected
  await assertFails(
    aliceDb.collection("cupones").doc("CPN_1003").set({
      ...validCouponPayload(ALICE_UID),
      extraField: "hack",
    })
  );
});

test("Admin can list all orders/coupons and manage configuracion; spoofed unverified email denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const spoofDb = testEnv
    .authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false })
    .firestore();

  await assertSucceeds(
    aliceDb.collection("solicitudes").doc("FMS-900001").set(validOrderPayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("cupones").doc("CPN_9001").set(validCouponPayload(ALICE_UID))
  );

  // Admin can list everything
  await assertSucceeds(adminDb.collection("solicitudes").get());
  await assertSucceeds(adminDb.collection("cupones").get());

  // Spoofed unverified email cannot list all or write config
  await assertFails(spoofDb.collection("solicitudes").get());
  await assertFails(
    spoofDb.collection("configuracion").doc("whatsapp").set({
      numeroActivo: "524420000000",
      nombreTaller: "Spoof",
      firma: "",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin writes configuracion/whatsapp; signed-in user reads it; non-admin cannot write
  await assertSucceeds(
    adminDb.collection("configuracion").doc("whatsapp").set({
      numeroActivo: "524421112233",
      nombreTaller: "FMS Automotive Solutions",
      firma: "Gracias por su preferencia",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(aliceDb.collection("configuracion").doc("whatsapp").get());
  await assertFails(
    aliceDb.collection("configuracion").doc("whatsapp").update({
      numeroActivo: "524429999999",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
