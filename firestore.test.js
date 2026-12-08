const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_provider_123";
const BOB_UID = "bob_customer_456";
const CHARLIE_UID = "charlie_outsider_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid) {
  const now = new Date(Date.now() - 2000);
  return {
    ownerUid: uid,
    displayName: "Ravi Kumar",
    activeRoleIdsCsv: "customer,service_provider",
    preferredCity: "Bilaspur",
    preferredState: "Chhattisgarh",
    preferredPinCode: "495001",
    createdAt: now,
    updatedAt: now,
  };
}

function validListingPayload(uid) {
  const now = new Date(Date.now() - 2000);
  return {
    ownerUid: uid,
    ownerName: "Ravi Kumar",
    ownerRole: "Property Owner",
    moduleId: "property",
    subcategory: "Houses",
    title: "2BHK Furnished Rental Home near Vyapar Vihar",
    description: "Clean family house with parking and water supply",
    priceInr: 8500,
    billingUnit: "per month",
    depositInr: 10000,
    transportFeeInr: 0,
    stockQty: 1,
    cityOrVillage: "Bilaspur",
    district: "Bilaspur",
    stateOrUt: "Chhattisgarh",
    pinCode: "495001",
    latitude: 22.0797,
    longitude: 82.1409,
    serviceRadiusKm: 25,
    codEligible: false,
    bookingMode: "REQUEST_TO_BOOK",
    workingHours: "08:00 AM - 09:00 PM",
    experienceYears: 3,
    amenitiesCsv: "Parking, Wi-Fi, Water",
    verificationStatus: "SELF_REGISTERED",
    active: true,
    devSample: false,
    createdAt: now,
    updatedAt: now,
  };
}

function validBookingPayload(customerUid, ownerUid, listingId) {
  const now = new Date(Date.now() - 1000);
  return {
    customerUid,
    ownerUid,
    listingId,
    moduleId: "property",
    listingTitle: "2BHK Furnished Rental Home near Vyapar Vihar",
    subcategory: "Houses",
    customerName: "Bob Customer",
    providerName: "Ravi Kumar",
    startDateEpochDay: 20500,
    endDateEpochDay: 20500,
    startHour: 10,
    durationHours: 2,
    durationLabel: "Monthly",
    quantity: 1,
    totalPayable: 8500,
    paymentMethod: "UPI_QR",
    paymentStatus: "UPI_QR_PENDING_VERIFICATION",
    bookingStatus: "REQUESTED",
    deliveryOtp: "4829",
    otpVerified: false,
    dropAddress: "Bilaspur 495001",
    createdAt: now,
    updatedAt: now,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users are rejected across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("listings").where("active", "==", true).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("bookings").where("customerUid", "==", ALICE_UID).get());
});

test("User profile strictly isolates PII to ownerUid", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());

  // Shadow update with ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({
      ...validProfilePayload(BOB_UID),
      createdAt: new Date(Date.now() + 60000),
    })
  );
});

test("Listings allow active query, owner mutations, and reject non-owner edits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("listings").doc("home_1").set(validListingPayload(ALICE_UID)));
  await assertSucceeds(bobDb.collection("listings").where("active", "==", true).get());
  // Unfiltered list on listings rejected
  await assertFails(bobDb.collection("listings").get());
  // Non-owner cannot hijack price
  await assertFails(
    bobDb.collection("listings").doc("home_1").update({
      priceInr: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Owner partial update succeeds
  await assertSucceeds(
    aliceDb.collection("listings").doc("home_1").update({
      priceInr: 9000,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Bookings enforce parent listing existence, participant queries, and terminal state lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(aliceDb.collection("listings").doc("hotel_1").set(validListingPayload(ALICE_UID)));

  // Orphaned booking without listing fails
  await assertFails(bobDb.collection("bookings").doc("b_orphan").set(validBookingPayload(BOB_UID, ALICE_UID, "missing_listing")));

  // Valid booking succeeds
  await assertSucceeds(bobDb.collection("bookings").doc("b_1").set(validBookingPayload(BOB_UID, ALICE_UID, "hotel_1")));

  // Scoped participant queries succeed; outsider denied
  await assertSucceeds(bobDb.collection("bookings").where("customerUid", "==", BOB_UID).get());
  await assertSucceeds(aliceDb.collection("bookings").where("ownerUid", "==", ALICE_UID).get());
  await assertFails(charlieDb.collection("bookings").doc("b_1").get());
  await assertFails(charlieDb.collection("bookings").where("customerUid", "==", BOB_UID).get());

  // Provider completes with OTP verified
  await assertSucceeds(
    aliceDb.collection("bookings").doc("b_1").update({
      bookingStatus: "COMPLETED",
      otpVerified: true,
      paymentStatus: "SETTLED_LOCAL",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Terminal state lock prevents mutation after COMPLETED
  await assertFails(
    bobDb.collection("bookings").doc("b_1").update({
      bookingStatus: "CANCELLED",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});
