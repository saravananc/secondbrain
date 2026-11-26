export type ItemType = 'screenshot' | 'reel' | 'youtube' | 'note';

export type ItemSource = 'manual' | 'share_sheet' | 'auto_screenshot';

export interface Item {
  id: string;
  type: ItemType;
  title: string;
  content: string;
  tag: string;
  source: ItemSource;
  sourceRef: string | null;
  createdAt: string;
  updatedAt: string;
}

export type NewItem = Omit<Item, 'id' | 'createdAt' | 'updatedAt'> & {
  createdAt?: string;
};

export interface ItemQuery {
  type?: ItemType;
  tag?: string;
  search?: string;
  limit?: number;
  offset?: number;
}

export interface TagCount {
  tag: string;
  count: number;
}

export interface AnalyticsSummary {
  total: number;
  last7Days: number;
  topType: ItemType | null;
  byType: Record<ItemType, number>;
  topTags: TagCount[];
}

export type ToastVariant = 'success' | 'info' | 'error';

export type BrainIntent =
  | { kind: 'recent'; type?: ItemType; days?: number }
  | { kind: 'top'; type?: ItemType }
  | { kind: 'keyword'; terms: string[]; type?: ItemType };

export interface BrainAnswer {
  summary: string;
  items: Item[];
  intent: BrainIntent;
}

export interface BrainEngine {
  ask(question: string): Promise<BrainAnswer>;
}

export interface BrainDataSource {
  getRecent(days: number, type?: ItemType, limit?: number): Promise<Item[]>;
  getTopTagCluster(type?: ItemType, limit?: number): Promise<{ tag: string | null; items: Item[] }>;
  searchCandidates(terms: string[], type?: ItemType, limit?: number): Promise<Item[]>;
}
