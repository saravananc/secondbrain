import {
  getItemsCreatedSince,
  getTopTagCluster,
  searchCandidatesByTerms,
} from '../db/itemsRepo';
import type {
  BrainAnswer,
  BrainDataSource,
  BrainEngine,
  BrainIntent,
  Item,
  ItemType,
} from '../domain/types';

const MAX_RESULTS = 20;
const CANDIDATE_LIMIT = 200;

const STOPWORDS = new Set([
  'a',
  'an',
  'the',
  'and',
  'or',
  'but',
  'in',
  'on',
  'at',
  'to',
  'for',
  'of',
  'with',
  'by',
  'from',
  'is',
  'are',
  'was',
  'were',
  'be',
  'been',
  'it',
  'this',
  'that',
  'these',
  'those',
  'do',
  'does',
  'did',
  'has',
  'have',
  'had',
  'can',
  'could',
  'would',
  'should',
  'will',
  'me',
  'you',
  'your',
  'all',
  'any',
  'some',
  'how',
  'when',
  'where',
  'who',
  'why',
  'my',
  'saved',
  'save',
  'show',
  'find',
  'about',
  'what',
  'i',
  'items',
  'item',
  'saves',
  'things',
]);

const TYPE_SYNONYMS: { type: ItemType; words: string[] }[] = [
  { type: 'youtube', words: ['youtube', 'video', 'videos', 'yt', 'watch'] },
  { type: 'reel', words: ['reel', 'reels', 'instagram', 'insta', 'ig'] },
  {
    type: 'screenshot',
    words: ['screenshot', 'screenshots', 'screen', 'image', 'images', 'photo', 'photos', 'pic', 'pics'],
  },
  { type: 'note', words: ['note', 'notes', 'idea', 'ideas', 'text'] },
];

const ALL_TYPE_WORDS = new Set(TYPE_SYNONYMS.flatMap((entry) => entry.words));

const sqliteDataSource: BrainDataSource = {
  getRecent: (days, type, limit = MAX_RESULTS) => {
    const sinceIso = new Date(Date.now() - days * 86_400_000).toISOString();
    return getItemsCreatedSince(sinceIso, type, limit);
  },
  getTopTagCluster: (type, limit = MAX_RESULTS) =>
    getTopTagCluster(type, limit),
  searchCandidates: (terms, type, limit = CANDIDATE_LIMIT) =>
    searchCandidatesByTerms(terms, type, limit),
};

function escapeRegExp(value: string): string {
  return value.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
}

