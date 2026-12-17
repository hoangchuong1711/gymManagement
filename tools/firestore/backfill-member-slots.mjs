// One-time, additive migration. Dry-run by default; never changes bookings or balances.
// FIREBASE_CLI_DIR must point to an installed firebase-tools package with an existing login.
// node tools/firestore/backfill-member-slots.mjs [--apply]
import { createRequire } from 'node:module';
import { resolve } from 'node:path';

const project = 'gymmanagerment-57a90';
const apply = process.argv.includes('--apply');
if (!process.env.FIREBASE_CLI_DIR) throw new Error('Set FIREBASE_CLI_DIR to the firebase-tools package.');
const require = createRequire(resolve(process.env.FIREBASE_CLI_DIR, 'package.json'));
const auth = require('./lib/auth.js');
const account = auth.getProjectDefaultAccount(process.cwd());
if (!account) throw new Error('Sign in with firebase login first.');
const token = await auth.getAccessToken(account.tokens.refresh_token,
    ['https://www.googleapis.com/auth/cloud-platform', 'https://www.googleapis.com/auth/firebase']);
const root = `projects/${project}/databases/(default)/documents`;
const endpoint = `https://firestore.googleapis.com/v1/${root}`;
async function request(path, body) {
    const response = await fetch(endpoint + path, {
        method: body ? 'POST' : 'GET',
        headers: { Authorization: `Bearer ${token.access_token}`, 'Content-Type': 'application/json' },
        ...(body ? { body: JSON.stringify(body) } : {})
    });
    if (response.status === 404) return null;
    const result = await response.json();
    if (!response.ok) throw new Error(`Firestore ${response.status}: ${result.error?.status}`);
    return result;
}
const rows = await request(':runQuery', { structuredQuery: {
    from: [{ collectionId: 'ptBookings' }], where: { fieldFilter: {
        field: { fieldPath: 'status' }, op: 'EQUAL', value: { stringValue: 'BOOKED' }
    } }
} });
const locks = new Map();
const writes = [];
let checked = 0, alreadyPresent = 0;
for (const { document: booking } of rows) {
    if (!booking) continue;
    const f = booking.fields;
    if (Date.parse(f.endsAt?.timestampValue) <= Date.now()) continue;
    const start = Date.parse(f.startsAt?.timestampValue);
    const uid = f.memberId?.stringValue;
    const group = f.slotGroup?.stringValue;
    if (!Number.isFinite(start) || !uid || !['07', '10', '13', '17', '20'].includes(group)) {
        throw new Error('An active legacy booking has invalid fields. Migration stopped without writes.');
    }
    const id = booking.name.split('/').pop();
    const day = Math.floor(start / 86400000) * 86400000;
    const path = `/ptMemberSlots/${uid}/slots/${day}_${group}`;
    if (locks.has(path)) throw new Error('Existing bookings overlap for one member. Migration stopped without writes.');
    locks.set(path, id);
    const slotId = f.slotId?.stringValue || id;
    const slot = await request(`/ptSlots/${slotId}`);
    if (slot?.fields?.bookingId?.stringValue !== id) {
        throw new Error('An active booking is missing its trainer lock. Migration stopped without writes.');
    }
    const existing = await request(path);
    if (existing) {
        if (existing.fields.bookingId?.stringValue !== id) throw new Error('Conflicting member lock. No writes made.');
        alreadyPresent++;
    } else {
        writes.push({ verify: booking.name, currentDocument: { updateTime: booking.updateTime } });
        writes.push({ update: { name: root + path, fields: {
            bookingId: { stringValue: id }, startsAt: f.startsAt
        } }, currentDocument: { exists: false } });
    }
    checked++;
}
const marker = await request('/migrations/ptMemberSlotsV2');
if (!marker) writes.push({ update: { name: `${root}/migrations/ptMemberSlotsV2`, fields: {
    ready: { booleanValue: true }
} }, currentDocument: { exists: false } });
else if (marker.fields.ready?.booleanValue !== true) throw new Error('Unexpected migration marker; inspect before continuing.');
if (writes.length > 450) throw new Error('Migration exceeds single-commit safety limit. No writes made.');
console.log(JSON.stringify({ project, mode: apply ? 'apply' : 'dry-run',
    activeBookings: checked, existingLocks: alreadyPresent, newLocks: checked - alreadyPresent }));
if (apply && writes.length) {
    await request(':commit', { writes });
    console.log('Member locks and migration marker committed atomically. No bookings or balances changed.');
}
