const { initializeApp } = require('firebase-admin/app');
const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const { onDocumentCreated, onDocumentWritten } = require('firebase-functions/v2/firestore');
const { defineSecret } = require('firebase-functions/params');
const { matchFacts } = require('./match-facts');

const app = initializeApp();
const database = 'sportpro-live';
const region = 'southamerica-west1';
const db = getFirestore(app, database);
const apiKey = defineSecret('SPORTPRO_OPENAI_API_KEY');

async function generateDraft(facts) {
  const response = await fetch('https://api.openai.com/v1/responses', {
    method: 'POST',
    headers: { Authorization: 'Bearer ' + apiKey.value(), 'Content-Type': 'application/json' },
    signal: AbortSignal.timeout(25_000),
    body: JSON.stringify({
      model: 'gpt-4.1-mini',
      store: false,
      max_output_tokens: 500,
      instructions: 'Redacta un resumen breve de fútbol en español para que lo revise el entrenador. Usa solo los hechos proporcionados. Usa «local» y «visitante». No inventes nombres, reacciones, tácticas ni jugadas. Si hay pocos eventos, limita el detalle.',
      input: JSON.stringify(facts),
    }),
  });
  if (!response.ok) throw new Error('PROVIDER');
  const result = await response.json();
  const text = (result.output ?? []).flatMap((row) => row.content ?? [])
    .filter((part) => part.type === 'output_text').map((part) => part.text).join('\n').trim();
  if (!text || text.length > 3000) throw new Error('INVALID_DRAFT');
  return text;
}

exports.processMatchSummary = onDocumentWritten({
  document: 'matches/{matchId}/summaries/work', database, region, secrets: [apiKey],
  timeoutSeconds: 60, maxInstances: 5,
}, async (event) => {
  const change = event.data?.after;
  const requested = change?.data();
  if (!requested || !['REQUESTED', 'REVIEW_REQUESTED'].includes(requested.status)) return;

  const match = db.collection('matches').doc(event.params.matchId);
  const work = match.collection('summaries').doc('work');
  const generation = requested.status === 'REQUESTED';
  if (generation) {
    const accepted = await db.runTransaction(async (tx) => {
      const snapshot = await tx.get(work);
      if (snapshot.get('status') !== 'REQUESTED' || snapshot.get('requestId') !== requested.requestId) return false;
      tx.update(work, { status: 'GENERATING', updatedAt: FieldValue.serverTimestamp() });
      return true;
    });
    if (!accepted) return;
    try {
      const game = await match.get();
      const user = await db.collection('users').doc(requested.requestedBy).get();
      if (game.get('ownerUid') !== requested.requestedBy || game.get('phase') !== 'FINISHED' || user.get('isActive') !== true) {
        throw new Error('ACCESS');
      }
      const snapshot = await match.collection('events').get();
      const facts = matchFacts(snapshot.docs);
      const draft = await generateDraft(facts.promptData);
      await db.runTransaction(async (tx) => {
        const current = await tx.get(work);
        if (current.get('requestId') !== requested.requestId || current.get('status') !== 'GENERATING') return;
        tx.update(work, {
          status: 'DRAFT', draft, eventCount: facts.eventCount, fingerprint: facts.fingerprint,
          updatedAt: FieldValue.serverTimestamp(),
        });
      });
    } catch (error) {
      await db.runTransaction(async (tx) => {
        const current = await tx.get(work);
        if (current.get('requestId') === requested.requestId && current.get('status') === 'GENERATING') {
          tx.update(work, { status: 'ERROR', updatedAt: FieldValue.serverTimestamp() });
        }
      });
    }
    return;
  }

  await db.runTransaction(async (tx) => {
    const current = await tx.get(work);
    if (current.get('requestId') !== requested.requestId || current.get('status') !== 'REVIEW_REQUESTED') return;
    const game = await tx.get(match);
    const user = await tx.get(db.collection('users').doc(current.get('requestedBy')));
    const events = await tx.get(match.collection('events'));
    const facts = matchFacts(events.docs);
    const review = current.get('reviewText');
    const valid = game.get('ownerUid') === current.get('requestedBy') && game.get('phase') === 'FINISHED' &&
      user.get('isActive') === true && typeof review === 'string' && review.trim().length > 0;
    if (!valid || current.get('fingerprint') !== facts.fingerprint) {
      tx.update(work, { status: valid ? 'STALE' : 'ERROR', updatedAt: FieldValue.serverTimestamp() });
      return;
    }
    tx.set(work.parent.doc('published'), {
      text: review.trim(), publishedAt: FieldValue.serverTimestamp(),
    });
    tx.update(work, { status: 'PUBLISHED', updatedAt: FieldValue.serverTimestamp() });
  });
});

