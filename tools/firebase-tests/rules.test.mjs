import { before, after, beforeEach, test } from 'node:test';
import { readFile } from 'node:fs/promises';
import { initializeTestEnvironment, assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { doc, collection, getDoc, getDocs, setDoc, updateDoc, deleteDoc, serverTimestamp, writeBatch, Bytes } from 'firebase/firestore';

let environment;
before(async () => {
  environment = await initializeTestEnvironment({
    projectId: 'demo-sportpro',
    firestore: { host: '127.0.0.1', port: 8085, rules: await readFile(new URL('../../firestore.rules', import.meta.url), 'utf8') },
  });
});
after(async () => { await environment?.cleanup(); });
beforeEach(async () => { await environment.clearFirestore(); });

function db(uid = 'alice', claims = {}) {
  return environment.authenticatedContext(uid, { email: uid + '@example.com', ...claims }).firestore();
}
function profile(uid = 'alice', role = 'JUG') {
  return { uid, email: uid + '@example.com', names: 'Ana', lastNames: 'Torres',
    selectedRole: role, birthDateMillis: role === 'JUG' || role === 'PAD' ? 946684800000 : null,
    isActive: true, createdAt: serverTimestamp(), updatedAt: serverTimestamp() };
}
const ref = (database, uid = 'alice') => doc(database, 'users', uid);

for (const role of ['ADM', 'DT', 'JUG', 'PAD']) {
  test('onboarding and own read: ' + role, async () => {
    const database = db();
    await assertSucceeds(setDoc(ref(database), profile('alice', role)));
    await assertSucceeds(getDoc(ref(database)));
  });
}

test('anonymous reads and writes denied', async () => {
  const database = environment.unauthenticatedContext().firestore();
  await assertFails(setDoc(ref(database), profile()));
  await assertFails(getDoc(ref(database)));
  await assertFails(getDocs(collection(database, 'users')));
});
test('another user cannot read private email/birth date', async () => {
  await setDoc(ref(db()), profile());
  await assertFails(getDoc(ref(db('bob'))));
  await assertFails(updateDoc(ref(db('bob')), { names: 'Changed' }));
  await assertFails(deleteDoc(ref(db('bob'))));
});
test('users cannot list profiles', async () => {
  await assertFails(getDocs(collection(db(), 'users')));
});
test('owner cannot change role or activation state', async () => {
  const database = db();
  await setDoc(ref(database), profile());
  await assertFails(updateDoc(ref(database), { selectedRole: 'ADM' }));
  await assertFails(updateDoc(ref(database), { isActive: false }));
  await assertFails(updateDoc(ref(database), { names: 'a'.repeat(5000) }));
  await assertFails(deleteDoc(ref(database)));
});
test('selecting ADM does not grant access to another academy or user', async () => {
  await setDoc(ref(db()), profile('alice', 'ADM'));
  await assertFails(getDoc(ref(db(), 'bob')));
  await assertFails(setDoc(doc(db(), 'academies', 'foreign'), { ownerUid: 'bob' }));
});

for (const [label, changes] of [
  ['foreign UID', { uid: 'bob' }],
  ['wrong email', { email: 'bob@example.com' }],
  ['invalid role', { selectedRole: 'ROOT' }],
  ['empty names', { names: '' }],
  ['oversized names', { names: 'a'.repeat(81) }],
  ['oversized surname', { lastNames: 'a'.repeat(81) }],
  ['extra privileges', { isAdmin: true }],
  ['future birth date', { birthDateMillis: 4102444800000 }],
  ['invalid birth date type', { birthDateMillis: '2000-01-01' }],
  ['missing required birth date', { birthDateMillis: null }],
  ['wrong bool type', { isActive: 'true' }],
  ['forged creation date', { createdAt: new Date(0) }],
  ['wrong timestamp type', { updatedAt: 123 }],
]) {
  test('invalid create denied: ' + label, async () => {
    await assertFails(setDoc(ref(db()), { ...profile(), ...changes }));
  });
}
test('missing required field denied', async () => {
  const data = profile();
  delete data.lastNames;
  await assertFails(setDoc(ref(db()), data));
});
test('cannot create a profile on another UID path', async () => {
  await assertFails(setDoc(ref(db(), 'bob'), profile('bob')));
});
test('imported account can bootstrap only using signed role for null birth date', async () => {
  const data = { ...profile(), birthDateMillis: null, lastNames: '' };
  await assertFails(setDoc(ref(db()), data));
  await assertSucceeds(setDoc(ref(db('alice', { role: 'JUG' })), data));
});
test('verified Auth email can synchronize without changing UID or role', async () => {
  await setDoc(ref(db()), profile());
  const verified = db('alice', { email: 'new@example.com', email_verified: true });
  await assertSucceeds(updateDoc(ref(verified), { email: 'new@example.com', updatedAt: serverTimestamp() }));
  const saved = (await getDoc(ref(verified))).data();
  if (saved.uid !== 'alice' || saved.selectedRole !== 'JUG') throw new Error('Identity changed');
});
test('unverified email, arbitrary email and unrelated profile edits stay denied', async () => {
  await setDoc(ref(db()), profile());
  const unverified = db('alice', { email: 'new@example.com', email_verified: false });
  await assertFails(updateDoc(ref(unverified), { email: 'new@example.com', updatedAt: serverTimestamp() }));
  const verified = db('alice', { email: 'new@example.com', email_verified: true });
  await assertFails(updateDoc(ref(verified), { email: 'attacker@example.com', updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(ref(verified), { email: 'new@example.com', selectedRole: 'ADM', updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(ref(verified), { email: 'new@example.com', uid: 'bob', updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(ref(verified), { email: 'new@example.com', isActive: false, updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(ref(verified), { email: 'new@example.com', updatedAt: new Date(0) }));
});
test('another verified user cannot synchronize someone else email', async () => {
  await setDoc(ref(db()), profile());
  await assertFails(updateDoc(ref(db('bob', { email_verified: true })), {
    email: 'bob@example.com', updatedAt: serverTimestamp(),
  }));
});
test('suspended profile cannot update email', async () => {
  await environment.withSecurityRulesDisabled(async context => {
    await setDoc(ref(context.firestore()), { ...profile(), isActive: false });
  });
  await assertFails(updateDoc(ref(db('alice', { email: 'new@example.com', email_verified: true })), {
    email: 'new@example.com', updatedAt: serverTimestamp(),
  }));
});
test('orphaned subcollections stay closed', async () => {
  await assertFails(setDoc(doc(db(), 'users/alice/privateContacts/emergency'), { phone: '123' }));
  await assertFails(getDoc(doc(db(), 'users/alice/privateContacts/emergency')));
});


async function seedClub(members) {
  await environment.withSecurityRulesDisabled(async context => {
    const store = context.firestore();
    await setDoc(doc(store, 'clubs/club-a'), { name: 'Club A' });
    for (const [uid, role] of Object.entries(members)) {
      await setDoc(ref(store, uid), profile(uid, role));
      if (uid !== 'outsider') {
        await setDoc(doc(store, 'clubAccess', 'club-a_' + uid), { role, status: 'APPROVED' });
      }
    }
    await setDoc(doc(store, 'sportsTeams/team-a'), { clubId: 'club-a', coachUid: 'coach' });
  });
}

test('team training is writable only by the assigned approved coach, with consecutive attendance revisions', async () => {
  await seedClub({ coach: 'DT', coach2: 'DT', admin: 'ADM', family: 'PAD' });
  const session = store => doc(store, 'sportsTeams/team-a/trainingSessions/session-a');
  const plan = {
    date: '2027-01-12', startTime: '16:00', venue: 'Cancha A', objective: 'Presión',
    exercises: [{ name: 'Rondo', durationMinutes: 15, intensity: 'Media', instructions: '' }],
    attendance: {}, attendanceVersion: 0, updatedAt: serverTimestamp(),
  };
  await assertFails(setDoc(session(db('coach2')), plan));
  await assertFails(setDoc(session(db('admin')), plan));
  await assertSucceeds(setDoc(session(db('coach')), plan));
  await assertSucceeds(getDoc(session(db('admin'))));
  await assertFails(getDoc(session(db('family'))));
  await assertFails(updateDoc(session(db('coach')), {
    attendanceVersion: 2, updatedAt: serverTimestamp(),
  }));
  await assertSucceeds(updateDoc(session(db('coach')), {
    attendance: { player: { name: 'Jugador', status: 'PRESENT', observation: '' } },
    attendanceVersion: 1, updatedAt: serverTimestamp(),
  }));
  await assertFails(updateDoc(session(db('coach')), {
    objective: 'Cambiado con asistencia', attendanceVersion: 2, updatedAt: serverTimestamp(),
  }));
});

test('announcements are club-scoped; public tryouts require a club administrator to publish', async () => {
  await seedClub({ coach: 'DT', admin: 'ADM', family: 'PAD', outsider: 'ADM' });
  const announcement = store => doc(store, 'clubs/club-a/announcements/notice-a');
  const notice = { title: 'Entrenamiento', body: 'Cambio de horario', urgent: true, createdAt: serverTimestamp() };
  await assertSucceeds(setDoc(announcement(db('coach')), { ...notice, authorUid: 'coach' }));
  await assertSucceeds(getDoc(announcement(db('family'))));
  await assertFails(getDoc(announcement(db('outsider'))));
  const tryout = store => doc(store, 'openTryouts/tryout-a');
  const listing = {
    clubId: 'club-a', clubName: 'Club A', category: 'Sub-15', position: 'Defensa', location: 'Lima',
    requirements: '', phone: '+51999999999', startsAt: new Date(Date.now() + 86400000),
    createdAt: serverTimestamp(),
  };
  await assertFails(setDoc(tryout(db('coach')), { ...listing, authorUid: 'coach' }));
  await assertSucceeds(setDoc(tryout(db('admin')), { ...listing, authorUid: 'admin' }));
  await assertSucceeds(getDoc(tryout(db('outsider'))));
});

test('community hides a post after three distinct, atomic reports', async () => {
  await seedClub({ author: 'DT', r1: 'PAD', r2: 'JUG', r3: 'DT', admin: 'ADM', outsider: 'JUG' });
  const post = store => doc(store, 'clubs/club-a/posts/post-a');
  await assertSucceeds(getDoc(post(db('author'))));
  await assertSucceeds(setDoc(post(db('author')), {
    authorUid: 'author', authorName: 'Ana Torres', text: 'Texto de prueba', createdAt: serverTimestamp(),
    visible: true, reportCount: 0, lastReportBy: '', reviewState: 'PENDING',
  }));
  await assertFails(getDoc(post(db('outsider'))));
  const report = (uid, count) => {
    const store = db(uid);
    const batch = writeBatch(store);
    batch.update(post(store), { reportCount: count, lastReportBy: uid, visible: count < 3, reviewState: 'PENDING' });
    batch.set(doc(store, 'clubs/club-a/posts/post-a/reports/' + uid), {
      authorUid: uid, reason: 'Prueba', createdAt: serverTimestamp(),
    });
    return batch.commit();
  };
  await assertFails(updateDoc(post(db('r1')), { reportCount: 1, lastReportBy: 'r1' }));
  await assertFails(report('author', 1));
  await assertSucceeds(report('r1', 1));
  await assertFails(report('r1', 2));
  await assertSucceeds(report('r2', 2));
  await assertSucceeds(report('r3', 3));
  await assertFails(getDoc(post(db('r1'))));
  await assertSucceeds(getDoc(post(db('admin'))));
  await assertSucceeds(updateDoc(post(db('admin')), {
    reviewState: 'DISMISSED', visible: true, reviewedBy: 'admin', reviewedAt: serverTimestamp(),
  }));
  await assertSucceeds(getDoc(post(db('r1'))));
});

test('monthly fees are editable only by club administration and readable by the approved family', async () => {
  await seedClub({ admin: 'ADM', family: 'PAD', outsider: 'PAD' });
  await environment.withSecurityRulesDisabled(async context => {
    const store = context.firestore();
    await setDoc(doc(store, 'clubPlayers/player-a'), { clubId: 'club-a' });
    await setDoc(doc(store, 'familyLinks/player-a_family'), { status: 'APPROVED' });
  });
  const fee = store => doc(store, 'clubPlayers/player-a/fees/2027_01');
  const entry = {
    year: '2027', month: '01', amountCents: 15000, status: 'PENDING',
    updatedAt: serverTimestamp(), updatedBy: 'admin',
  };
  await assertFails(setDoc(fee(db('admin')), { ...entry, month: '02' }));
  await assertFails(setDoc(fee(db('admin')), { ...entry, amountCents: -1 }));
  await assertSucceeds(setDoc(fee(db('admin')), entry));
  await assertSucceeds(getDoc(fee(db('family'))));
  await assertFails(getDoc(fee(db('outsider'))));
  await assertFails(updateDoc(fee(db('family')), { status: 'PAID' }));
});

test('a player identity is accepted only by the approved account and revocation removes access', async () => {
  await seedClub({ admin: 'ADM', player: 'JUG', other: 'JUG' });
  const identity = store => doc(store, 'playerIdentities/player-a');
  const ficha = store => doc(store, 'clubPlayers/player-a');
  await environment.withSecurityRulesDisabled(async context => {
    const store = context.firestore();
    await setDoc(ficha(store), { clubId: 'club-a', name: 'Jugador de prueba', category: 'Sub-15' });
    await updateDoc(doc(store, 'clubAccess/club-a_player'), { uid: 'player' });
  });
  const offer = { clubId: 'club-a', playerName: 'Jugador de prueba', category: 'Sub-15',
    accountUid: 'player', status: 'OFFERED', updatedAt: serverTimestamp(), updatedBy: 'admin' };
  await assertFails(setDoc(identity(db('other')), offer));
  await assertSucceeds(setDoc(identity(db('admin')), offer));
  await assertFails(getDoc(ficha(db('player'))));
  await assertFails(updateDoc(identity(db('other')), { status: 'LINKED', updatedAt: serverTimestamp(), updatedBy: 'other' }));
  await assertSucceeds(updateDoc(identity(db('player')), { status: 'LINKED', updatedAt: serverTimestamp(), updatedBy: 'player' }));
  await assertSucceeds(getDoc(ficha(db('player'))));
  await assertSucceeds(updateDoc(identity(db('admin')), { status: 'REVOKED', updatedAt: serverTimestamp(), updatedBy: 'admin' }));
  await assertFails(getDoc(ficha(db('player'))));
});

test('a callup remains private until published and only the linked family can reply', async () => {
  await seedClub({ coach: 'DT', family: 'PAD', other: 'PAD' });
  const callup = store => doc(store, 'sportsTeams/team-a/convocations/callup-a');
  const pointer = store => doc(store, 'clubPlayers/player-a/callupRefs/callup-a');
  const record = store => doc(store, 'clubPlayers/player-a/callupRefs/callup-a/details/current');
  const release = store => doc(store, 'callupReleases/callup-a');
  await environment.withSecurityRulesDisabled(async context => {
    const store = context.firestore();
    await setDoc(doc(store, 'clubPlayers/player-a'), { clubId: 'club-a' });
    await setDoc(doc(store, 'familyLinks/player-a_family'), { status: 'APPROVED' });
    await setDoc(doc(store, 'sportsTeams/team-a/roster/player-a'), { active: true });
  });
  const logistics = { opponent: 'Club B', date: '2027-01-12', time: '16:00', venue: 'Cancha A' };
  const coach = db('coach');
  await assertSucceeds(setDoc(callup(coach), { ...logistics, players: ['player-a'], status: 'DRAFT', createdAt: serverTimestamp() }));
  const stage = writeBatch(coach);
  stage.set(pointer(coach), { teamId: 'team-a' });
  stage.set(record(coach), { ...logistics, response: 'PENDING' });
  await assertSucceeds(stage.commit());
  await assertFails(getDoc(record(db('family'))));
  await assertFails(updateDoc(callup(coach), { status: 'PUBLISHED' }));
  const publish = writeBatch(coach);
  publish.update(callup(coach), { status: 'PUBLISHED' });
  publish.set(release(coach), { teamId: 'team-a', publishedAt: serverTimestamp() });
  await assertSucceeds(publish.commit());
  await assertFails(getDoc(record(db('other'))));
  await assertSucceeds(getDoc(record(db('family'))));
  await assertSucceeds(updateDoc(record(db('family')), {
    response: 'CONFIRMED', reason: '', respondedAt: serverTimestamp(), respondedBy: 'family',
  }));
  await assertFails(updateDoc(record(db('family')), { venue: 'Otra cancha' }));
  await assertSucceeds(getDoc(record(coach)));
});

test('a lineup can be published only by the assigned coach using eleven distinct callup players', async () => {
  await seedClub({ coach: 'DT', other: 'DT', admin: 'ADM' });
  const roster = Array.from({ length: 13 }, (_, index) => 'player-' + index);
  const lineup = store => doc(store, 'sportsTeams/team-a/convocations/callup-a/lineups/current');
  await environment.withSecurityRulesDisabled(async context => {
    await setDoc(doc(context.firestore(), 'sportsTeams/team-a/convocations/callup-a'), {
      status: 'PUBLISHED', players: roster,
    });
  });
  const starters = roster.slice(0, 11);
  const record = {
    formation: '4-3-3', starters, substitutes: roster.slice(11), captain: starters[0],
    squad: roster.map((_, index) => 'Jugador ' + index), status: 'PUBLISHED', updatedAt: serverTimestamp(),
  };
  await assertFails(setDoc(lineup(db('other')), record));
  await assertFails(setDoc(lineup(db('coach')), { ...record, starters: starters.slice(0, 10) }));
  await assertFails(setDoc(lineup(db('coach')), { ...record, substitutes: [starters[0], roster[11]] }));
  await assertSucceeds(setDoc(lineup(db('coach')), record));
  await assertSucceeds(getDoc(lineup(db('admin'))));
  await assertFails(updateDoc(lineup(db('coach')), { captain: starters[1], updatedAt: serverTimestamp() }));
});

test('community photos require an atomic post and stay visible only to eligible club members', async () => {
  await seedClub({ author: 'DT', reader: 'JUG', outsider: 'JUG', admin: 'ADM' });
  const post = store => doc(store, 'clubs/club-a/posts/img-post');
  const photo = store => doc(store, 'clubs/club-a/posts/img-post/media/photo');
  const metadata = {
    authorUid: 'author', authorName: 'Ana Torres', text: '', createdAt: serverTimestamp(),
    visible: true, reportCount: 0, lastReportBy: '', reviewState: 'PENDING', hasPhoto: true,
  };
  const image = { bytes: Bytes.fromUint8Array(Uint8Array.from([255, 216, 255])) };
  const author = db('author');
  await assertFails(setDoc(post(author), metadata));
  await assertFails(setDoc(photo(author), image));
  const publish = writeBatch(author);
  publish.set(post(author), metadata);
  publish.set(photo(author), image);
  await assertSucceeds(publish.commit());
  await assertSucceeds(getDoc(photo(db('reader'))));
  await assertFails(getDoc(photo(db('outsider'))));
  await environment.withSecurityRulesDisabled(async context => {
    await updateDoc(post(context.firestore()), { visible: false });
  });
  await assertFails(getDoc(photo(db('reader'))));
  await assertSucceeds(getDoc(photo(db('admin'))));
});

test('only a finished match owner can request a draft and clients cannot write the published summary', async () => {
  await seedClub({ coach: 'DT', reader: 'JUG' });
  await environment.withSecurityRulesDisabled(async context => {
    await setDoc(doc(context.firestore(), 'matches/game'), {
      ownerUid: 'coach', viewerUids: ['coach', 'reader'], operatorUids: ['coach'], phase: 'FINISHED',
    });
  });
  const work = store => doc(store, 'matches/game/summaries/work');
  const published = store => doc(store, 'matches/game/summaries/published');
  const owner = db('coach', { app_role: 'DT' });
  const request = {
    status: 'REQUESTED', requestedBy: 'coach', updatedAt: serverTimestamp(),
    requestId: '0e63d9e8-548e-4c1f-ab7e-ef38c2cc1502',
  };
  await assertFails(setDoc(work(db('reader')), { ...request, requestedBy: 'reader' }));
  await assertSucceeds(setDoc(work(owner), request));
  await assertFails(getDoc(work(db('reader'))));
  await assertFails(setDoc(published(owner), { text: 'Intento de publicar desde el cliente' }));
  await environment.withSecurityRulesDisabled(async context => {
    await updateDoc(work(context.firestore()), { status: 'DRAFT', draft: 'Ganó el local.' });
  });
  await assertSucceeds(updateDoc(work(owner), {
    status: 'REVIEW_REQUESTED', reviewText: 'Ganó el local.', updatedAt: serverTimestamp(),
  }));
});
