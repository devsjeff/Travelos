import { test } from 'node:test';
import assert from 'node:assert/strict';
import worker, { estimateTotal } from '../src/worker.js';
import { d1, r2 } from './shim.mjs';

const env = { DB: d1(), PHOTOS: r2(), AUTH_SECRET: 'test-secret-'.repeat(4), OWNER_SETUP_CODE: 'test-owner-code-123' };

async function call(method, path, { token, body, raw, headers = {} } = {}) {
  const res = await worker.fetch(new Request('http://api.test' + path, {
    method,
    headers: { ...(token ? { Authorization: 'Bearer ' + token } : {}), ...headers },
    body: raw ?? (body ? JSON.stringify(body) : undefined),
  }), env);
  const type = res.headers.get('Content-Type') || '';
  return { status: res.status, data: type.includes('json') ? await res.json() : await res.arrayBuffer() };
}

const signUp = async (email, role) => (await call('POST', '/auth/register', {
  body: { email, password: 'password-123', name: 'Test ' + role, phone: '9000000000', role },
})).data;

const future = new Date(Date.now() + 10 * 86_400_000).toISOString().slice(0, 10);
const later = new Date(Date.now() + 13 * 86_400_000).toISOString().slice(0, 10);
const hotel = {
  type: 'hotel', title: 'Test Haveli', city: 'Jaipur', state: 'Rajasthan', description: 'A test hotel', price: 2000,
  unit: 'night', phone: '9000000001', tags: ['WiFi'], details: { Rooms: 'Deluxe' }, photos: ['asset:hotel.jpg'],
};

let partner, traveller, owner, stranger, listing, booking;

test('sign up, sign in, and the owner role cannot be self-chosen', async () => {
  partner = await signUp('partner@example.com', 'partner');
  traveller = await signUp('guest@example.com', 'traveller');
  stranger = await signUp('other@example.com', 'partner');
  const sneaky = await signUp('sneaky@example.com', 'owner');
  assert.equal(sneaky.user.role, 'traveller');
  assert.equal(partner.user.role, 'partner');
  assert.equal((await call('POST', '/auth/register', { body: { email: 'guest@example.com', password: 'password-123', name: 'Again' } })).status, 409);
  assert.equal((await call('POST', '/auth/login', { body: { email: 'guest@example.com', password: 'wrong-password' } })).status, 401);
  assert.equal((await call('POST', '/auth/login', { body: { email: 'guest@example.com', password: 'password-123' } })).status, 200);
  assert.equal((await call('GET', '/me', { token: traveller.token + 'x' })).status, 401);
});

test('a traveller can become a partner with a phone number', async () => {
  const guest = await signUp('upgrade@example.com', 'traveller');
  assert.equal((await call('POST', '/me/partner', { token: guest.token, body: { phone: 'x' } })).status, 400);
  const done = await call('POST', '/me/partner', { token: guest.token, body: { phone: '+91 90000 00002' } });
  assert.equal(done.data.user.role, 'partner');
});

test('owner needs the setup code', async () => {
  owner = await signUp('owner@example.com', 'traveller');
  assert.equal((await call('POST', '/auth/claim-owner', { token: owner.token, body: { code: 'guess' } })).status, 403);
  const ok = await call('POST', '/auth/claim-owner', { token: owner.token, body: { code: env.OWNER_SETUP_CODE } });
  assert.equal(ok.data.user.role, 'owner');
});

test('a partner listing is hidden until the owner approves it', async () => {
  assert.equal((await call('POST', '/partner/listings', { token: traveller.token, body: hotel })).status, 403);
  const created = await call('POST', '/partner/listings', { token: partner.token, body: hotel });
  assert.equal(created.status, 200);
  listing = created.data;
  assert.equal(listing.status, 'pending');
  assert.equal((await call('GET', '/catalog')).data.listings.length, 0);
  assert.equal((await call('GET', '/admin/listings', { token: partner.token })).status, 403);
  await call('PUT', `/admin/listings/${listing.id}/status`, { token: owner.token, body: { status: 'approved' } });
  assert.equal((await call('GET', '/catalog')).data.listings.length, 1);
});

test('only the listing owner can edit it; price stays live, name change goes back to review', async () => {
  assert.equal((await call('PUT', `/partner/listings/${listing.id}`, { token: stranger.token, body: hotel })).status, 404);
  const price = await call('PUT', `/partner/listings/${listing.id}`, { token: partner.token, body: { ...hotel, price: 2500 } });
  assert.equal(price.data.status, 'approved');
  const renamed = await call('PUT', `/partner/listings/${listing.id}`, { token: partner.token, body: { ...hotel, price: 2500, title: 'New Name' } });
  assert.equal(renamed.data.status, 'pending');
  await call('PUT', `/admin/listings/${listing.id}/status`, { token: owner.token, body: { status: 'approved' } });
});

