# Shadowplay RP 242 — Testing Report

Build: **242** (`source-hub-242`), commit `a0147df`, CI run 52324074687 (success).
APK: `com.shadowplay.rp`, versionCode 242 / versionName 1.0.0, same Shadowplay
Studio signature, 1 release asset (116,797,149 bytes; +16,472 bytes vs 241).

## Verified (actually checked)

### Backend (Supabase project `eimgcodrshaqaywkvhbo`)
- Tables exist (`information_schema` query): `app_admins`, `launcher_news`,
  `launcher_admin_audit`, `sc_payment_orders`.
- `app_admins` contains exactly one row: `shayaankabeer88@gmail.com` / `owner`
  / granted_by `system`. Live schema columns recorded in
  `launcher_hub_backend/migration_create_launcher_hub_tables.sql`.
- Edge function `launcher-api` v1 deployed ACTIVE (`verify_jwt=false`; it
  verifies the caller JWT itself and enforces roles server-side).
- Auth config: signup enabled, email autoconfirm ON; legacy anon key returned
  by `list_api_keys` matches the key embedded in the APK exactly.

### Build / CI patch simulation
- Workflow YAML parses (PyYAML). The hub patch heredoc was extracted from the
  parsed YAML, `py_compile`d, and run against a fresh copy of the GPS source:
  hub `.java` files copy in, manifest stays valid XML with the 3 new hub
  activities, gate code lands right after `super.onCreate` in
  `MainActivity.kt`, and a second run is an idempotent no-op (exit 0).
- Real CI run 52324074687: **all steps success** (native build + aura object
  gate, assembleRelease, APK verify/badging, release publish). Release
  `source-hub-242` verified via GitHub API: exactly 1 asset,
  `app-release.apk`, 116,797,149 bytes. (Step-log text could not be grepped
  from the sandbox — known TLS limit — but step conclusions + asset size
  delta vs 241 confirm the hub code compiled and packaged.)
- Deliverable ZIPs built locally with MD5s and upload size-verified on Drive:
  launcher source (91,123,977 B, MD5 `683150dbecf7f43ca83a8832cb24a3a3`),
  gamemode source (16,962,620 B, MD5 `fe7de893bd3cbc8fc5b6fbb4e714eb59`).

### Gamemode / launcher wiring (source inspection)
- Gamemode `CMD:gps` exists (`API/systems/gps_systems.inc:97`); launcher HUD
  GPS button, Tablet GPS tile and QuickMenu send `/gps` via
  `chat.sendGatedCommand` (the command gateway).
- Gamemode `CMD:spmenu` exists (`API/player/shadowplay_interact.inc:1587`);
  launcher four-square GRID button sends `/spmenu` via the same gateway.
- Spawn selection is the existing `dSelectSpawn` flow (Last Position / House /
  Organization / default) + textdraw clicks — untouched, coordinates preserved.
- **Gap found:** this gamemode has **no `/spsc` command and no SC handling**
  (no hits in the whole gamemodes tree). SC crediting after Razorpay payment
  is therefore still server-side TODO (see gamemode ZIP notes) — unchanged
  from build 241, not hidden.

## NOT tested on a real device / live server (needs the owner)

No emulator or phone is available in the build sandbox, so these were **not**
run end-to-end. Code paths are built and inspected as above, but please test:

1. New registration: Sign Up on the gate → signed-in screen shows email.
2. Continue Without Launcher Sign In → normal launcher home → existing
   in-game username login → original characters visible → character password
   (unchanged flow) — key regression check.
3. Owner sign-in: Sign Up with `shayaankabeer88@gmail.com` → Admin Dashboard
   button appears; add a co-founder by Gmail; that account then shows the
   dashboard after sign-in.
4. Admin publishes news (title/text/https image/pin) → visible in News for
   everyone; edit/delete work; unauthorized (no-role) account gets 403.
5. In-game: GPS button opens gamemode GPS; four-square opens `/spmenu`;
   spawn selection incl. Last Position/Garage/House/Organization/Stations.
6. Discord button opens https://discord.gg/nJYp8NP52v.

## Still required from the owner
- Set Supabase secrets `SC_RAZORPAY_KEY_SECRET` (and `SC_RAZORPAY_KEY_ID`)
  for `sc-payments` — until then SC checkout returns 503 (unchanged from 241).
- Gamemode SC credit polling (`sc_payment_orders` paid → credit → credited)
  is not in the gamemode yet; contract documented in the gamemode ZIP notes.
