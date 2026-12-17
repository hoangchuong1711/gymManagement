// Run only against a disposable local Firestore emulator started with firestore.rules.
// node tools/firestore/pt-booking.test.mjs
import assert from 'node:assert/strict';
import { randomBytes } from 'node:crypto';

const project = 'demo-gym-pt-fixes';
const root = `projects/${project}/databases/(default)/documents`;
const endpoint = `http://127.0.0.1:8085/v1/${root}`;
const run = randomBytes(4).toString('hex');
const member = `member_${run}`, other = `other_${run}`;
const trainer = `trainer_${run}`, secondTrainer = `second_${run}`;
let passed = 0;
const value = x => x instanceof Date ? { timestampValue: x.toISOString() }
    : typeof x === 'number' ? { integerValue: String(x) }
    : typeof x === 'boolean' ? { booleanValue: x } : { stringValue: x };
const write = (path, fields) => ({ update: { name: `${root}/${path}`,
    fields: Object.fromEntries(Object.entries(fields).map(([k, v]) => [k, value(v)])) } });
const remove = path => ({ delete: `${root}/${path}` });
function auth(uid) {
    if (uid === 'owner') return 'owner';
    const now = Math.floor(Date.now() / 1000);
    const encode = x => Buffer.from(JSON.stringify(x)).toString('base64url');
    return `${encode({ alg: 'none', typ: 'JWT' })}.${encode({
        iss: `https://securetoken.google.com/${project}`, aud: project,
        sub: uid, user_id: uid, iat: now, exp: now + 3600,
        firebase: { sign_in_provider: 'custom' }
    })}.`;
}
async function commit(uid, writes) {
    const response = await fetch(`${endpoint}:commit`, { method: 'POST',
        headers: { Authorization: `Bearer ${auth(uid)}`, 'Content-Type': 'application/json' },
        body: JSON.stringify({ writes }) });
    return { ok: response.ok, body: await response.json() };
}
async function expect(label, success, uid, writes) {
    const result = await commit(uid, writes);
    assert.equal(result.ok, success, `${label}: ${JSON.stringify(result.body)}`);
    if (!success) assert.equal(result.body.error.status, 'PERMISSION_DENIED', label);
    console.log(`PASS ${++passed}: ${label}`);
}
async function get(path, uid = 'owner') {
    const response = await fetch(`${endpoint}/${path}`, {
        headers: { Authorization: `Bearer ${auth(uid)}` }
    });
    return { ok: response.ok, body: await response.json() };
}
const start = new Date();
start.setUTCDate(start.getUTCDate() + 4);
start.setUTCHours(3, 0, 0, 0); // 10:00 in Vietnam, safely outside cancellation cutoff.
const day = Date.UTC(start.getUTCFullYear(), start.getUTCMonth(), start.getUTCDate());
const key = `${day}_10`;
const entitlement = uid => `ent_${uid}`;
const memberPath = uid => `ptMemberSlots/${uid}/slots/${key}`;
const baseEntitlement = uid => ({ memberId: uid, purchaseId: entitlement(uid),
    totalSessions: 8, usedSessions: 0, reservedSessions: 0 });
const bookingId = () => randomBytes(10).toString('hex');
function reserve(uid, pt, id, used = 1) {
    const slotId = `${pt}_${key}`;
    return [write(`ptBookings/${id}`, { memberId: uid, trainerId: pt,
        trainerName: pt, entitlementId: entitlement(uid), slotGroup: '10',
        startsAt: start, endsAt: new Date(start.getTime() + 90 * 60000),
        status: 'BOOKED', sessionCharged: true, slotId }),
    write(`ptSlots/${slotId}`, { trainerId: pt, slotGroup: '10', bookingId: id, startsAt: start }),
    write(memberPath(uid), { bookingId: id, startsAt: start }),
    write(`ptEntitlements/${entitlement(uid)}`, { ...baseEntitlement(uid), usedSessions: used, lastBookingId: id })];
}
function cancel(uid, pt, id, used = 0) {
    const booking = reserve(uid, pt, id)[0];
    booking.update.fields.status = value('CANCELLED');
    return [booking, remove(`ptSlots/${pt}_${key}`), remove(memberPath(uid)),
        write(`ptEntitlements/${entitlement(uid)}`, { ...baseEntitlement(uid), usedSessions: used, lastBookingId: id })];
}

await expect('seed isolated emulator fixtures', true, 'owner', [
    write('migrations/ptMemberSlotsV2', { ready: true }),
    ...[member, other].flatMap(uid => [write(`users/${uid}`, { role: 'MEMBER', locked: false }),
        write(`ptEntitlements/${entitlement(uid)}`, baseEntitlement(uid))]),
    ...[trainer, secondTrainer].map(id => write(`trainers/${id}`, { name: id, active: true }))
]);
const first = bookingId();
await expect('book charges once and creates both locks', true, member, reserve(member, trainer, first));
assert.equal((await get(`ptEntitlements/${entitlement(member)}`)).body.fields.usedSessions.integerValue, '1');
await expect('cannot book same member/time with another PT', false, member, reserve(member, secondTrainer, bookingId(), 2));
await expect('cannot steal occupied trainer/time', false, other, reserve(other, trainer, bookingId()));
await expect('cannot cancel another member booking', false, other, cancel(member, trainer, first));
await expect('cannot release lock without cancellation/refund', false, member, [remove(memberPath(member))]);
await expect('cannot charge without reservation', false, member, [reserve(member, secondTrainer, bookingId(), 2)[3]]);
const missingLock = reserve(other, secondTrainer, bookingId());
await expect('cannot omit member lock', false, other, missingLock.filter((_, i) => i !== 2));
const badFields = reserve(other, secondTrainer, bookingId());
badFields[0].update.fields.memberId = value(member);
await expect('cannot assign booking to another member', false, other, badFields);
await expect('cancel refunds and releases both locks', true, member, cancel(member, trainer, first));
assert.equal((await get(`ptEntitlements/${entitlement(member)}`)).body.fields.usedSessions.integerValue, '0');
await expect('cannot refund twice', false, member, cancel(member, trainer, first, -1));
const replacement = bookingId();
await expect('rebook cancelled slot with new history', true, other, reserve(other, trainer, replacement));
assert.equal((await get(`ptBookings/${first}`)).body.fields.status.stringValue, 'CANCELLED');
await expect('original member can now use another trainer', true, member, reserve(member, secondTrainer, bookingId()));
assert.equal((await get(memberPath(member), other)).ok, false, 'private member lock must not leak');
console.log(`PASS ${++passed}: member lock is private`);

// Legacy reservations keep their original history ID and charged/reserved accounting.
const legacyMember = `legacy_${run}`, legacyTrainer = `legacyTrainer_${run}`;
const legacyId = `${legacyTrainer}_${key}`;
const legacy = reserve(legacyMember, legacyTrainer, legacyId);
delete legacy[0].update.fields.slotId;
delete legacy[0].update.fields.sessionCharged;
legacy[3] = write(`ptEntitlements/${entitlement(legacyMember)}`, {
    ...baseEntitlement(legacyMember), reservedSessions: 1 });
await expect('seed migrated legacy reservation', true, 'owner', [
    write(`users/${legacyMember}`, { role: 'MEMBER', locked: false }), ...legacy]);
const legacyCancel = cancel(legacyMember, legacyTrainer, legacyId);
delete legacyCancel[0].update.fields.slotId;
delete legacyCancel[0].update.fields.sessionCharged;
await expect('cancel legacy reservation refunds reserved session', true, legacyMember, legacyCancel);

// Two concurrent commits competing for the same slot must not both succeed.
const raceTrainer = `race_${run}`;
await expect('seed concurrent test', true, 'owner', [
    write(`trainers/${raceTrainer}`, { name: raceTrainer, active: true }),
    ...[member, other].map(uid => remove(memberPath(uid)))
]);
const race = await Promise.all([commit(member, reserve(member, raceTrainer, bookingId(), 2)),
    commit(other, reserve(other, raceTrainer, bookingId(), 2))]);
assert.equal(race.filter(r => r.ok).length, 1, JSON.stringify(race));
console.log(`PASS ${++passed}: concurrent trainer booking allows exactly one winner`);

const raceMember = `raceMember_${run}`;
const racePtA = `raceA_${run}`, racePtB = `raceB_${run}`;
const secondEntitlement = `secondEnt_${run}`;
await expect('seed member concurrency test', true, 'owner', [
    write(`users/${raceMember}`, { role: 'MEMBER', locked: false }),
    write(`ptEntitlements/${entitlement(raceMember)}`, baseEntitlement(raceMember)),
    write(`ptEntitlements/${secondEntitlement}`, {
        ...baseEntitlement(raceMember), purchaseId: secondEntitlement }),
    ...[racePtA, racePtB].map(id => write(`trainers/${id}`, { name: id, active: true }))
]);
const separateEntitlement = reserve(raceMember, racePtB, bookingId());
separateEntitlement[0].update.fields.entitlementId = value(secondEntitlement);
separateEntitlement[3].update.name = `${root}/ptEntitlements/${secondEntitlement}`;
separateEntitlement[3].update.fields.purchaseId = value(secondEntitlement);
const memberRace = await Promise.all([
    commit(raceMember, reserve(raceMember, racePtA, bookingId())),
    commit(raceMember, separateEntitlement)
]);
assert.equal(memberRace.filter(r => r.ok).length, 1, JSON.stringify(memberRace));
console.log(`PASS ${++passed}: concurrent different trainers allow one member booking only`);

const invalidMember = `invalid_${run}`, invalidPt = `invalidPt_${run}`;
await expect('seed validation test', true, 'owner', [
    write(`users/${invalidMember}`, { role: 'MEMBER', locked: false }),
    write(`ptEntitlements/${entitlement(invalidMember)}`, baseEntitlement(invalidMember)),
    write(`trainers/${invalidPt}`, { name: invalidPt, active: true })
]);
const missingTrainerLock = reserve(invalidMember, invalidPt, bookingId());
await expect('cannot omit trainer lock', false, invalidMember, missingTrainerLock.filter((_, i) => i !== 1));
const invalidType = reserve(invalidMember, invalidPt, bookingId());
invalidType[0].update.fields.startsAt = value('invalid time');
await expect('invalid timestamp rejected', false, invalidMember, invalidType);
const extraField = reserve(invalidMember, invalidPt, bookingId());
extraField[0].update.fields.admin = value(true);
await expect('unexpected booking fields rejected', false, invalidMember, extraField);
const noCharge = reserve(invalidMember, invalidPt, bookingId());
await expect('cannot book without charging entitlement', false, invalidMember, noCharge.slice(0, 3));
await expect('disable migration marker in emulator', true, 'owner', [remove('migrations/ptMemberSlotsV2')]);
await expect('new reservations blocked until old locks migrated', false, invalidMember,
    reserve(invalidMember, invalidPt, bookingId()));
await expect('restore migration marker', true, 'owner', [write('migrations/ptMemberSlotsV2', { ready: true })]);

const finalId = bookingId();
await expect('create immutable booking', true, invalidMember, reserve(invalidMember, invalidPt, finalId));
const altered = reserve(invalidMember, invalidPt, finalId)[0];
altered.update.fields.trainerId = value(trainer);
await expect('cannot change trainer after booking', false, invalidMember, [altered]);
const late = reserve(invalidMember, invalidPt, finalId);
const lateStart = new Date(Date.now() + 60 * 60000);
const lateKey = `${Math.floor(lateStart.getTime() / 86400000) * 86400000}_10`;
late[0].update.fields.startsAt = value(lateStart);
late[0].update.fields.endsAt = value(new Date(lateStart.getTime() + 90 * 60000));
late[0].update.fields.slotId = value(`${invalidPt}_${lateKey}`);
late[1].update.name = `${root}/ptSlots/${invalidPt}_${lateKey}`;
late[1].update.fields.startsAt = value(lateStart);
late[2].update.name = `${root}/ptMemberSlots/${invalidMember}/slots/${lateKey}`;
late[2].update.fields.startsAt = value(lateStart);
await expect('seed cancellation cutoff fixture', true, 'owner', late);
late[0].update.fields.status = value('CANCELLED');
const lateCancel = [late[0], { delete: late[1].update.name }, { delete: late[2].update.name },
    cancel(invalidMember, invalidPt, finalId)[3]];
await expect('cannot cancel within 24 hours', false, invalidMember, lateCancel);
console.log(`${passed} checks passed; all data remained in demo emulator.`);