const { getMessaging } = require('firebase-admin/messaging');

function batches(values, size) {
  const result = [];
  for (let i = 0; i < values.length; i += size) result.push(values.slice(i, i + size));
  return result;
}

async function notifyUsers(uids, kind, eventId) {
  const cutoff = new Date(Date.now() - 35 * 24 * 60 * 60 * 1000);
  for (const group of batches([...uids], 20)) {
    const devices = await Promise.all(group.map(async (uid) => {
      const user = db.collection('users').doc(uid);
      if ((await user.get()).get('isActive') !== true) return [];
      const snapshot = await user.collection('pushDevices').where('updatedAt', '>=', cutoff).get();
      return snapshot.docs.map((item) => ({
        token: item.get('token'),
        data: { recipient: uid, kind, eventId },
        android: { priority: 'high', ttl: 4 * 60 * 60 * 1000 },
      }));
    }));
    for (const messages of batches(devices.flat(), 500)) {
      const result = await getMessaging(app).sendEach(messages);
      const transient = result.responses.some((item) =>
        ['messaging/server-unavailable', 'messaging/internal-error', 'messaging/unknown-error',
         'messaging/quota-exceeded'].includes(item.error?.code));
      if (transient) throw new Error('Temporary FCM send failure');
    }
  }
}

exports.notifyClubAnnouncement = onDocumentCreated({
  document: 'clubs/{clubId}/announcements/{announcementId}', database, region,
  timeoutSeconds: 120, retry: true, maxInstances: 5,
}, async (event) => {
  const sender = event.data?.get('authorUid');
  if (!sender) return;
  const memberships = await db.collection('clubAccess').where('clubId', '==', event.params.clubId).get();
  const recipients = new Set(memberships.docs.filter((doc) => doc.get('status') === 'APPROVED')
    .map((doc) => doc.get('uid')).filter((uid) => typeof uid === 'string' && uid && uid !== sender));
  await notifyUsers(recipients, 'ANNOUNCEMENT', event.id);
});

exports.notifyCallup = onDocumentCreated({
  document: 'callupReleases/{callupId}', database, region, timeoutSeconds: 120, retry: true, maxInstances: 5,
}, async (event) => {
  const teamId = event.data?.get('teamId');
  if (!teamId) return;
  const team = db.collection('sportsTeams').doc(teamId);
  const callupId = event.params.callupId;
  const [teamData, callup] = await Promise.all([team.get(), team.collection('convocations').doc(callupId).get()]);
  const club = teamData.get('clubId');
  const players = callup.get('players');
  if (!club || callup.get('status') !== 'PUBLISHED' || !Array.isArray(players)) return;

  const recipients = new Set();
  for (const group of batches([...new Set(players)], 20)) {
    const active = (await Promise.all(group.map(async (player) => {
      const ref = db.collection('clubPlayers').doc(player).collection('callupRefs').doc(callupId);
      return (await ref.get()).get('teamId') === teamId ? player : null;
    }))).filter(Boolean);
    if (active.length === 0) continue;
    const family = await db.collection('familyLinks').where('playerId', 'in', active).get();
    for (const link of family.docs) {
      if (link.get('status') === 'APPROVED' && link.get('clubId') === club) recipients.add(link.get('parentUid'));
    }
    await Promise.all(active.map(async (player) => {
      const identity = await db.collection('playerIdentities').doc(player).get();
      const uid = identity.get('accountUid');
      if (!uid || identity.get('status') !== 'LINKED' || identity.get('clubId') !== club) return;
      const account = await db.collection('clubAccess').doc(club + '_' + uid).get();
      if (account.get('status') === 'APPROVED' && account.get('role') === 'JUG') recipients.add(uid);
    }));
  }
  await notifyUsers(new Set([...recipients].filter((uid) => typeof uid === 'string' && uid)), 'CALLOUT', event.id);
});
