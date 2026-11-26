import * as Haptics from 'expo-haptics';
import { useCallback, useEffect, useRef, useState } from 'react';

import { showToast } from '../components/Toast';
import { deleteItem, getItems, getTypeCounts } from '../db/itemsRepo';
import type { Item, ItemQuery, ItemType } from '../domain/types';
import { useRefreshSignal } from './useRefreshSignal';

const PAGE_SIZE = 50;

const EMPTY_BY_TYPE: Record<ItemType, number> = {
  screenshot: 0,
  reel: 0,
  youtube: 0,
  note: 0,
};

export function useItems(filters: Omit<ItemQuery, 'limit' | 'offset'>) {
  const { version, bump } = useRefreshSignal();
  const [items, setItems] = useState<Item[]>([]);
  const [totalCount, setTotalCount] = useState(0);
  const [byType, setByType] = useState<Record<ItemType, number>>(EMPTY_BY_TYPE);
  const [loading, setLoading] = useState(true);
  const [loadingMore, setLoadingMore] = useState(false);
  const [hasMore, setHasMore] = useState(false);
  const requestIdRef = useRef(0);

  const loadInitial = useCallback(async () => {
    const reqId = ++requestIdRef.current;
    try {
      const [fetched, counts] = await Promise.all([
        getItems({ ...filters, limit: PAGE_SIZE, offset: 0 }),
        getTypeCounts(),
      ]);
      if (reqId !== requestIdRef.current) {
        return;
      }
      setItems(fetched);
      setHasMore(fetched.length === PAGE_SIZE);
      setTotalCount(counts.total);
      setByType(counts.byType);
    } catch (err) {
      console.warn('Failed to load items:', err);
    } finally {
      if (reqId === requestIdRef.current) {
        setLoading(false);
      }
    }
  }, [filters]);

  useEffect(() => {
    let active = true;
    const reqId = ++requestIdRef.current;
    Promise.all([
      getItems({ ...filters, limit: PAGE_SIZE, offset: 0 }),
      getTypeCounts(),
    ])
      .then(([fetched, counts]) => {
        if (!active || reqId !== requestIdRef.current) {
          return;
        }
        setItems(fetched);
        setHasMore(fetched.length === PAGE_SIZE);
        setTotalCount(counts.total);
        setByType(counts.byType);
      })
      .catch((err) => {
        console.warn('Failed to load items:', err);
      })
      .finally(() => {
        if (active && reqId === requestIdRef.current) {
          setLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, [filters, version]);

  const loadMore = useCallback(async () => {
    if (loading || loadingMore || !hasMore) {
      return;
    }
    setLoadingMore(true);
    const reqId = requestIdRef.current;
    try {
      const next = await getItems({
        ...filters,
        limit: PAGE_SIZE,
        offset: items.length,
      });
      if (reqId !== requestIdRef.current) {
        return;
      }
      setItems((prev) => {
        const existingIds = new Set(prev.map((i) => i.id));
        const uniqueNext = next.filter((i) => !existingIds.has(i.id));
        return [...prev, ...uniqueNext];
      });
      setHasMore(next.length === PAGE_SIZE);
    } catch (err) {
      console.warn('Failed to paginate items:', err);
    } finally {
      setLoadingMore(false);
    }
  }, [filters, hasMore, items.length, loading, loadingMore]);

  const handleDelete = useCallback(
    async (target: Item) => {
      try {
        await deleteItem(target.id);
        await Haptics.impactAsync(Haptics.ImpactFeedbackStyle.Light).catch(() => {});
        showToast('Deleted', 'info');
        bump();
      } catch {
        showToast('Failed to delete item', 'error');
      }
    },
    [bump]
  );

  return {
    items,
    totalCount,
    byType,
    loading,
    loadingMore,
    hasMore,
    reload: loadInitial,
    loadMore,
    handleDelete,
  };
}
