import React, { createContext, useCallback, useContext, useState } from 'react';

interface RefreshContextValue {
  version: number;
  bump: () => void;
}

const RefreshContext = createContext<RefreshContextValue | null>(null);

export function RefreshSignalProvider({ children }: { children: React.ReactNode }) {
  const [version, setVersion] = useState(0);

  const bump = useCallback(() => {
    setVersion((prev) => prev + 1);
  }, []);

  return (
    <RefreshContext.Provider value={{ version, bump }}>
      {children}
    </RefreshContext.Provider>
  );
}

export function useRefreshSignal(): RefreshContextValue {
  const ctx = useContext(RefreshContext);
  if (!ctx) {
    throw new Error('useRefreshSignal must be used inside RefreshSignalProvider');
  }
  return ctx;
}
