import { randomUUID } from 'expo-crypto';
import type { SQLiteBindValue } from 'expo-sqlite';

import type {
  Item,
  ItemQuery,
  ItemSource,
  ItemType,
  NewItem,
  TagCount,
} from '../domain/types';
import { deleteLocalImage } from '../services/mediaStore';
import { getDb } from './database';

interface ItemRow {
  id: string;
  type: ItemType;
  title: string;
  content: string;
  tag: string;
  source: ItemSource;
  source_ref: string | null;
  created_at: string;
  updated_at: string;
}

function rowToItem(row: ItemRow): Item {
  return {
    id: row.id,
    type: row.type,
    title: row.title,
    content: row.content,
    tag: row.tag,
    source: row.source,
    sourceRef: row.source_ref,
    createdAt: row.created_at,
    updatedAt: row.updated_at,
  };
}

export function escapeLike(value: string): string {
  return value.replace(/[\\%_]/g, '\\$&');
}

function buildFilterClause(q: ItemQuery): { whereSql: string; params: SQLiteBindValue[] } {
  const clauses: string[] = [];
  const params: SQLiteBindValue[] = [];

  if (q.type) {
    clauses.push('type = ?');
    params.push(q.type);
  }

  if (q.tag) {
    clauses.push('tag = ?');
    params.push(q.tag);
  }

  const trimmedSearch = q.search?.trim() ?? '';
  if (trimmedSearch.length > 0) {
    const pattern = `%${escapeLike(trimmedSearch)}%`;
    clauses.push(
      "(title LIKE ? ESCAPE '\\' OR tag LIKE ? ESCAPE '\\' OR (type IN ('note','youtube','reel') AND content LIKE ? ESCAPE '\\'))"
    );
    params.push(pattern, pattern, pattern);
  }

  const whereSql = clauses.length > 0 ? `WHERE ${clauses.join(' AND ')}` : '';
  return { whereSql, params };
}

export async function getItems(q: ItemQuery = {}): Promise<Item[]> {
  const db = await getDb();
  const limit = q.limit ?? 50;
  const offset = q.offset ?? 0;
  const { whereSql, params } = buildFilterClause(q);

  const rows = await db.getAllAsync<ItemRow>(
    `SELECT id, type, title, content, tag, source, source_ref, created_at, updated_at
     FROM items
     ${whereSql}
     ORDER BY created_at DESC
     LIMIT ? OFFSET ?`,
    [...params, limit, offset]
  );

  return rows.map(rowToItem);
}

export async function searchItems(
  text: string,
  q: Omit<ItemQuery, 'search'> = {}
): Promise<Item[]> {
  return getItems({ ...q, search: text });
}

export async function hasSourceRef(source: ItemSource, sourceRef: string): Promise<boolean> {
  const db = await getDb();
  const row = await db.getFirstAsync<{ id: string }>(
    'SELECT id FROM items WHERE source = ? AND source_ref = ? LIMIT 1',
    [source, sourceRef]
  );
  return row !== null;
}

export async function addItem(n: NewItem): Promise<{ item: Item; duplicate: boolean }> {
  const db = await getDb();
  const id = randomUUID();
  const nowIso = new Date().toISOString();
  const createdAt = n.createdAt ?? nowIso;
  const updatedAt = createdAt;

  const result = await db.runAsync(
    `INSERT INTO items (id, type, title, content, tag, source, source_ref, created_at, updated_at)
     VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
     ON CONFLICT(source, source_ref) WHERE source_ref IS NOT NULL DO NOTHING`,
    [
      id,
      n.type,
      n.title,
      n.content,
      n.tag,
      n.source,
      n.sourceRef,
      createdAt,
      updatedAt,
    ]
  );

  if (result.changes === 0 && n.sourceRef !== null) {
    const existing = await db.getFirstAsync<ItemRow>(
      `SELECT id, type, title, content, tag, source, source_ref, created_at, updated_at
       FROM items
       WHERE source = ? AND source_ref = ?
       LIMIT 1`,
      [n.source, n.sourceRef]
    );
    if (existing) {
      return { item: rowToItem(existing), duplicate: true };
    }
  }

  return {
    item: {
      id,
      type: n.type,
      title: n.title,
      content: n.content,
      tag: n.tag,
      source: n.source,
      sourceRef: n.sourceRef,
      createdAt,
      updatedAt,
    },
    duplicate: false,
  };
}

