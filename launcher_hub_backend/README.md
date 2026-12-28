# Shadowplay launcher hub backend (Supabase)

Backend for the 242 launcher account gate, news and owner/admin dashboard.
Everything runs on the existing Supabase project `eimgcodrshaqaywkvhbo`
(shadowplay-hub-web, ap-south-1). No new project was created.

## Pieces

| Piece | What it is |
|---|---|
| `migration_create_launcher_hub_tables.sql` | `app_admins`, `launcher_news`, `launcher_admin_audit` (RLS on), owner seeded |
| `launcher-api/index.ts` | Edge function (deployed, v1, `verify_jwt=false` — it verifies the caller JWT itself) |
| APK screens | `launcher_hub_src/` in the repo root, copied into the Android source by CI |

## Auth model

- Launcher accounts are **Supabase Auth email accounts** (separate from
  in-game character accounts — in-game login is unchanged).
- The APK only embeds the **publishable anon key**. It can sign users in/up
  and call the edge function, but RLS blocks direct table access.
- `launcher-api` verifies the caller's Supabase JWT server-side, then looks
  up the caller's role by verified email in `app_admins`:
  - news publish/edit/delete: owner, cofounder, admin, news_manager
  - admin management (`admin-list/set/remove`, `audit-list`): owner, cofounder
    (cofounder cannot grant owner/cofounder; nobody can demote/remove the last owner)
- Every news/admin change is written to `launcher_admin_audit`.
- Owner: `shayaankabeer88@gmail.com` (seeded). To activate: open the 242 APK →
  Sign Up with that exact email and any password (email autoconfirm is ON
  for this project) → you are signed in as owner and the Admin Dashboard appears.
  To add a co-founder: Dashboard → "Add admin by email" → pick role `cofounder`.
  That person then Signs Up in the APK with that same Gmail (email ownership
  is proven by signing in with that email's account) and gets the role.

## API routes (all POST, JSON)

- Public: `launcher/news-list` → published news (pinned first)
- Signed-in: `launcher/my-role` → `{email, role}`
- News roles: `launcher/news-create`, `launcher/news-update`, `launcher/news-delete`
- Owner/cofounder: `launcher/admin-list`, `launcher/admin-set` `{email, role}`,
  `launcher/admin-remove` `{email}`, `launcher/audit-list`

Base URL: `https://eimgcodrshaqaywkvhbo.supabase.co/functions/v1/launcher-api/<route>`

## Redeploy / rebuild instructions

1. Apply the migration in the Supabase SQL editor (or `supabase db push`).
2. Deploy the function:
   `supabase functions deploy launcher-api --project-ref eimgcodrshaqaywkvhbo`
   (set `verify_jwt = false` for it in `supabase/config.toml`). It uses the
   built-in `SUPABASE_URL` / `SUPABASE_SERVICE_ROLE_KEY` / `SUPABASE_ANON_KEY`
   env vars — **no extra secrets needed**.
3. APK: push to the repo branch — CI (`.github/workflows/build-shadowplay-source.yml`)
   builds from the Drive source zip, copies `launcher_hub_src/*.java` in,
   patches the manifest + `MainActivity`, bumps versionCode, signs with the
   Shadowplay Studio key and publishes one release APK.

## Still required from the project owner (SC/Razorpay, separate from hub)

Set these Supabase secrets for the `sc-payments` function, otherwise the
SC store checkout returns 503:
`SC_RAZORPAY_KEY_SECRET` (and `SC_RAZORPAY_KEY_ID` if different from the
test key in the app). Gamemode-side SC crediting (polling
`sc_payment_orders` where `status='paid'`) is **not** in the gamemode yet —
see the gamemode notes file in the gamemode source zip.
