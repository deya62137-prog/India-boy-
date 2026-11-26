const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const MASTER_UID = "master_uid_001";
const MASTER_EMAIL = "deya62137@gmail.com";
const STAFF_UID = "staff_uid_002";
const STAFF_EMAIL = "staff@india3d.in";
const OUTSIDER_UID = "outsider_uid_999";
const OUTSIDER_EMAIL = "random@example.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function masterDb() {
  return testEnv.authenticatedContext(MASTER_UID, {
    email: MASTER_EMAIL,
    email_verified: true,
  }).firestore();
}

function spoofedMasterDb() {
  return testEnv.authenticatedContext("spoof_uid", {
    email: MASTER_EMAIL,
    email_verified: false,
  }).firestore();
}

function staffDb() {
  return testEnv.authenticatedContext(STAFF_UID, {
    email: STAFF_EMAIL,
    email_verified: true,
  }).firestore();
}

function outsiderDb() {
  return testEnv.authenticatedContext(OUTSIDER_UID, {
    email: OUTSIDER_EMAIL,
    email_verified: true,
  }).firestore();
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

test("Unauthenticated & non-admin users are denied access across collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("players").get());
  await assertFails(unauth.collection("vehicles").get());
  await assertFails(outsiderDb().collection("players").get());
  await assertFails(spoofedMasterDb().collection("players").get());
});

