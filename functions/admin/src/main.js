import { Client, Users, Databases, Storage, Query } from 'node-appwrite';

const DB = '6a38fc430015b7804515';
const COL_PROFILES = 'profiles';
const COL_PLAYLISTS = 'playlists';
const COL_FAVORITES = 'favorites';
const COL_DROPS = '6a38fc75002e786fae6c';
const COL_REPORTS = 'reports';
const BUCKET_AVATARS = 'avatars';

async function deleteAllByQuery(db, col, field, value, errors) {
  let deleted = 0;
  try {
    while (true) {
      const page = await db.listDocuments(DB, col, [Query.equal(field, value), Query.limit(100)]);
      if (!page.documents || page.documents.length === 0) break;
      for (const doc of page.documents) {
        try {
          await db.deleteDocument(DB, col, doc.$id);
          deleted += 1;
        } catch (e) {
          errors.push(`${col}/${doc.$id}: ${e.message}`);
        }
      }
      if (page.documents.length < 100) break;
    }
  } catch (e) {
    errors.push(`${col} list: ${e.message}`);
  }
  return deleted;
}

/**
 * Привилегированные действия разработчика и каскадное удаление аккаунта.
 * Авторизация — по списку DEVELOPER_IDS (env) и x-appwrite-user-id.
 * Действия: whoami, setVerified, setDeveloper, deleteUser, deleteSelf.
 */
export default async ({ req, res, error }) => {
  const client = new Client()
    .setEndpoint(process.env.APPWRITE_FUNCTION_API_ENDPOINT)
    .setProject(process.env.APPWRITE_FUNCTION_PROJECT_ID)
    .setKey(process.env.APPWRITE_API_KEY);

  const users = new Users(client);
  const db = new Databases(client);
  const storage = new Storage(client);

  const devIds = (process.env.DEVELOPER_IDS || '')
    .split(',').map((s) => s.trim()).filter(Boolean);
  const caller = req.headers['x-appwrite-user-id'] || '';
  const isDev = devIds.includes(caller);

  let body = {};
  try { body = req.bodyJson ?? JSON.parse(req.body || '{}'); } catch (e) { /* ignore */ }
  const action = body.action;

  try {
    if (action === 'whoami') {
      if (isDev) {
        try { await db.updateDocument(DB, COL_PROFILES, caller, { isDeveloper: true }); } catch (e) { /* профиль ещё не создан */ }
      }
      return res.json({ ok: true, isDeveloper: isDev });
    }

    if (action === 'deleteSelf') {
      if (!caller) return res.json({ ok: false, error: 'Unauthorized' }, 401);
      return await cascadeDeleteUser(caller, db, storage, users, res);
    }

    if (!isDev) return res.json({ ok: false, error: 'Недостаточно прав' }, 403);

    if (action === 'setVerified') {
      await db.updateDocument(DB, COL_PROFILES, body.target, { isVerified: !!body.value });
      return res.json({ ok: true });
    }
    if (action === 'setDeveloper') {
      await db.updateDocument(DB, COL_PROFILES, body.target, { isDeveloper: !!body.value });
      return res.json({ ok: true });
    }
    if (action === 'deleteUser') {
      if (!body.target) return res.json({ ok: false, error: 'Missing target' }, 400);
      return await cascadeDeleteUser(String(body.target), db, storage, users, res);
    }

    return res.json({ ok: false, error: 'Неизвестное действие' }, 400);
  } catch (e) {
    error(e.message);
    return res.json({ ok: false, error: e.message }, 500);
  }
};

async function cascadeDeleteUser(targetUid, db, storage, users, res) {
  const errors = [];
  const deleted = {
    playlists: await deleteAllByQuery(db, COL_PLAYLISTS, 'ownerId', targetUid, errors),
    favorites: await deleteAllByQuery(db, COL_FAVORITES, 'ownerId', targetUid, errors),
    drops: await deleteAllByQuery(db, COL_DROPS, 'ownerId', targetUid, errors),
    reports: await deleteAllByQuery(db, COL_REPORTS, 'reporterId', targetUid, errors),
    avatar: false,
    profile: false,
    user: false,
  };

  try {
    const profile = await db.getDocument(DB, COL_PROFILES, targetUid);
    const avatarUrl = String(profile?.avatarUrl || '');
    const m = avatarUrl.match(/\/buckets\/avatars\/files\/([^/]+)\//);
    if (m && m[1]) {
      try {
        await storage.deleteFile(BUCKET_AVATARS, m[1]);
        deleted.avatar = true;
      } catch (e) {
        errors.push(`avatar/${m[1]}: ${e.message}`);
      }
    }
  } catch (e) {
    // Профиля может не быть — не ошибка
  }

  try {
    await db.deleteDocument(DB, COL_PROFILES, targetUid);
    deleted.profile = true;
  } catch (e) {
    if (e.code !== 404) errors.push(`profile: ${e.message}`);
  }

  try {
    await users.delete(targetUid);
    deleted.user = true;
  } catch (e) {
    if (e.code !== 404) errors.push(`user: ${e.message}`);
  }

  return res.json({ ok: errors.length === 0, deleted, errors });
}
