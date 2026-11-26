import { useEffect, useState } from 'react';

import { getDb } from '../db/database';

export function useDbReady(): { ready: boolean; error: Error | null } {
  const [ready, setReady] = useState(false);
  const [error, setError] = useState<Error | null>(null);

  useEffect(() => {
    let active = true;
    getDb()
      .then(() => {
        if (active) {
          setReady(true);
        }
      })
      .catch((err) => {
        if (active) {
          setError(err instanceof Error ? err : new Error(String(err)));
        }
      });

    return () => {
      active = false;
    };
  }, []);

  return { ready, error };
}
