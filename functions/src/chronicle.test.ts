import assert from "node:assert/strict";
import test from "node:test";
import {
  buildChroniclePrompt,
  hasMatchEnded,
  normalizeMatch,
  validateNarrative,
} from "./chronicle.js";

const baseMatch = {
  homeTeamName: "SportPro",
  awayTeamName: "Rival",
  startedAtMillis: 1_700_000_000_000,
  finishedAtMillis: 1_700_000_060_000,
  status: "FINISHED",
  events: [
    { eventType: "MATCH_START", minute: 0 },
    { eventType: "GOAL", minute: 10, teamName: "SportPro" },
    { eventType: "GOAL", minute: 20, teamName: "Rival", status: "ANNULLED" },
    { eventType: "MATCH_END", minute: 60 },
  ],
};

test("derives score from non-annulled goal events", () => {
  const match = normalizeMatch("m1", baseMatch);
  assert.equal(match.homeScore, 1);
  assert.equal(match.awayScore, 0);
});

test("accepts finished status and match-end event", () => {
  assert.equal(hasMatchEnded(normalizeMatch("m1", baseMatch)), true);
  assert.equal(hasMatchEnded(normalizeMatch("m2", {
    ...baseMatch,
    events: baseMatch.events.filter((event) => event.eventType !== "MATCH_END"),
  })), false);
});

test("prompt preserves event data but sets no-invention boundary", () => {
  const match = normalizeMatch("m1", {
    ...baseMatch,
    events: [
      ...baseMatch.events,
      { eventType: "GOAL", playerName: "Ana", notes: "Gol" },
    ],
  });
  const prompt = buildChroniclePrompt(match);
  assert.match(prompt, /No inventes/);
  assert.match(prompt, /Ana/);
});

test("rejects empty or oversized generated narrative", () => {
  assert.throws(() => validateNarrative("corta"));
  assert.throws(() => validateNarrative("x".repeat(6001)));
});
