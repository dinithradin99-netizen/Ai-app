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

function validAnalysis(uid, ts) {
  return {
    userId: uid,
    sourceType: "LIVE",
    exchange: "BINANCE",
    symbol: "BTCUSDT",
    timeframe: "15m",
    signal: "BUY",
    confidence: 78,
    currentPrice: 95120.5,
    entryLow: 94850.0,
    entryHigh: 95050.0,
    stopLoss: 94200.0,
    tp1: 95900.0,
    tp2: 96650.0,
    tp3: 97400.0,
    riskReward: "1:2.4",
    htfBias: "BULLISH",
    summary: "Bullish MSS after SSL sweep with fresh FVG discount entry.",
    reasons: ["SSL sweep confirmed", "Bullish BOS on 15m", "RSI recovery above 50"],
    tradePlan: "1. Direction: LONG\n2. HTF Bias: Bullish",
    invalidation: "15m close below 94200.0",
    alternativeScenario: "Failure to hold FVG targets 93600 demand.",
    strategyTags: ["ICT", "SMC", "FVG", "SSL"],
    uncertaintyNote: "Live Binance spot OHLCV data.",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validJournal(uid, ts) {
  return {
    userId: uid,
    symbol: "ETHUSDT",
    exchange: "BYBIT",
    timeframe: "1H",
    direction: "LONG",
    status: "OPEN",
    entryPrice: 3420.0,
    stopLoss: 3350.0,
    takeProfit: 3600.0,
    positionSizeUsd: 1000.0,
    setupTags: ["OB", "BOS"],
    notes: "Entered on retest of H1 bullish order block.",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validAlert(uid, ts) {
  return {
    userId: uid,
    symbol: "SOLUSDT",
    exchange: "BINANCE",
    timeframe: "15m",
    conditionType: "LIQUIDITY_SWEEP",
    targetPrice: 215.5,
    note: "Watch BSL sweep above London high",
    active: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users cannot read or write any user subcollection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/analyses`).get());
  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/analyses/a1`).set(validAnalysis(ALICE_UID, ts))
  );
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/journal`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/alerts`).get());
});

test("Owner can CRUD analyses, journal entries, and alerts", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const later = new Date(Date.now() - 1000);

  // Analyses
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/analyses/an_1`).set(validAnalysis(ALICE_UID, ts))
  );
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/analyses`).get());
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/analyses/an_1`).update({
      summary: "Updated thesis after London close.",
      updatedAt: later,
    })
  );
  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/analyses/an_1`).delete());

  // Journal
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/journal/j_1`).set(validJournal(ALICE_UID, ts))
  );
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/journal`).get());
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/journal/j_1`).update({
      status: "WIN",
      exitPrice: 3580.0,
      pnlUsd: 46.78,
      rMultiple: 2.28,
      updatedAt: later,
    })
  );
  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/journal/j_1`).delete());

  // Alerts
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/alerts/al_1`).set(validAlert(ALICE_UID, ts))
  );
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/alerts`).get());
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/alerts/al_1`).update({
      active: false,
      updatedAt: later,
    })
  );
  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/alerts/al_1`).delete());
});

test("Cross-user access and invalid payloads are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    bobDb.doc(`users/${BOB_UID}/journal/bob_j1`).set(validJournal(BOB_UID, ts))
  );
  await assertFails(aliceDb.doc(`users/${BOB_UID}/journal/bob_j1`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/journal`).get());
  await assertFails(
    aliceDb.doc(`users/${BOB_UID}/journal/bob_j1`).update({ notes: "Hijack" })
  );

  // Reject extra `id` field (breaks @DocumentId)
  const withId = { ...validAnalysis(ALICE_UID, ts), id: "an_2" };
  await assertFails(aliceDb.doc(`users/${ALICE_UID}/analyses/an_2`).set(withId));

  // Reject invalid enum
  const badSignal = { ...validAnalysis(ALICE_UID, ts), signal: "GUARANTEED_WIN" };
  await assertFails(aliceDb.doc(`users/${ALICE_UID}/analyses/an_3`).set(badSignal));

  // Reject future timestamp
  const futureTs = new Date(Date.now() + 60000);
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/alerts/al_bad`).set(validAlert(ALICE_UID, futureTs))
  );

  // Reject immutable createdAt mutation
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/alerts/al_ok`).set(validAlert(ALICE_UID, ts))
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/alerts/al_ok`).update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
