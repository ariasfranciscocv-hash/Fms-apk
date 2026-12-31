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
    titulo: "15% en Servicio Mayor",
    descuento: "15%",
    codigo: "FMS15",
    imagenUrl: "",
    activo: true,
    fechaCreacion: past,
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

test("Coupon: shared schema, optional fechaVencimiento, active client read, and inactive denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Active coupon without fechaVencimiento succeeds
  await assertSucceeds(
    aliceDb.collection("cupones").doc("CPN_1001").set(validCouponPayload(ALICE_UID))
  );

  // Active coupon with string fechaVencimiento succeeds
  await assertSucceeds(
    aliceDb.collection("cupones").doc("CPN_1004").set(
      validCouponPayload(ALICE_UID, { fechaVencimiento: "31/12/2026" })
    )
  );

  // Inactive coupon with Timestamp fechaVencimiento succeeds for owner
  await assertSucceeds(
    aliceDb.collection("cupones").doc("CPN_1005").set(
      validCouponPayload(ALICE_UID, {
        activo: false,
        fechaVencimiento: new Date(Date.now() + 86400000),
      })
    )
  );

  // FMS Taller non-admin owner query succeeds
  await assertSucceeds(
    aliceDb.collection("cupones").where("userId", "==", ALICE_UID).get()
  );

  // FMS Cliente query for active coupons succeeds for another signed-in user
  await assertSucceeds(
    bobDb.collection("cupones").where("activo", "==", true).get()
  );

  // Unfiltered list still denied for non-admins
  await assertFails(aliceDb.collection("cupones").get());

  // Inactive coupon denied to non-owner; mutation of owner coupon denied
  await assertFails(bobDb.collection("cupones").doc("CPN_1005").get());
  await assertFails(
    bobDb.collection("cupones").doc("CPN_1001").update({
      titulo: "Hack",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner can update allowed fields including fechaVencimiento
  await assertSucceeds(
    aliceDb.collection("cupones").doc("CPN_1001").update({
      titulo: "20% en Servicio Mayor",
      fechaVencimiento: "15/01/2027",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Tampered future fechaCreacion rejected
  await assertFails(
    aliceDb.collection("cupones").doc("CPN_1002").set(
      validCouponPayload(ALICE_UID, {
        fechaCreacion: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
    )
  );

  // Legacy field urlImagen / shadow field rejected on new writes
  await assertFails(
    aliceDb.collection("cupones").doc("CPN_1003").set({
      ...validCouponPayload(ALICE_UID),
      urlImagen: "https://example.com/old.jpg",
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

test("Client CRUD, order clientId + delete, and coupon description/delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Create client
  await assertSucceeds(
    aliceDb.collection("clientes").doc("CLI_1001").set({
      userId: ALICE_UID,
      name: "Ana Torres",
      phone: "4421112233",
      altPhone: "4429998877",
      email: "ana@example.com",
      notes: "Cliente frecuente",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Owner query succeeds; unfiltered list and cross-user read/delete denied
  await assertSucceeds(
    aliceDb.collection("clientes").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("clientes").get());
  await assertFails(bobDb.collection("clientes").doc("CLI_1001").get());
  await assertFails(bobDb.collection("clientes").doc("CLI_1001").delete());

  // Update client altPhone
  await assertSucceeds(
    aliceDb.collection("clientes").doc("CLI_1001").update({
      altPhone: "4425556677",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Create order linked via clientId, then delete as owner (bob denied)
  await assertSucceeds(
    aliceDb.collection("solicitudes").doc("FMS-777001").set(
      validOrderPayload(ALICE_UID, { clientId: "CLI_1001" })
    )
  );
  await assertFails(bobDb.collection("solicitudes").doc("FMS-777001").delete());
  await assertSucceeds(aliceDb.collection("solicitudes").doc("FMS-777001").delete());

  // Create coupon with description, toggle activo, delete as owner
  await assertSucceeds(
    aliceDb.collection("cupones").doc("CPN_777").set(
      validCouponPayload(ALICE_UID, { description: "Válido solo con cita" })
    )
  );
  await assertSucceeds(
    aliceDb.collection("cupones").doc("CPN_777").update({
      activo: false,
      description: "Pausado temporalmente",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(aliceDb.collection("cupones").doc("CPN_777").delete());
  await assertSucceeds(aliceDb.collection("clientes").doc("CLI_1001").delete());
});
