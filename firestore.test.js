const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTimestamp() {
  return new Date(Date.now() - 2000);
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

test("Unauthenticated caller: cannot read or write products, sales, or cashShifts", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("sales").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("cashShifts").get());
});

test("Authenticated owner: can CRUD product and record POS sale + kardex", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastTimestamp();
  const prodRef = aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1");

  await assertSucceeds(
    prodRef.set({
      userId: ALICE_UID,
      codigoProducto: "LAPI-0001",
      codigoBarras: "775000001",
      nombreProducto: "Lapicero Pilot Frixion Negro",
      nombreNormalizado: "frixion lapicero negro pilot",
      categoria: "Lapiceros",
      subcategoria: "Borrables",
      marca: "Pilot",
      presentacion: "Unidad",
      coloresDisponibles: ["Negro", "Azul"],
      precioVenta: 7.5,
      precioCompraReferencia: 4.5,
      stockActual: 20,
      stockMinimo: 5,
      cantidadReservada: 0,
      estante: "A1",
      nivel: "2",
      posicion: "3",
      imagenUrl: "",
      requiereCompletarPrecio: false,
      destacado: true,
      estado: "Activo",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    prodRef.update({
      stockActual: 18,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  const saleRef = aliceDb.collection("users").doc(ALICE_UID).collection("sales").doc("sale_1");
  await assertSucceeds(
    saleRef.set({
      userId: ALICE_UID,
      numeroVenta: "V-000001",
      clienteNombre: "Cliente Mostrador",
      metodoPago: "Yape",
      referenciaPago: "987654",
      subtotal: 12.71,
      descuentoTotal: 0,
      descuentoPuntos: 0,
      puntosGanados: 1,
      puntosCanjeados: 0,
      igv: 2.29,
      total: 15.0,
      montoRecibido: 15.0,
      vuelto: 0.0,
      pagoValidado: true,
      origen: "POS",
      estado: "Completada",
      operacionUuid: "uuid-1234",
      items: [{ productoId: "prod_1", nombre: "Lapicero Pilot Frixion Negro", cantidad: 2, subtotal: 15.0 }],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Anular venta allowed
  await assertSucceeds(
    saleRef.update({
      estado: "Anulada",
      motivoAnulacion: "Error de digito",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Modifying total on sale is blocked
  await assertFails(
    saleRef.update({
      total: 1.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user isolation: Bob cannot read or mutate Alice's collections", async () => {
  const now = pastTimestamp();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("users").doc(ALICE_UID).collection("suppliers").doc("sup_1").set({
      userId: ALICE_UID,
      ruc: "20100047218",
      razonSocial: "TAI LOY S.A.",
      estadoSunat: "ACTIVO",
      condicionSunat: "HABIDO",
      estadoVerificacion: "Verificado en SUNAT",
      estado: "Activo",
      createdAt: now,
      updatedAt: now,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("suppliers").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("suppliers").doc("sup_1").get());
});

test("Schema validation: rejects invalid RUC length, invalid payment method, and immutable audit update", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastTimestamp();

  // Bad RUC length (10 digits)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("suppliers").doc("sup_bad").set({
      userId: ALICE_UID,
      ruc: "2010004721",
      razonSocial: "Bad RUC SAC",
      estadoSunat: "ACTIVO",
      condicionSunat: "HABIDO",
      estadoVerificacion: "Pendiente",
      estado: "Activo",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Invalid payment method (only Efectivo or Yape allowed)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("sales").doc("sale_bad").set({
      userId: ALICE_UID,
      numeroVenta: "V-000002",
      clienteNombre: "Ana",
      metodoPago: "Bitcoin",
      subtotal: 10,
      igv: 1.8,
      total: 11.8,
      origen: "POS",
      estado: "Completada",
      operacionUuid: "uuid-999",
      items: [{ productoId: "p1", cantidad: 1 }],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Audit logs are immutable after creation
  const auditRef = aliceDb.collection("users").doc(ALICE_UID).collection("auditLogs").doc("aud_1");
  await assertSucceeds(
    auditRef.set({
      userId: ALICE_UID,
      usuarioNombre: "Admin",
      accion: "CREAR_PRODUCTO",
      entidadAfectada: "productos",
      detalle: "Creo LAPI-0001",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(auditRef.update({ detalle: "Modificado" }));
  await assertFails(auditRef.delete());
});

test("Banners and extended Product Plus fields: owner CRUD allowed, cross-user and invalid accionTipo denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastTimestamp();

  const bannerRef = aliceDb.collection("users").doc(ALICE_UID).collection("banners").doc("ban_1");
  await assertSucceeds(
    bannerRef.set({
      userId: ALICE_UID,
      titulo: "Campaña Escolar Trujillo 2026",
      subtitulo: "Listas completas en 1 clic",
      textoBoton: "Ver listas",
      imagenUrl: "",
      accionTipo: "Listas",
      accionDestino: "LISTAS",
      orden: 1,
      activo: true,
      fechaInicio: "2025-01-01",
      fechaFin: "2027-12-31",
      colorAcentoHex: "#701880",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Invalid accionTipo rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("banners").doc("ban_bad").set({
      userId: ALICE_UID,
      titulo: "Invalido",
      accionTipo: "ExternalHack",
      activo: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user isolation on banners
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("banners").get());

  // Extended product Plus fields allowed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_plus").set({
      userId: ALICE_UID,
      codigoProducto: "CUAD-0009",
      nombreProducto: "Cuaderno Standford Plus",
      descripcion: "Tapa dura laminada",
      caracteristicas: "100 hojas cuadriculadas",
      categoria: "Cuadernos",
      variantes: [{ nombre: "Morado", imagenUrl: "", stockActual: 10, skuVariante: "CUAD-0009-M" }],
      galeriaUrls: [],
      precioVenta: 14.5,
      precioAnterior: 17.0,
      stockActual: 10,
      stockMinimo: 5,
      pendienteImagen: true,
      estado: "Activo",
      createdAt: now,
      updatedAt: now,
    })
  );
});