test('bad input is rejected', async () => {
  for (const bad of [{ price: -1 }, { photos: ['javascript:alert(1)'] }, { phone: 'abc' }, { type: 'bank' }, { title: '' }]) {
    const res = await call('POST', '/partner/listings', { token: partner.token, body: { ...hotel, ...bad } });
    assert.equal(res.status, 400, JSON.stringify(bad));
  }
});

test('booking: server computes the estimate, contact details stay private, status rules hold', async () => {
  const request = { listingId: listing.id, date: future, endDate: later, guests: 2, units: 2, contactName: 'John Doe', contactPhone: '+1 555 010 0199', total: 1 };
  assert.equal((await call('POST', '/bookings', { token: traveller.token, body: { ...request, date: '2020-01-01' } })).status, 400);
  const res = await call('POST', '/bookings', { token: traveller.token, body: request });
  assert.equal(res.status, 200);
  booking = res.data;
  assert.equal(booking.total, 2500 * 3 * 2);
  assert.equal((await call('GET', '/bookings', { token: traveller.token })).data.bookings.length, 1);
  assert.equal((await call('GET', '/bookings?as=partner', { token: partner.token })).data.bookings.length, 1);
  assert.equal((await call('GET', '/bookings?as=partner', { token: stranger.token })).data.bookings.length, 0);
  assert.equal((await call('GET', '/bookings?as=owner', { token: partner.token })).status, 403);
  const path = `/bookings/${booking.id}/status`;
  assert.equal((await call('PUT', path, { token: stranger.token, body: { status: 'confirmed' } })).status, 404);
  assert.equal((await call('PUT', path, { token: traveller.token, body: { status: 'confirmed' } })).status, 409);
  assert.equal((await call('PUT', path, { token: partner.token, body: { status: 'confirmed', note: 'See you' } })).data.status, 'confirmed');
  assert.equal((await call('PUT', path, { token: traveller.token, body: { status: 'cancelled' } })).data.status, 'cancelled');
});

test('photos go to R2 and come back; non-images are refused', async () => {
  const jpg = new Uint8Array([0xff, 0xd8, 0xff, 0xe0, 1, 2, 3, 4, 5, 6, 7, 8]);
  assert.equal((await call('POST', '/photos', { token: traveller.token, raw: jpg })).status, 403);
  assert.equal((await call('POST', '/photos', { token: partner.token, raw: new TextEncoder().encode('<script>alert(1)</script>') })).status, 415);
  const up = await call('POST', '/photos', { token: partner.token, raw: jpg });
  assert.equal(up.status, 200);
  const down = await call('GET', up.data.url);
  assert.deepEqual(new Uint8Array(down.data), jpg);
});

test('owner can edit places and settings, and sees the change log', async () => {
  const place = { name: 'Test Place', state: 'Goa', type: 'beach', highlights: ['Sand'], photo: 'asset:beach.jpg' };
  assert.equal((await call('PUT', '/admin/places/test-place', { token: partner.token, body: place })).status, 403);
  assert.equal((await call('PUT', '/admin/places/test-place', { token: owner.token, body: place })).status, 200);
  assert.equal((await call('PUT', '/admin/config', { token: owner.token, body: { paymentLink: 'https://evil.example/pay' } })).status, 400);
  await call('PUT', '/admin/config', { token: owner.token, body: { usdRate: '85', whatsapp: '910000000000' } });
  const cat = (await call('GET', '/catalog')).data;
  assert.equal(cat.places[0].id, 'test-place');
  assert.equal(cat.config.usdRate, '85');
  assert.ok((await call('GET', '/admin/log', { token: owner.token })).data.entries.length > 3);
});

test('deleting a partner account removes listings and signs the user out', async () => {
  assert.equal((await call('DELETE', '/me', { token: partner.token })).status, 200);
  assert.equal((await call('GET', '/me', { token: partner.token })).status, 401);
  assert.equal((await call('GET', '/catalog')).data.listings.length, 0);
});

test('live AI says it is off when no key is set', async () => {
  assert.equal((await call('POST', '/ai', { body: { messages: [{ role: 'user', content: 'hi' }] } })).status, 503);
});

test('price estimate by unit', () => {
  assert.equal(estimateTotal(100, 'person', '2027-01-01', '', 3, 1), 300);
  assert.equal(estimateTotal(100, 'night', '2027-01-01', '2027-01-01', 2, 1), 100);
  assert.equal(estimateTotal(100, 'day', '2027-01-01', '2027-01-03', 2, 1), 300);
  assert.equal(estimateTotal(100, 'trip', '2027-01-01', '', 4, 2), 200);
  assert.equal(estimateTotal(14, 'km', '2027-01-01', '', 4, 1), 0);
  assert.equal(estimateTotal(0, 'person', '2027-01-01', '', 4, 1), 0);
});
