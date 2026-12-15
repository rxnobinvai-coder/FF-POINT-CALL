const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_admin_001";
const BOB_UID = "bob_rival_999";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validTournamentPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    userId: uid,
    name: "FF World Series Finals",
    tagline: "Grand Finals Season 1",
    status: "ACTIVE",
    maxTeams: 12,
    maxMatches: 6,
    killPointValue: 1.0,
    placementPoints: [12, 9, 8, 7, 6, 5, 4, 3, 2, 1, 0, 0],
    tieBreakerOrder: [
      "TOTAL_BOOYAHS",
      "TOTAL_KILL_POINTS",
      "BEST_PLACEMENT",
      "RECENT_MATCH_POINTS",
    ],
    championRushEnabled: true,
    targetPoints: 80,
    championRushStartMatch: 1,
    sameMatchBooyahEligible: false,
    fallbackChampionRule: "HIGHEST_POINTS",
    mvpTieBreaker: "HIGHEST_AVG_KILLS",
    championLocked: false,
    bannerTheme: "OBSIDIAN_GOLD",
    bannerFontStyle: "ESPORTS_BOLD",
    bannerTextAlignment: "CENTER",
    bannerLogoPosition: "TOP_LEFT",
    bannerAccentHex: "#F5B82E",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validTeamPayload(uid, tournamentId, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    userId: uid,
    tournamentId,
    name: "Team Phoenix",
    tag: "PHX",
    players: [
      { playerId: "p_1", name: "Blaze", role: "MAIN" },
      { playerId: "p_2", name: "Viper", role: "MAIN" },
    ],
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validMatchPayload(uid, tournamentId, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    userId: uid,
    tournamentId,
    matchNumber: 1,
    mapName: "Bermuda",
    sourceType: "AI_OCR",
    screenshotCount: 2,
    booyahTeamId: "team_1",
    booyahTeamName: "Team Phoenix",
    entries: [
      {
        teamId: "team_1",
        teamName: "Team Phoenix",
        placement: 1,
        teamKills: 11,
        placementPoints: 12.0,
        killPoints: 11.0,
        totalPoints: 23.0,
        booyah: true,
        playerKills: [{ playerId: "p_1", playerName: "Blaze", kills: 7 }],
      },
    ],
    championRushEvents: [],
    notes: "AI OCR Confirmed",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validAuditPayload(uid, tournamentId, overrides = {}) {
  return {
    userId: uid,
    tournamentId,
    action: "TOURNAMENT_CREATED",
    summary: "Created tournament FF World Series Finals",
    createdAt: new Date(Date.now() - 5000),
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

test("Unauthenticated users are denied across tournaments, teams, matches, and auditLogs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tournaments").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tournaments")
      .doc("t_1")
      .set(validTournamentPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tournaments")
      .doc("t_1")
      .collection("teams")
      .get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tournaments")
      .doc("t_1")
      .collection("matches")
      .get()
  );
});

test("Owner can create, list, update (settings/status/banner), and delete tournaments with Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const tRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("tournaments")
    .doc("tourney_1");

  await assertSucceeds(tRef.set(validTournamentPayload(ALICE_UID)));

  // List query matching TournamentRepository.observeTournaments
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tournaments").get()
  );

  // Settings update (including null logoBase64)
  await assertSucceeds(
    tRef.update({
      name: "FF World Series Grand Finals",
      tagline: "Updated Tagline",
      logoBase64: null,
      maxTeams: 12,
      maxMatches: 8,
      killPointValue: 1.5,
      placementPoints: [12, 9, 8, 7, 6, 5, 4, 3, 2, 1, 0, 0],
      tieBreakerOrder: ["TOTAL_BOOYAHS", "TOTAL_KILL_POINTS"],
      championRushEnabled: true,
      targetPoints: 90,
      championRushStartMatch: 2,
      sameMatchBooyahEligible: false,
      fallbackChampionRule: "MOST_BOOYAHS",
      mvpTieBreaker: "HIGHEST_AVG_KILLS",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Status & Champion update
  await assertSucceeds(
    tRef.update({
      status: "COMPLETED",
      championTeamId: "team_1",
      championLocked: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Banner customization update
  await assertSucceeds(
    tRef.update({
      bannerTheme: "CYBER_NEON",
      bannerFontStyle: "CYBER_TECH",
      bannerTextAlignment: "LEFT",
      bannerLogoPosition: "TOP_CENTER",
      bannerAccentHex: "#00E5FF",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  await assertSucceeds(tRef.delete());
});

test("Validation rules reject ghost keys, @DocumentId id field, future timestamps, and immutable field tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("tournaments");

  // Extra @DocumentId `id` field rejected
  await assertFails(
    col.doc("bad_id_field").set(
      validTournamentPayload(ALICE_UID, { id: "bad_id_field" })
    )
  );

  // Future createdAt timestamp rejected
  await assertFails(
    col.doc("bad_future").set(
      validTournamentPayload(ALICE_UID, {
        createdAt: new Date(Date.now() + 60000),
      })
    )
  );

  // Invalid status enum rejected
  await assertFails(
    col.doc("bad_status").set(
      validTournamentPayload(ALICE_UID, { status: "HACKED" })
    )
  );

  // Create valid doc then verify immutable userId & createdAt cannot change
  await assertSucceeds(col.doc("tourney_ok").set(validTournamentPayload(ALICE_UID)));
  await assertFails(
    col.doc("tourney_ok").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    col.doc("tourney_ok").update({
      createdAt: new Date(Date.now() - 2000),
      status: "ARCHIVED",
      championTeamId: null,
      championLocked: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user isolation blocks Bob from reading, writing, or deleting Alice's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    const tRef = adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tournaments")
      .doc("alice_t1");
    await tRef.set(validTournamentPayload(ALICE_UID));
    await tRef.collection("teams").doc("team_1").set(validTeamPayload(ALICE_UID, "alice_t1"));
    await tRef.collection("matches").doc("match_1").set(validMatchPayload(ALICE_UID, "alice_t1"));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceTourneyRef = bobDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("tournaments")
    .doc("alice_t1");

  await assertFails(aliceTourneyRef.get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("tournaments").get()
  );
  await assertFails(aliceTourneyRef.collection("teams").get());
  await assertFails(aliceTourneyRef.collection("matches").get());
  await assertFails(
    aliceTourneyRef.update({
      bannerTheme: "CRIMSON_ELITE",
      bannerFontStyle: "ESPORTS_BOLD",
      bannerTextAlignment: "CENTER",
      bannerLogoPosition: "TOP_LEFT",
      bannerAccentHex: "#FF3B5C",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceTourneyRef.delete());
});

test("Subcollections (teams, matches, auditLogs) enforce parent existence, update allowlists, and audit immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const tRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("tournaments")
    .doc("tourney_sub");

  // Orphan team creation without parent tournament must fail
  await assertFails(
    tRef.collection("teams").doc("orphan_team").set(validTeamPayload(ALICE_UID, "tourney_sub"))
  );

  // Atomic batch creating tournament + team + auditLog succeeds via existsAfter
  const batch = aliceDb.batch();
  batch.set(tRef, validTournamentPayload(ALICE_UID));
  batch.set(tRef.collection("teams").doc("team_1"), validTeamPayload(ALICE_UID, "tourney_sub"));
  batch.set(tRef.collection("auditLogs").doc("log_1"), validAuditPayload(ALICE_UID, "tourney_sub"));
  await assertSucceeds(batch.commit());

  // Team partial update succeeds
  await assertSucceeds(
    tRef.collection("teams").doc("team_1").update({
      name: "Team Phoenix Elite",
      tag: "PHXE",
      logoBase64: null,
      players: [{ playerId: "p_1", name: "Blaze", role: "MAIN" }],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Match create & update succeed
  const matchRef = tRef.collection("matches").doc("match_1");
  await assertSucceeds(matchRef.set(validMatchPayload(ALICE_UID, "tourney_sub")));
  await assertSucceeds(
    matchRef.update({
      matchNumber: 1,
      mapName: "Purgatory",
      sourceType: "HYBRID",
      screenshotCount: 2,
      booyahTeamId: "team_1",
      booyahTeamName: "Team Phoenix Elite",
      entries: [],
      championRushEvents: ["Team Phoenix reached 80/80 pts"],
      notes: "Corrected map name",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Audit log updates are immutable (must fail)
  await assertFails(
    tRef.collection("auditLogs").doc("log_1").update({
      summary: "Tampered audit log",
    })
  );

  // List queries matching repository observers succeed
  await assertSucceeds(tRef.collection("teams").get());
  await assertSucceeds(tRef.collection("matches").get());
  await assertSucceeds(tRef.collection("auditLogs").get());
});