export async function updateTitle(id: string, title: string): Promise<void> {
  const db = await getDb();
  const updatedAt = new Date().toISOString();
  await db.runAsync('UPDATE items SET title = ?, updated_at = ? WHERE id = ?', [
    title,
    updatedAt,
    id,
  ]);
}

export async function deleteItem(id: string): Promise<void> {
  const db = await getDb();
  const existing = await db.getFirstAsync<{ type: ItemType; content: string }>(
    'SELECT type, content FROM items WHERE id = ?',
    [id]
  );
  await db.runAsync('DELETE FROM items WHERE id = ?', [id]);
  if (existing?.type === 'screenshot') {
    deleteLocalImage(existing.content);
  }
}

export async function getTagCounts(limit = 10): Promise<TagCount[]> {
  const db = await getDb();
  const rows = await db.getAllAsync<TagCount>(
    `SELECT tag, COUNT(*) AS count
     FROM items
     WHERE tag != ''
     GROUP BY tag
     ORDER BY count DESC, tag ASC
     LIMIT ?`,
    [limit]
  );
  return rows;
}

export async function getTypeCounts(): Promise<{
  total: number;
  byType: Record<ItemType, number>;
}> {
  const db = await getDb();
  const rows = await db.getAllAsync<{
    type: ItemType;
    total: number;
  }>(
    `SELECT type, COUNT(*) AS total
     FROM items
     GROUP BY type`
  );

  const byType: Record<ItemType, number> = {
    screenshot: 0,
    reel: 0,
    youtube: 0,
    note: 0,
  };

  let total = 0;
  for (const row of rows) {
    byType[row.type] = row.total;
    total += row.total;
  }

  return { total, byType };
}

export async function getItemsCreatedSince(sinceIso: string, type?: ItemType, limit = 20): Promise<Item[]> {
  const db = await getDb();
  if (type) {
    const rows = await db.getAllAsync<ItemRow>(
      `SELECT id, type, title, content, tag, source, source_ref, created_at, updated_at
       FROM items
       WHERE created_at >= ? AND type = ?
       ORDER BY created_at DESC
       LIMIT ?`,
      [sinceIso, type, limit]
    );
    return rows.map(rowToItem);
  }
  const rows = await db.getAllAsync<ItemRow>(
    `SELECT id, type, title, content, tag, source, source_ref, created_at, updated_at
     FROM items
     WHERE created_at >= ?
     ORDER BY created_at DESC
     LIMIT ?`,
    [sinceIso, limit]
  );
  return rows.map(rowToItem);
}

export async function getTopTagCluster(
  type?: ItemType,
  limit = 20
): Promise<{ tag: string | null; items: Item[] }> {
  const db = await getDb();
  const topRow = type
    ? await db.getFirstAsync<{ tag: string }>(
        `SELECT tag FROM items WHERE tag != '' AND type = ? GROUP BY tag ORDER BY COUNT(*) DESC, MAX(created_at) DESC LIMIT 1`,
        [type]
      )
    : await db.getFirstAsync<{ tag: string }>(
        `SELECT tag FROM items WHERE tag != '' GROUP BY tag ORDER BY COUNT(*) DESC, MAX(created_at) DESC LIMIT 1`
      );

  if (!topRow) {
    const fallback = await getItems({ type, limit });
    return { tag: null, items: fallback };
  }

  const items = await getItems({ type, tag: topRow.tag, limit });
  return { tag: topRow.tag, items };
}

export async function searchCandidatesByTerms(
  terms: string[],
  type?: ItemType,
  limit = 200
): Promise<Item[]> {
  if (terms.length === 0) {
    return getItems({ type, limit });
  }

  const db = await getDb();
  const termClauses: string[] = [];
  const params: SQLiteBindValue[] = [];

  for (const term of terms) {
    const pattern = `%${escapeLike(term)}%`;
    termClauses.push(
      "(title LIKE ? ESCAPE '\\' OR tag LIKE ? ESCAPE '\\' OR (type IN ('note','youtube','reel') AND content LIKE ? ESCAPE '\\'))"
    );
    params.push(pattern, pattern, pattern);
  }

  const whereParts = [`(${termClauses.join(' OR ')})`];
  if (type) {
    whereParts.push('type = ?');
    params.push(type);
  }

  const rows = await db.getAllAsync<ItemRow>(
    `SELECT id, type, title, content, tag, source, source_ref, created_at, updated_at
     FROM items
     WHERE ${whereParts.join(' AND ')}
     ORDER BY created_at DESC
     LIMIT ?`,
    [...params, limit]
  );

  return rows.map(rowToItem);
}