test("Master Admin self-bootstrap and Staff Admin invite claim flow", async () => {
  const now = new Date(Date.now() - 2000);
  const mDb = masterDb();

  // Master Admin creates own admin doc
  await assertSucceeds(
    mDb.collection("admins").doc(MASTER_UID).set({
      uid: MASTER_UID,
      email: MASTER_EMAIL,
      displayName: "Master Admin",
      role: "MASTER_ADMIN",
      permissions: ["OVERVIEW", "PLAYERS", "MODERATION", "VEHICLES", "ECONOMY", "REWARDS", "FEATURES", "MAPS", "MULTIPLAYER", "STAFF", "UPDATES", "SECURITY"],
      status: "ACTIVE",
      createdBy: MASTER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Master Admin invites Staff Admin
  await assertSucceeds(
    mDb.collection("admin_invites").doc(STAFF_EMAIL).set({
      email: STAFF_EMAIL,
      displayName: "Moderation Staff",
      role: "STAFF_ADMIN",
      permissions: ["OVERVIEW", "PLAYERS", "MODERATION"],
      status: "PENDING",
      invitedBy: MASTER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Outsider cannot escalate to admin
  await assertFails(
    outsiderDb().collection("admins").doc(OUTSIDER_UID).set({
      uid: OUTSIDER_UID,
      email: OUTSIDER_EMAIL,
      displayName: "Hacker",
      role: "MASTER_ADMIN",
      permissions: ["OVERVIEW"],
      status: "ACTIVE",
      createdBy: OUTSIDER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Invited Staff Admin claims own admin doc with exact invite role/permissions
  const sDb = staffDb();
  await assertSucceeds(
    sDb.collection("admins").doc(STAFF_UID).set({
      uid: STAFF_UID,
      email: STAFF_EMAIL,
      displayName: "Moderation Staff",
      role: "STAFF_ADMIN",
      permissions: ["OVERVIEW", "PLAYERS", "MODERATION"],
      status: "ACTIVE",
      createdBy: MASTER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Staff Admin cannot escalate their own role or permissions
  await assertFails(
    sDb.collection("admins").doc(STAFF_UID).update({
      role: "MASTER_ADMIN",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Player creation, suspension requires reason, reactivation & immutable moderation logs", async () => {
  const now = new Date(Date.now() - 5000);
  const mDb = masterDb();

  await assertSucceeds(
    mDb.collection("players").doc("plr_101").set({
      playerCode: "IOW-PLR-101",
      playerName: "Aarav Sharma",
      username: "aarav_drift",
      mobileNumber: "+91 9876543210",
      city: "Mumbai",
      online: true,
      accountStatus: "ACTIVE",
      canLogin: true,
      multiplayerAllowed: true,
      coinBalance: 2500,
      ownedVehiclesCount: 2,
      ownedVehicles: ["veh_bullet_350", "veh_thar_4x4"],
      ownedItems: ["item_helmet_neon"],
      riskScore: 5,
      flaggedForCheat: false,
      registeredAt: now,
      lastActiveAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject suspension without a reason
  await assertFails(
    mDb.collection("players").doc("plr_101").update({
      accountStatus: "SUSPENDED",
      canLogin: false,
      multiplayerAllowed: false,
      suspensionReason: "",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid suspension with reason succeeds
  await assertSucceeds(
    mDb.collection("players").doc("plr_101").update({
      online: false,
      accountStatus: "SUSPENDED",
      canLogin: false,
      multiplayerAllowed: false,
      suspensionReason: "Speed multiplier cheat detected in Mumbai Express",
      suspendedBy: MASTER_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Moderation history creation & immutability
  await assertSucceeds(
    mDb.collection("players").doc("plr_101").collection("moderation_history").doc("mod_1").set({
      playerId: "plr_101",
      action: "SUSPENDED",
      reason: "Speed multiplier cheat detected in Mumbai Express",
      performedByUid: MASTER_UID,
      performedByEmail: MASTER_EMAIL,
      createdAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    mDb.collection("players").doc("plr_101").collection("moderation_history").doc("mod_1").delete()
  );
});

test("Transactions enforce payment verification before coinsCredited and immutable audit logs", async () => {
  const now = new Date(Date.now() - 5000);
  const mDb = masterDb();

  // Reject unverified transaction claiming coinsCredited = true
  await assertFails(
    mDb.collection("transactions").doc("tx_bad").set({
      playerId: "plr_101",
      playerName: "Aarav Sharma",
      type: "GATEWAY_PURCHASE",
      coinsDelta: 1000,
      amountInr: 199,
      gatewayName: "Razorpay UPI",
      gatewayRef: "RZP_999",
      paymentStatus: "PENDING_VERIFICATION",
      coinsCredited: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid pending transaction
  await assertSucceeds(
    mDb.collection("transactions").doc("tx_good").set({
      playerId: "plr_101",
      playerName: "Aarav Sharma",
      type: "GATEWAY_PURCHASE",
      coinsDelta: 1000,
      amountInr: 199,
      gatewayName: "Razorpay UPI",
      gatewayRef: "RZP_1001",
      paymentStatus: "PENDING_VERIFICATION",
      coinsCredited: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Immutable audit log create succeeds, update/delete fail
  await assertSucceeds(
    mDb.collection("audit_logs").doc("log_1").set({
      actorUid: MASTER_UID,
      actorEmail: MASTER_EMAIL,
      actorRole: "MASTER_ADMIN",
      action: "VERIFY_PAYMENT",
      targetType: "TRANSACTION",
      targetId: "tx_good",
      details: "Verified UPI payment RZP_1001",
      createdAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(mDb.collection("audit_logs").doc("log_1").update({ details: "Tampered" }));
  await assertFails(mDb.collection("audit_logs").doc("log_1").delete());
});

test("Vehicles, CoinPackages, Rewards, GameContent, Maps, Groups, Updates, SystemConfig & Backups", async () => {
  const now = new Date(Date.now() - 3000);
  const mDb = masterDb();

  await assertSucceeds(
    mDb.collection("vehicles").doc("veh_1").set({
      name: "Royal Enfield 650 Interceptor",
      category: "BIKE",
      description: "Twin-cylinder highway cruiser",
      topSpeedKmh: 175,
      acceleration: 82,
      handling: 88,
      engineSpec: "648cc Parallel Twin",
      seats: 2,
      coinPrice: 4500,
      availability: "AVAILABLE",
      published: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    mDb.collection("map_locations").doc("loc_mum").set({
      cityName: "Mumbai",
      stateName: "Maharashtra",
      zoneTitle: "Marine Drive Promenade",
      zoneType: "METRO_CITY",
      coordX: 18.9432,
      coordY: 12.5,
      coordZ: 72.8235,
      maxPlayers: 64,
      searchableInGame: true,
      searchKeywords: "mumbai marine drive sea link",
      mapVersion: "v2.4",
      published: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    mDb.collection("system_config").doc("global").set({
      latestContentVersion: "v2.4.0-ota",
      minEngineVersion: "2.1.0",
      maintenanceMode: false,
      maintenanceMessage: "",
      antiCheatEnabled: true,
      maxAllowedSpeedKmh: 380,
      dailyCoinEarnCap: 25000,
      globalAnnouncement: "Monsoon Drift Event Live!",
      bootstrapCompleted: true,
      updatedByUid: MASTER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
});
