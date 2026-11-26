import type { AnalyticsSummary, ItemType } from './types';

export const TYPE_LABELS: Record<ItemType, string> = {
  youtube: 'YouTube',
  reel: 'Reels',
  screenshot: 'Screenshots',
  note: 'Notes',
};

const TYPE_NOUNS: Record<ItemType, { singular: string; plural: string }> = {
  youtube: { singular: 'video', plural: 'videos' },
  reel: { singular: 'reel', plural: 'reels' },
  screenshot: { singular: 'screenshot', plural: 'screenshots' },
  note: { singular: 'note', plural: 'notes' },
};

/**
 * Formats an ISO-8601 timestamp into a concise relative string ("Just now", "2h ago", "Yesterday", or date).
 */
export function formatRelativeTime(isoDate: string, now = new Date()): string {
  const date = new Date(isoDate);
  if (Number.isNaN(date.getTime())) {
    return '';
  }

  const diffMs = now.getTime() - date.getTime();
  if (diffMs < 60_000) {
    return 'Just now';
  }
  const diffMins = Math.floor(diffMs / 60_000);
  if (diffMins < 60) {
    return `${diffMins}m ago`;
  }
  const diffHours = Math.floor(diffMs / 3_600_000);
  if (diffHours < 24) {
    return `${diffHours}h ago`;
  }

  const startOfToday = new Date(now.getFullYear(), now.getMonth(), now.getDate());
  const startOfYesterday = new Date(startOfToday.getTime() - 86_400_000);
  if (date >= startOfYesterday && date < startOfToday) {
    return 'Yesterday';
  }

  const sameYear = date.getFullYear() === now.getFullYear();
  return date.toLocaleDateString(undefined, {
    day: 'numeric',
    month: 'short',
    ...(sameYear ? {} : { year: 'numeric' }),
  });
}

/**
 * Generates a one-sentence insight summarizing the user's saved library distribution.
 */
export function buildSmartInsight(summary: AnalyticsSummary): string {
  if (summary.total === 0) {
    return 'Save something to see insights.';
  }

  const orderedTypes: ItemType[] = ['youtube', 'reel', 'screenshot', 'note'];
  let maxCount = 0;
  let leaders: ItemType[] = [];

  for (const type of orderedTypes) {
    const count = summary.byType[type];
    if (count > maxCount) {
      maxCount = count;
      leaders = [type];
    } else if (count === maxCount && count > 0) {
      leaders.push(type);
    }
  }

  if (leaders.length === 1) {
    const winner = leaders[0];
    const noun = maxCount === 1 ? TYPE_NOUNS[winner].singular : TYPE_NOUNS[winner].plural;
    return `${TYPE_LABELS[winner]} is your top category with ${maxCount} saved ${noun}.`;
  }

  const first = TYPE_LABELS[leaders[0]];
  const second = TYPE_LABELS[leaders[1]];
  return `${first} & ${second} lead your library with ${maxCount} saves each.`;
}

/**
 * Formats the full plain-text summary digest for clipboard sharing.
 */
export function formatSummaryReport(summary: AnalyticsSummary, now = new Date()): string {
  const formattedDate = now.toLocaleDateString(undefined, {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
  });

  const orderedTypes: ItemType[] = ['youtube', 'reel', 'screenshot', 'note'];
  const typeLines = orderedTypes.map(
    (type) => `• ${TYPE_LABELS[type]}: ${summary.byType[type]}`
  );

  const topTagsLine =
    summary.topTags.length > 0
      ? summary.topTags.map((t) => `#${t.tag} (${t.count})`).join(', ')
      : 'None yet';

  const topCategoryLabel = summary.topType ? TYPE_LABELS[summary.topType] : 'None';
  const insight = buildSmartInsight(summary);

  return [
    `🧠 Second Brain — Report (${formattedDate})`,
    `Total saved: ${summary.total} | Saved this week: ${summary.last7Days} | Top category: ${topCategoryLabel}`,
    '',
    'By type',
    ...typeLines,
    '',
    `Top tags: ${topTagsLine}`,
    `Insight: ${insight}`,
  ].join('\n');
}
