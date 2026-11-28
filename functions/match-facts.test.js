const test = require('node:test');
const assert = require('node:assert/strict');
const { matchFacts } = require('./match-facts');

const row = (id, data) => ({ id, data: () => data });

test('excludes voided goals and transmits only event type, minute and side', () => {
  const data = matchFacts([
    row('goal-123', { typeId: 'goal', side: 'HOME', seconds: 359, version: 1, player: 'Private name' }),
    row('goal-456', { typeId: 'goal', side: 'AWAY', seconds: 900, version: 2, voided: true }),
    row('card-789', { typeId: 'yellow_card', side: 'AWAY', seconds: 481, version: 1, observations: 'Private notes' }),
    row('clock-000', { typeId: 'period_start', side: '', seconds: 0, version: 1 }),
  ]);
  assert.deepEqual(data.promptData, {
    marcador: { local: 1, visitante: 0 },
    eventos: [
      { minuto: 5, evento: 'gol', equipo: 'local' },
      { minuto: 8, evento: 'tarjeta amarilla', equipo: 'visitante' },
    ],
  });
});

test('a correction invalidates an earlier draft even when the score is unchanged', () => {
  const base = { typeId: 'goal', side: 'HOME', seconds: 60 };
  const original = matchFacts([row('event', { ...base, version: 1 })]);
  const corrected = matchFacts([row('event', { ...base, version: 2 })]);
  assert.notEqual(original.fingerprint, corrected.fingerprint);
  assert.deepEqual(original.promptData, corrected.promptData);
});
