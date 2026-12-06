# Travel OS India — backend (Cloudflare)

One Worker (`src/worker.js`). Text and records go to **D1**, photos go to **R2**.

## Try it on your computer (no Cloudflare account needed)

```
cd backend
npm run local
```

This serves `http://localhost:8787` with in-memory data. In the project's `.env` set
`API_BASE_URL=http://10.0.2.2:8787`, then run the **debug** app on the Android emulator.
Local secrets are read from `backend/.dev.vars`. Run the tests with `npm test`.

## Put it live (in your own Cloudflare account)

```
cd backend
npm install
npx wrangler login
npx wrangler d1 create travelos-db            # copy the database_id into wrangler.toml
npx wrangler r2 bucket create travelos-photos
npm run db:init:remote
npx wrangler secret put AUTH_SECRET           # 32+ random characters
npx wrangler secret put OWNER_SETUP_CODE      # 12+ characters, keep it private
npx wrangler secret put ANTHROPIC_API_KEY     # optional, live Saathi
npm run deploy
```

Then put the printed `https://….workers.dev` address in the project's `.env` as `API_BASE_URL`
and build the app again.

**Become the owner:** in the app create your account, open Menu → Owner access, enter the owner code.
After that you can change `OWNER_SETUP_CODE` to something else.

## Routes

| Route | Who | What |
|---|---|---|
| `GET /health`, `GET /catalog`, `GET /photos/:key` | anyone | status, approved listings + place edits + settings, photos |
| `POST /auth/register`, `/auth/login` | anyone | account, session token |
| `GET/DELETE /me` | signed in | profile, delete account |
| `POST /me/partner` | traveller | become a partner (needs a business phone) |
| `POST /auth/claim-owner` | signed in | become the owner with the setup code |
| `/partner/listings` | partner, owner | add, edit, delete own listings |
| `POST /photos` | partner, owner | upload JPG/PNG/WEBP up to 1.5 MB |
| `/bookings` | signed in | request, list (`?as=traveller|partner|owner`), change status |
| `/admin/*` | owner | approve listings, places, settings, change log |
| `POST /ai` | anyone (rate limited) | live Travel Saathi |

## Rules the server enforces

- Passwords are stored only as PBKDF2 hashes. "owner" cannot be chosen at sign-up.
- New listings are **pending** until the owner approves. A partner changing name, city, phone, photos or
  description sends the listing back to review; price and on/off changes stay live.
- The server calculates the booking estimate; the app's number is ignored.
- A traveller's contact details are visible only to the traveller, that partner and the owner.

## Not built yet

Email/phone verification, password reset, online payment, push notifications. Add Cloudflare rate-limit
rules and an Anthropic spend limit before going public.
