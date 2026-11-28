const { createHash } = require('node:crypto');

const labels = {
  goal: 'gol', yellow_card: 'tarjeta amarilla', red_card: 'tarjeta roja',
  substitution: 'sustitución', penalty: 'penal', foul: 'falta',
  corner_kick: 'córner', goal_kick: 'saque de meta', throw_in: 'saque lateral',
  offside: 'fuera de juego',
};

function matchFacts(documents) {
  const rows = documents.map((doc) => ({ id: doc.id, ...doc.data() }));
  const relevant = rows.filter((row) =>
    Object.hasOwn(labels, row.typeId) && !row.voided && ['HOME', 'AWAY'].includes(row.side));
  const marker = { local: 0, visitante: 0 };
  for (const row of relevant) {
    if (row.typeId === 'goal') marker[row.side === 'HOME' ? 'local' : 'visitante']++;
  }
  const recent = relevant.sort((a, b) => a.seconds - b.seconds || a.id.localeCompare(b.id));
  const fingerprint = createHash('sha256')
    .update(JSON.stringify(rows.map((row) => [row.id, row.version]).sort((a, b) => a[0].localeCompare(b[0]))))
    .digest('hex');
  return {
    fingerprint,
    eventCount: relevant.length,
    promptData: {
      marcador: marker,
      eventos: recent.slice(-80).map((row) => ({
        minuto: Math.floor(row.seconds / 60), evento: labels[row.typeId],
        equipo: row.side === 'HOME' ? 'local' : 'visitante',
      })),
    },
  };
}

module.exports = { matchFacts };
