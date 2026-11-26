import type { BrainDataSource, Item, ItemType } from '../src/domain/types';
import { LocalBrainEngine, detectIntent } from '../src/services/brainQuery';

function makeItem(overrides: Partial<Item> & Pick<Item, 'id' | 'type' | 'title'>): Item {
  return {
    content: overrides.content ?? overrides.title,
    tag: overrides.tag ?? 'Note',
    source: overrides.source ?? 'manual',
    sourceRef: overrides.sourceRef ?? null,
    createdAt: overrides.createdAt ?? '2026-11-24T12:00:00.000Z',
    updatedAt: overrides.updatedAt ?? '2026-11-24T12:00:00.000Z',
    ...overrides,
  };
}

function createFakeDataSource(items: Item[]): BrainDataSource {
  return {
    async getRecent(days: number, type?: ItemType, limit = 20) {
      const cutoff = new Date('2026-11-25T12:00:00.000Z').getTime() - days * 86_400_000;
      return items
        .filter(
          (i) =>
            new Date(i.createdAt).getTime() >= cutoff &&
            (!type || i.type === type)
        )
        .slice(0, limit);
    },
    async getTopTagCluster(type?: ItemType, limit = 20) {
      const scoped = items.filter((i) => !type || i.type === type);
      const counts = new Map<string, number>();
      for (const item of scoped) {
        if (!item.tag) continue;
        counts.set(item.tag, (counts.get(item.tag) ?? 0) + 1);
      }
      let topTag: string | null = null;
      let max = 0;
      for (const [tag, count] of counts.entries()) {
        if (count > max) {
          max = count;
          topTag = tag;
        }
      }
      const matched = topTag ? scoped.filter((i) => i.tag === topTag) : scoped;
      return { tag: topTag, items: matched.slice(0, limit) };
    },
    async searchCandidates(terms: string[], type?: ItemType, limit = 200) {
      return items
        .filter((item) => {
          if (type && item.type !== type) {
            return false;
          }
          if (terms.length === 0) {
            return true;
          }
          const hay = `${item.title} ${item.tag} ${
            item.type === 'screenshot' ? '' : item.content
          }`.toLowerCase();
          return terms.some((t) => hay.includes(t));
        })
        .slice(0, limit);
    },
  };
}

describe('brainQuery', () => {
  describe('intent detection', () => {
    it('detects the three quick prompt chips', () => {
      expect(detectIntent('Recent YouTube saves')).toEqual({
        kind: 'recent',
        type: 'youtube',
        days: 7,
      });
      expect(detectIntent('Top YouTube saves')).toEqual({
        kind: 'top',
        type: 'youtube',
      });
      expect(detectIntent('Recent notes')).toEqual({
        kind: 'recent',
        type: 'note',
        days: 7,
      });
    });

    it('detects "notes from last 3 days" as recent note with days = 3', () => {
      expect(detectIntent('notes from last 3 days')).toEqual({
        kind: 'recent',
        type: 'note',
        days: 3,
      });
    });

    it('detects keyword query and strips stopwords', () => {
      expect(detectIntent('What did I save about budget?')).toEqual({
        kind: 'keyword',
        terms: ['budget'],
        type: undefined,
      });
    });
  });

  describe('LocalBrainEngine ranking & results', () => {
    it('ranks a title match above a content-only match', async () => {
      const contentMatch = makeItem({
        id: '1',
        type: 'note',
        title: 'Monthly errands',
        content: 'Need to update the household budget spreadsheet tonight',
        createdAt: '2026-11-25T10:00:00.000Z',
      });
      const titleMatch = makeItem({
        id: '2',
        type: 'note',
        title: '2026 Budget Plan',
        content: 'Track monthly categories and savings targets',
        createdAt: '2026-11-20T10:00:00.000Z',
      });

      const engine = new LocalBrainEngine(
        createFakeDataSource([contentMatch, titleMatch]),
        () => new Date('2026-11-25T12:00:00.000Z')
      );

      const result = await engine.ask('Show my saved notes about budget');
      expect(result.intent.kind).toBe('keyword');
      expect(result.items.map((i) => i.id)).toEqual(['2', '1']);
      expect(result.summary).toContain('2 notes');
    });

    it('returns recent youtube items for "Recent YouTube saves"', async () => {
      const items = [
        makeItem({
          id: 'yt1',
          type: 'youtube',
          title: 'Recent Video',
          createdAt: '2026-11-24T12:00:00.000Z',
        }),
        makeItem({
          id: 'yt2',
          type: 'youtube',
          title: 'Old Video',
          createdAt: '2026-10-01T12:00:00.000Z',
        }),
        makeItem({
          id: 'n1',
          type: 'note',
          title: 'Recent Note',
          createdAt: '2026-11-24T12:00:00.000Z',
        }),
      ];

      const engine = new LocalBrainEngine(
        createFakeDataSource(items),
        () => new Date('2026-11-25T12:00:00.000Z')
      );

      const result = await engine.ask('Recent YouTube saves');
      expect(result.items.map((i) => i.id)).toEqual(['yt1']);
      expect(result.summary).toContain('1 recent YouTube video');
    });
  });
});
