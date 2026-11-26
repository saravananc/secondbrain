import { useCallback, useEffect, useState } from 'react';

import { getAnalyticsSummary } from '../db/analyticsRepo';
import type { AnalyticsSummary } from '../domain/types';
import { useRefreshSignal } from './useRefreshSignal';

const EMPTY_SUMMARY: AnalyticsSummary = {
  total: 0,
  last7Days: 0,
  topType: null,
  byType: {
    screenshot: 0,
    reel: 0,
    youtube: 0,
    note: 0,
  },
  topTags: [],
};

export function useAnalytics() {
  const { version } = useRefreshSignal();
  const [summary, setSummary] = useState<AnalyticsSummary>(EMPTY_SUMMARY);
  const [loading, setLoading] = useState(true);

  const reload = useCallback(async () => {
    try {
      const next = await getAnalyticsSummary();
      setSummary(next);
    } catch (err) {
      console.warn('Failed to load analytics summary:', err);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    let active = true;
    getAnalyticsSummary()
      .then((next) => {
        if (active) {
          setSummary(next);
          setLoading(false);
        }
      })
      .catch((err) => {
        console.warn('Failed to load analytics summary:', err);
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [version]);

  return { summary, loading, reload };
}
