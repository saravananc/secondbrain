import type { AnalyticsSummary, ItemType } from '../domain/types';
import { getDb } from './database';
import { getTagCounts, getTypeCounts } from './itemsRepo';

const ORDERED_TYPES: ItemType[] = ['youtube', 'reel', 'screenshot', 'note'];

export async function getAnalyticsSummary(): Promise<AnalyticsSummary> {
  const db = await getDb();
  const sevenDaysAgoIso = new Date(Date.now() - 7 * 86_400_000).toISOString();

  const [typeCounts, topTags, recentRow] = await Promise.all([
    getTypeCounts(),
    getTagCounts(10),
    db.getFirstAsync<{ count: number }>(
      'SELECT COUNT(*) AS count FROM items WHERE created_at >= ?',
      [sevenDaysAgoIso]
    ),
  ]);

  let topType: ItemType | null = null;
  let maxCount = 0;
  for (const type of ORDERED_TYPES) {
    const count = typeCounts.byType[type];
    if (count > maxCount) {
      maxCount = count;
      topType = type;
    }
  }

  return {
    total: typeCounts.total,
    last7Days: recentRow?.count ?? 0,
    topType,
    byType: typeCounts.byType,
    topTags,
  };
}
