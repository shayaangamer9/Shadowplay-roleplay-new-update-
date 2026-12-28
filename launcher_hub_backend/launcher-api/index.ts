// Launcher hub API: Supabase-backed launcher accounts admin + news.
// verify_jwt=false at function level; caller identity is verified here from
// the Authorization header (Supabase Auth JWT). Roles live in app_admins
// (email -> role), seeded with the project owner. All admin/news writes
// require a verified caller with a sufficient role (checked server-side).
import { createClient, type SupabaseClient } from 'npm:@supabase/supabase-js@2';

const cors = { 'Access-Control-Allow-Origin': '*', 'Access-Control-Allow-Headers': 'authorization, x-client-info, apikey, content-type' };
const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: { ...cors, 'Content-Type': 'application/json' } });
const service = (): SupabaseClient => createClient(Deno.env.get('SUPABASE_URL')!, Deno.env.get('SUPABASE_SERVICE_ROLE_KEY')!);

const RANK: Record<string, number> = { owner: 5, cofounder: 4, admin: 3, news_manager: 2, moderator: 1 };
const NEWS_ROLES = ['owner', 'cofounder', 'admin', 'news_manager'];
const CATEGORIES = ['news', 'announcement', 'changelog', 'rules', 'maintenance', 'feature'];
const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

