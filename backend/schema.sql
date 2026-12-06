-- Travel OS India: Cloudflare D1 schema. Apply with: npm run db:init (local) or npm run db:init:remote

CREATE TABLE IF NOT EXISTS users (
  id            TEXT PRIMARY KEY,
  email         TEXT NOT NULL UNIQUE,
  pass_hash     TEXT NOT NULL,
  salt          TEXT NOT NULL,
  name          TEXT NOT NULL,
  phone         TEXT NOT NULL DEFAULT '',
  country       TEXT NOT NULL DEFAULT '',
  role          TEXT NOT NULL DEFAULT 'traveller',  -- traveller | partner | owner
  token_version INTEGER NOT NULL DEFAULT 0,
  created_at    INTEGER NOT NULL,
  deleted_at    INTEGER
);

-- One table for everything a partner can sell: package, hotel, restaurant, cab, guide.
CREATE TABLE IF NOT EXISTS listings (
  id          TEXT PRIMARY KEY,
  user_id     TEXT NOT NULL,
  type        TEXT NOT NULL,
  title       TEXT NOT NULL,
  city        TEXT NOT NULL,
  state       TEXT NOT NULL DEFAULT '',
  description TEXT NOT NULL DEFAULT '',
  price       INTEGER NOT NULL DEFAULT 0,        -- INR; 0 = price on request
  unit        TEXT NOT NULL,                     -- person | night | day | km | trip
  phone       TEXT NOT NULL DEFAULT '',
  tags        TEXT NOT NULL DEFAULT '[]',
  details     TEXT NOT NULL DEFAULT '{}',
  photos      TEXT NOT NULL DEFAULT '[]',
  status      TEXT NOT NULL DEFAULT 'pending',   -- pending | approved | rejected | hidden
  active      INTEGER NOT NULL DEFAULT 1,        -- partner's own on/off switch
  review_note TEXT NOT NULL DEFAULT '',
  created_at  INTEGER NOT NULL,
  updated_at  INTEGER NOT NULL,
  deleted_at  INTEGER
);
CREATE INDEX IF NOT EXISTS idx_listings_public ON listings(status, active, deleted_at);
CREATE INDEX IF NOT EXISTS idx_listings_user ON listings(user_id);

CREATE TABLE IF NOT EXISTS bookings (
  id            TEXT PRIMARY KEY,
  trip_id       TEXT NOT NULL DEFAULT '',        -- groups items requested together
  user_id       TEXT NOT NULL,
  partner_id    TEXT NOT NULL,
  listing_id    TEXT NOT NULL,
  listing_title TEXT NOT NULL,
  listing_type  TEXT NOT NULL,
  city          TEXT NOT NULL DEFAULT '',
  date          TEXT NOT NULL,
  end_date      TEXT NOT NULL DEFAULT '',
  guests        INTEGER NOT NULL,
  units         INTEGER NOT NULL DEFAULT 1,      -- rooms or vehicles
  contact_name  TEXT NOT NULL,
  contact_phone TEXT NOT NULL,
  contact_email TEXT NOT NULL DEFAULT '',
  nationality   TEXT NOT NULL DEFAULT '',
  pickup        TEXT NOT NULL DEFAULT '',
  notes         TEXT NOT NULL DEFAULT '',
  price         INTEGER NOT NULL DEFAULT 0,      -- price snapshot at request time
  unit          TEXT NOT NULL,
  total         INTEGER NOT NULL DEFAULT 0,      -- estimate; 0 = partner will quote
  status        TEXT NOT NULL DEFAULT 'requested',
  partner_note  TEXT NOT NULL DEFAULT '',
  created_at    INTEGER NOT NULL,
  updated_at    INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_bookings_user ON bookings(user_id, created_at);
CREATE INDEX IF NOT EXISTS idx_bookings_partner ON bookings(partner_id, created_at);

-- Owner edits on top of the places bundled inside the app.
CREATE TABLE IF NOT EXISTS places (
  id         TEXT PRIMARY KEY,
  data       TEXT NOT NULL,
  hidden     INTEGER NOT NULL DEFAULT 0,
  updated_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS config (
  key   TEXT PRIMARY KEY,
  value TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS audit_log (
  id         INTEGER PRIMARY KEY AUTOINCREMENT,
  actor      TEXT NOT NULL,
  actor_name TEXT NOT NULL,
  action     TEXT NOT NULL,
  entity     TEXT NOT NULL,
  entity_id  TEXT NOT NULL,
  summary    TEXT NOT NULL DEFAULT '',
  at         INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS rate_limits (
  key      TEXT PRIMARY KEY,
  count    INTEGER NOT NULL,
  reset_at INTEGER NOT NULL
);
