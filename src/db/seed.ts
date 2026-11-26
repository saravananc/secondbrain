import { randomUUID } from 'expo-crypto';
import type { SQLiteDatabase } from 'expo-sqlite';

const HOURS_MS = 3_600_000;

/**
 * Seeds 3 realistic items on first launch only.
 * Once `settings.seeded = '1'` is set, deleting all items will never re-seed.
 */
export async function seedIfNeeded(db: SQLiteDatabase): Promise<void> {
  const seededRow = await db.getFirstAsync<{ value: string }>(
    "SELECT value FROM settings WHERE key = 'seeded'"
  );
  if (seededRow?.value === '1') {
    return;
  }

  const countRow = await db.getFirstAsync<{ count: number }>(
    'SELECT COUNT(*) AS count FROM items'
  );
  if ((countRow?.count ?? 0) > 0) {
    await db.runAsync(
      "INSERT INTO settings (key, value) VALUES ('seeded', '1') ON CONFLICT(key) DO UPDATE SET value = '1'"
    );
    return;
  }

  const now = Date.now();
  const seeds = [
    {
      id: randomUUID(),
      type: 'youtube',
      title: 'How to build a second brain in 10 minutes',
      content: 'https://www.youtube.com/watch?v=OP3dA2GcAh8',
      tag: 'YouTube',
      source: 'manual',
      sourceRef: 'https://www.youtube.com/watch?v=OP3dA2GcAh8',
      createdAt: new Date(now - 3 * HOURS_MS).toISOString(),
    },
    {
      id: randomUUID(),
      type: 'note',
      title: 'Ideas for the weekend',
      content:
        'Ideas for the weekend\n- Organize reading highlights\n- Try the new espresso roast\n- Long walk by the river',
      tag: 'Ideas',
      source: 'manual',
      sourceRef: null,
      createdAt: new Date(now - 28 * HOURS_MS).toISOString(),
    },
    {
      id: randomUUID(),
      type: 'reel',
      title: 'Quick productivity tip',
      content: 'https://www.instagram.com/reel/C8example01/',
      tag: 'Reels',
      source: 'manual',
      sourceRef: 'https://www.instagram.com/reel/C8example01/',
      createdAt: new Date(now - 54 * HOURS_MS).toISOString(),
    },
  ];

  await db.withTransactionAsync(async () => {
    for (const item of seeds) {
      await db.runAsync(
        `INSERT INTO items (id, type, title, content, tag, source, source_ref, created_at, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)`,
        [
          item.id,
          item.type,
          item.title,
          item.content,
          item.tag,
          item.source,
          item.sourceRef,
          item.createdAt,
          item.createdAt,
        ]
      );
    }
    await db.runAsync(
      "INSERT INTO settings (key, value) VALUES ('seeded', '1') ON CONFLICT(key) DO UPDATE SET value = '1'"
    );
  });
}