async function caller(req: Request) {
  const auth = req.headers.get('Authorization') ?? '';
  if (!auth.startsWith('Bearer ')) return null;
  const token = auth.slice(7);
  if (!token || token === (Deno.env.get('SUPABASE_ANON_KEY') ?? '')) return null;
  const db = createClient(Deno.env.get('SUPABASE_URL')!, Deno.env.get('SUPABASE_ANON_KEY')!, { global: { headers: { Authorization: auth } } });
  const { data } = await db.auth.getUser();
  return data.user ?? null;
}
async function roleOf(db: SupabaseClient, email: string | undefined): Promise<string | null> {
  if (!email) return null;
  const { data } = await db.from('app_admins').select('role').eq('email', email.toLowerCase()).maybeSingle();
  return data?.role ?? null;
}
async function audit(db: SupabaseClient, actor: string, action: string, target: string | null, detail: string | null) {
  await db.from('launcher_admin_audit').insert({ actor_email: actor, action, target, detail });
}
function cleanNews(body: any, partial = false) {
  const out: any = {};
  if (!partial || body.title !== undefined) {
    const t = String(body.title ?? '').trim();
    if (!t || t.length > 200) throw new Error('Invalid title');
    out.title = t;
  }
  if (!partial || body.body !== undefined) out.body = String(body.body ?? '').slice(0, 5000);
  if (body.image_url !== undefined) {
    const u = String(body.image_url ?? '').trim();
    if (u && !/^https:\/\//i.test(u)) throw new Error('Image URL must be https');
    out.image_url = u || null;
  }
  if (body.category !== undefined) {
    if (!CATEGORIES.includes(String(body.category))) throw new Error('Invalid category');
    out.category = String(body.category);
  }
  if (body.pinned !== undefined) out.pinned = Boolean(body.pinned);
  if (body.published !== undefined) out.published = Boolean(body.published);
  return out;
}

Deno.serve(async (req) => {
  if (req.method === 'OPTIONS') return new Response('ok', { headers: cors });
  const path = new URL(req.url).pathname;
  const db = service();
  try {
    if (path.endsWith('/launcher/news-list')) {
      const { data, error } = await db.from('launcher_news').select('*').eq('published', true).order('pinned', { ascending: false }).order('created_at', { ascending: false }).limit(50);
      if (error) return json({ error: error.message }, 400);
      return json({ news: data ?? [] });
    }

    const user = await caller(req);
    const email = (user?.email ?? '').toLowerCase();
    const role = await roleOf(db, email);

    if (path.endsWith('/launcher/my-role')) {
      if (!user) return json({ error: 'Sign in first' }, 401);
      return json({ email, role });
    }

    if (path.endsWith('/launcher/news-create')) {
      if (!user) return json({ error: 'Sign in first' }, 401);
      if (!role || !NEWS_ROLES.includes(role)) return json({ error: 'No news permission' }, 403);
      const body = await req.json().catch(() => ({}));
      const row = cleanNews(body);
      row.author_email = email;
      const { data, error } = await db.from('launcher_news').insert(row).select('*').maybeSingle();
      if (error) return json({ error: error.message }, 400);
      await audit(db, email, 'news_create', String(data?.id ?? ''), row.title);
      return json({ ok: true, news: data });
    }

    if (path.endsWith('/launcher/news-update')) {
      if (!user) return json({ error: 'Sign in first' }, 401);
      if (!role || !NEWS_ROLES.includes(role)) return json({ error: 'No news permission' }, 403);
      const body = await req.json().catch(() => ({}));
      if (!body.id) return json({ error: 'Missing id' }, 400);
      const row = cleanNews(body, true);
      row.updated_at = new Date().toISOString();
      const { error } = await db.from('launcher_news').update(row).eq('id', body.id);
      if (error) return json({ error: error.message }, 400);
      await audit(db, email, 'news_update', String(body.id), row.title ?? null);
      return json({ ok: true });
    }

    if (path.endsWith('/launcher/news-delete')) {
      if (!user) return json({ error: 'Sign in first' }, 401);
      if (!role || !NEWS_ROLES.includes(role)) return json({ error: 'No news permission' }, 403);
      const body = await req.json().catch(() => ({}));
      if (!body.id) return json({ error: 'Missing id' }, 400);
      const { error } = await db.from('launcher_news').delete().eq('id', body.id);
      if (error) return json({ error: error.message }, 400);
      await audit(db, email, 'news_delete', String(body.id), null);
      return json({ ok: true });
    }

    if (path.endsWith('/launcher/admin-list')) {
      if (!role || (RANK[role] ?? 0) < 4) return json({ error: 'Owner/co-founder only' }, 403);
      const { data, error } = await db.from('app_admins').select('*').order('created_at', { ascending: true });
      if (error) return json({ error: error.message }, 400);
      return json({ admins: data ?? [] });
    }

    if (path.endsWith('/launcher/admin-set')) {
      if (!user) return json({ error: 'Sign in first' }, 401);
      const body = await req.json().catch(() => ({}));
      const target = String(body.email ?? '').trim().toLowerCase();
      const newRole = String(body.role ?? '');
      if (!EMAIL_RE.test(target) || !RANK[newRole]) return json({ error: 'Invalid email or role' }, 400);
      const { data: existing } = await db.from('app_admins').select('*').eq('email', target).maybeSingle();
      const { count: ownerCount } = await db.from('app_admins').select('email', { count: 'exact', head: true }).eq('role', 'owner');
      if (existing?.role === 'owner') {
        if (role !== 'owner') return json({ error: 'Only an owner can change an owner' }, 403);
        if (newRole !== 'owner' && (ownerCount ?? 0) <= 1) return json({ error: 'Cannot demote the last owner' }, 400);
      } else if (role === 'owner') {
        // owner may grant any role
      } else if (role === 'cofounder') {
        if (RANK[newRole] >= 4) return json({ error: 'Co-founders cannot grant owner/co-founder' }, 403);
        if (existing && (RANK[existing.role] ?? 0) >= 4) return json({ error: 'Co-founders cannot change owners/co-founders' }, 403);
      } else {
        return json({ error: 'Owner/co-founder only' }, 403);
      }
      const { error } = await db.from('app_admins').upsert({ email: target, role: newRole, granted_by: email, updated_at: new Date().toISOString() }, { onConflict: 'email' });
      if (error) return json({ error: error.message }, 400);
      await audit(db, email, 'admin_set', target, newRole);
      return json({ ok: true });
    }

    if (path.endsWith('/launcher/admin-remove')) {
      if (!user) return json({ error: 'Sign in first' }, 401);
      const body = await req.json().catch(() => ({}));
      const target = String(body.email ?? '').trim().toLowerCase();
      if (!EMAIL_RE.test(target)) return json({ error: 'Invalid email' }, 400);
      if (target === email) return json({ error: 'You cannot remove yourself' }, 400);
      const { data: existing } = await db.from('app_admins').select('*').eq('email', target).maybeSingle();
      if (!existing) return json({ error: 'Not found' }, 404);
      if (existing.role === 'owner') {
        const { count: ownerCount } = await db.from('app_admins').select('email', { count: 'exact', head: true }).eq('role', 'owner');
        if (role !== 'owner' || (ownerCount ?? 0) <= 1) return json({ error: 'Cannot remove the last owner' }, 403);
      } else if (role === 'owner') {
        // ok
      } else if (role === 'cofounder') {
        if ((RANK[existing.role] ?? 0) >= 4) return json({ error: 'Co-founders cannot remove owners/co-founders' }, 403);
      } else {
        return json({ error: 'Owner/co-founder only' }, 403);
      }
      const { error } = await db.from('app_admins').delete().eq('email', target);
      if (error) return json({ error: error.message }, 400);
      await audit(db, email, 'admin_remove', target, existing.role);
      return json({ ok: true });
    }

    if (path.endsWith('/launcher/audit-list')) {
      if (!role || (RANK[role] ?? 0) < 4) return json({ error: 'Owner/co-founder only' }, 403);
      const { data, error } = await db.from('launcher_admin_audit').select('*').order('created_at', { ascending: false }).limit(50);
      if (error) return json({ error: error.message }, 400);
      return json({ audit: data ?? [] });
    }

    return json({ error: 'Not found' }, 404);
  } catch (e) {
    return json({ error: e instanceof Error ? e.message : 'Internal error' }, 400);
  }
});
