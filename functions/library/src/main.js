import { Client, Databases, ID, Permission, Query, Role } from 'node-appwrite';

const DB = '6a38fc430015b7804515';
const COL_PROFILES = 'profiles';
const COL_PLAYLISTS = 'playlists';
const COL_FAVORITES = 'favorites';

/**
 * Серверная запись профилей и облачной библиотеки.
 * Идентификатор владельца берётся только из x-appwrite-user-id;
 * клиент не может подделать ownerId, isDeveloper или isVerified.
 */
export default async ({ req, res, error }) => {
  const caller = req.headers['x-appwrite-user-id'] || '';
  if (!caller) {
    return res.json({ ok: false, error: 'Unauthorized' }, 401);
  }

  const client = new Client()
    .setEndpoint(process.env.APPWRITE_FUNCTION_API_ENDPOINT)
    .setProject(process.env.APPWRITE_FUNCTION_PROJECT_ID)
    .setKey(process.env.APPWRITE_API_KEY);

  const db = new Databases(client);

  let body = {};
  try { body = req.bodyJson ?? JSON.parse(req.body || '{}'); } catch (e) { /* ignore */ }
  const action = body.action;

  try {
    if (action === 'upsertProfile') {
      const name = String(body.name || 'User').trim().slice(0, 128) || 'User';
      const avatarUrl = String(body.avatarUrl || '').trim().slice(0, 1024);
      const bio = String(body.bio || '').trim().slice(0, 500);
      const data = {
        userId: caller,
        name,
        nameLower: name.toLowerCase(),
        avatarUrl,
        bio,
      };
      try {
        await db.updateDocument(DB, COL_PROFILES, caller, data);
      } catch (e) {
        await db.createDocument(DB, COL_PROFILES, caller, {
          ...data,
          isDeveloper: false,
          isVerified: false,
        }, [Permission.read(Role.any())]);
      }
      return res.json({ ok: true });
    }

    if (action === 'syncPlaylist') {
      const localId = String(body.localId || '').trim().slice(0, 64);
      if (!localId) return res.json({ ok: false, error: 'Missing localId' }, 400);
      const isPublic = body.isPublic === true;
      const data = {
        ownerId: caller,
        localId,
        name: String(body.name || 'Playlist').trim().slice(0, 256) || 'Playlist',
        tracks: typeof body.tracks === 'string' ? body.tracks : '[]',
        isPublic,
      };
      const perms = [isPublic ? Permission.read(Role.any()) : Permission.read(Role.user(caller))];
      const existing = await db.listDocuments(DB, COL_PLAYLISTS, [
        Query.equal('ownerId', caller),
        Query.equal('localId', localId),
        Query.limit(1),
      ]);
      if (existing.documents.length > 0) {
        await db.updateDocument(DB, COL_PLAYLISTS, existing.documents[0].$id, data, perms);
      } else {
        await db.createDocument(DB, COL_PLAYLISTS, ID.unique(), data, perms);
      }
      return res.json({ ok: true });
    }

    if (action === 'deletePlaylist') {
      const localId = String(body.localId || '').trim().slice(0, 64);
      if (!localId) return res.json({ ok: false, error: 'Missing localId' }, 400);
      const existing = await db.listDocuments(DB, COL_PLAYLISTS, [
        Query.equal('ownerId', caller),
        Query.equal('localId', localId),
        Query.limit(10),
      ]);
      for (const doc of existing.documents) {
        await db.deleteDocument(DB, COL_PLAYLISTS, doc.$id);
      }
      return res.json({ ok: true });
    }

    if (action === 'syncFavorites') {
      const isPublic = body.isPublic === true;
      const data = {
        ownerId: caller,
        tracks: typeof body.tracks === 'string' ? body.tracks : '[]',
        isPublic,
      };
      const perms = [isPublic ? Permission.read(Role.any()) : Permission.read(Role.user(caller))];
      const existing = await db.listDocuments(DB, COL_FAVORITES, [
        Query.equal('ownerId', caller),
        Query.limit(1),
      ]);
      if (existing.documents.length > 0) {
        await db.updateDocument(DB, COL_FAVORITES, existing.documents[0].$id, data, perms);
      } else {
        await db.createDocument(DB, COL_FAVORITES, ID.unique(), data, perms);
      }
      return res.json({ ok: true });
    }

    return res.json({ ok: false, error: 'Unknown action' }, 400);
  } catch (e) {
    error(e.message);
    return res.json({ ok: false, error: e.message }, 500);
  }
};