export function normalizeQuestion(question: string): string {
  return question
    .toLowerCase()
    .replace(/['’]/g, '')
    .replace(/[^a-z0-9\s]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
}

export function detectType(normalized: string): ItemType | undefined {
  const tokens = normalized.split(' ').filter(Boolean);
  for (const { type, words } of TYPE_SYNONYMS) {
    for (const word of words) {
      if (tokens.includes(word)) {
        return type;
      }
    }
  }
  return undefined;
}

export function detectIntent(question: string): BrainIntent {
  const normalized = normalizeQuestion(question);
  const type = detectType(normalized);

  const lastDaysMatch = normalized.match(/\blast (\d+) days?\b/);
  if (
    lastDaysMatch ||
    /\b(recent|latest|new|today|yesterday|this week)\b/.test(normalized)
  ) {
    let days = 7;
    if (lastDaysMatch) {
      const parsed = Number.parseInt(lastDaysMatch[1], 10);
      if (Number.isFinite(parsed) && parsed > 0) {
        days = parsed;
      }
    } else if (/\btoday\b/.test(normalized)) {
      days = 1;
    } else if (/\byesterday\b/.test(normalized)) {
      days = 2;
    }
    return { kind: 'recent', type, days };
  }

  // With no engagement/view metrics stored locally, "top" resolves to the
  // largest tag cluster within the detected type, ordered most recent first.
  if (/\b(top|most|best|favorite|favorites|popular)\b/.test(normalized)) {
    return { kind: 'top', type };
  }

  const rawTokens = normalized.split(' ').filter(Boolean);
  const terms = rawTokens.filter(
    (token) => !STOPWORDS.has(token) && !(type && ALL_TYPE_WORDS.has(token))
  );

  return { kind: 'keyword', terms, type };
}

export function scoreItem(
  item: Item,
  terms: string[],
  detectedType: ItemType | undefined,
  nowMs: number
): number {
  const titleLower = item.title.toLowerCase();
  const tagLower = item.tag.toLowerCase();
  const contentLower =
    item.type === 'screenshot' ? '' : item.content.toLowerCase();

  let lexicalScore = 0;

  for (const term of terms) {
    if (titleLower.includes(term)) {
      lexicalScore += 5;
      const wholeWordRegex = new RegExp(`\\b${escapeRegExp(term)}\\b`, 'i');
      if (wholeWordRegex.test(item.title)) {
        lexicalScore += 3;
      }
    }

    if (tagLower === term) {
      lexicalScore += 6;
    } else if (tagLower.includes(term)) {
      lexicalScore += 3;
    }

    if (contentLower && contentLower.includes(term)) {
      lexicalScore += 2;
    }
  }

  if (terms.length > 0 && lexicalScore === 0) {
    return 0;
  }

  let total = lexicalScore;
  if (detectedType && item.type === detectedType) {
    total += 4;
  }

  const createdMs = new Date(item.createdAt).getTime();
  const ageDays = Number.isFinite(createdMs)
    ? Math.max(0, (nowMs - createdMs) / 86_400_000)
    : 30;
  total += 2 * Math.exp(-ageDays / 14);

  return total;
}

function typeWord(type: ItemType | undefined, count: number): string {
  if (!type) {
    return count === 1 ? 'item' : 'items';
  }
  const map: Record<ItemType, [string, string]> = {
    youtube: ['YouTube video', 'YouTube videos'],
    reel: ['Instagram Reel', 'Instagram Reels'],
    screenshot: ['screenshot', 'screenshots'],
    note: ['note', 'notes'],
  };
  const [singular, plural] = map[type];
  return count === 1 ? singular : plural;
}

/**
 * Local deterministic BrainEngine powered by intent parsing, keyword scoring,
 * and parameterized SQLite queries.
 */
export class LocalBrainEngine implements BrainEngine {
  constructor(
    private readonly dataSource: BrainDataSource = sqliteDataSource,
    private readonly nowProvider: () => Date = () => new Date()
  ) {}

  async ask(question: string): Promise<BrainAnswer> {
    const trimmed = question.trim();
    const intent = detectIntent(trimmed);

    if (intent.kind === 'recent') {
      const days = intent.days ?? 7;
      const items = await this.dataSource.getRecent(days, intent.type, MAX_RESULTS);
      if (items.length === 0) {
        return {
          intent,
          items: [],
          summary: `No ${typeWord(intent.type, 2)} saved in the last ${days} ${days === 1 ? 'day' : 'days'}. Try a prompt chip like 'Top YouTube saves'.`,
        };
      }
      const label = typeWord(intent.type, items.length);
      const dayLabel = days === 1 ? '24 hours' : `${days} days`;
      return {
        intent,
        items,
        summary: `Found ${items.length} recent ${label} from the last ${dayLabel}.`,
      };
    }

    if (intent.kind === 'top') {
      const { tag, items } = await this.dataSource.getTopTagCluster(
        intent.type,
        MAX_RESULTS
      );
      if (items.length === 0) {
        return {
          intent,
          items: [],
          summary: `No ${typeWord(intent.type, 2)} found yet. Try saving a few items or tapping 'Recent notes'.`,
        };
      }
      const label = typeWord(intent.type, items.length);
      const tagPhrase = tag ? ` under #${tag}` : '';
      return {
        intent,
        items,
        summary: `Showing your top ${items.length} ${label}${tagPhrase} (largest tag group, newest first).`,
      };
    }

    if (intent.terms.length === 0) {
      if (intent.type) {
        const items = await this.dataSource.getRecent(3650, intent.type, MAX_RESULTS);
        if (items.length > 0) {
          return {
            intent,
            items,
            summary: `Found ${items.length} saved ${typeWord(intent.type, items.length)}.`,
          };
        }
      }
      return {
        intent,
        items: [],
        summary:
          "I couldn't find anything matching that. Try a quick prompt like 'Recent YouTube saves' or 'Top YouTube saves'.",
      };
    }

    const candidates = await this.dataSource.searchCandidates(
      intent.terms,
      intent.type,
      CANDIDATE_LIMIT
    );
    const nowMs = this.nowProvider().getTime();

    const ranked = candidates
      .map((item) => ({
        item,
        score: scoreItem(item, intent.terms, intent.type, nowMs),
      }))
      .filter((entry) => entry.score > 0)
      .sort((a, b) => {
        if (b.score !== a.score) {
          return b.score - a.score;
        }
        return b.item.createdAt.localeCompare(a.item.createdAt);
      })
      .slice(0, MAX_RESULTS)
      .map((entry) => entry.item);

    if (ranked.length === 0) {
      return {
        intent,
        items: [],
        summary: `No matches for "${intent.terms.join(' ')}". Try 'Recent YouTube saves' or 'Recent notes' instead.`,
      };
    }

    const label = typeWord(intent.type, ranked.length);
    const termSummary =
      intent.terms.length === 1
        ? `'${intent.terms[0]}'`
        : `'${intent.terms.join(' ')}'`;

    return {
      intent,
      items: ranked,
      summary: `Found ${ranked.length} ${label} mentioning ${termSummary}.`,
    };
  }
}

// Future LLM integration:
// export class LlmBrainEngine implements BrainEngine {
//   constructor(private readonly retriever = new LocalBrainEngine()) {}
//   async ask(question: string): Promise<BrainAnswer> {
//     const local = await this.retriever.ask(question);
//     // Pass `local.items` as grounded context to an LLM to synthesize `summary`.
//     return local;
//   }
// }

export const brain: BrainEngine = new LocalBrainEngine();
