import { ShareIntentProvider, useShareIntentContext } from 'expo-share-intent';
import { Stack, router } from 'expo-router';
import * as SplashScreen from 'expo-splash-screen';
import { StatusBar } from 'expo-status-bar';
import React, { useEffect, useRef } from 'react';
import { ActivityIndicator, AppState, Platform, StyleSheet, Text, View } from 'react-native';
import { SafeAreaProvider } from 'react-native-safe-area-context';

import { ToastHost, showToast } from '../components/Toast';
import { isAutoScreenshotEnabled } from '../db/settingsRepo';
import { useDbReady } from '../hooks/useDbReady';
import { RefreshSignalProvider, useRefreshSignal } from '../hooks/useRefreshSignal';
import {
  ScreenshotSyncResult,
  subscribeToScreenshotChanges,
  syncScreenshots,
} from '../services/screenshotWatcher';
import { getShareIntentKey, handleShareIntent } from '../services/shareIntentHandler';
import { colors, spacing, typography } from '../theme/tokens';

void SplashScreen.preventAutoHideAsync();

function formatSyncToast(result: ScreenshotSyncResult): void {
  if (result.isFirstBaseline) {
    showToast('Screenshot sync is on — new screenshots will appear here.', 'info');
  } else if (result.added > 0) {
    const plural = result.added === 1 ? 'screenshot' : 'screenshots';
    showToast(`Added ${result.added} new ${plural}`, 'success');
  }
}

function AppShell({ dbReady }: { dbReady: boolean }) {
  const { version, bump } = useRefreshSignal();
  const { hasShareIntent, shareIntent, resetShareIntent } = useShareIntentContext();
  const lastHandledIntentRef = useRef<string | null>(null);

  // Process incoming OS share intents as soon as DB is ready
  useEffect(() => {
    if (!dbReady || !hasShareIntent) {
      return;
    }

    const intentKey = getShareIntentKey(shareIntent);
    if (intentKey && lastHandledIntentRef.current === intentKey) {
      return;
    }
    lastHandledIntentRef.current = intentKey || '__empty__';

    void (async () => {
      try {
        const result = await handleShareIntent(shareIntent, bump);
        if (result.status === 'saved') {
          showToast('Auto-saved to Second Brain', 'success');
        } else if (result.status === 'duplicate') {
          showToast('Already in your Second Brain', 'info');
        }
        router.navigate('/');
      } catch (err) {
        console.warn('Share intent handling error:', err);
        showToast("Couldn't save — try again", 'error');
      } finally {
        resetShareIntent();
        setTimeout(() => {
          lastHandledIntentRef.current = null;
        }, 500);
      }
    })();
  }, [bump, dbReady, hasShareIntent, resetShareIntent, shareIntent]);

  // Screenshot sync on DB ready, AppState -> active, and while active when enabled
  useEffect(() => {
    if (!dbReady) {
      return;
    }

    let cancelled = false;
    let unsubscribeMedia: (() => void) | null = null;

    const refreshWatcher = async (runSync: boolean) => {
      const enabled = await isAutoScreenshotEnabled();
      if (cancelled) {
        return;
      }

      if (!enabled) {
        unsubscribeMedia?.();
        unsubscribeMedia = null;
        return;
      }

      if (!unsubscribeMedia) {
        unsubscribeMedia = subscribeToScreenshotChanges((res) => {
          formatSyncToast(res);
        }, bump);
      }

      if (runSync) {
        const result = await syncScreenshots(bump);
        if (!cancelled) {
          formatSyncToast(result);
        }
      }
    };

    void refreshWatcher(true);

    const appStateSub = AppState.addEventListener('change', (nextState) => {
      if (nextState === 'active') {
        void refreshWatcher(true);
      } else {
        unsubscribeMedia?.();
        unsubscribeMedia = null;
      }
    });

    return () => {
      cancelled = true;
      appStateSub.remove();
      unsubscribeMedia?.();
      unsubscribeMedia = null;
    };
  }, [bump, dbReady, version]);

  return (
    <Stack
      screenOptions={{
        headerStyle: { backgroundColor: colors.surface },
        headerTintColor: colors.text,
        headerShadowVisible: false,
        contentStyle: { backgroundColor: colors.background },
      }}
    >
      <Stack.Screen name="(tabs)" options={{ headerShown: false }} />
      <Stack.Screen
        name="capture"
        options={{
          title: 'Capture',
          presentation: Platform.OS === 'ios' ? 'formSheet' : 'modal',
          sheetAllowedDetents: [0.85],
          sheetGrabberVisible: true,
        }}
      />
      <Stack.Screen
        name="settings"
        options={{
          title: 'Settings',
          presentation: 'modal',
        }}
      />
    </Stack>
  );
}

export default function RootLayout() {
  const { ready, error } = useDbReady();

  useEffect(() => {
    if (ready || error) {
      void SplashScreen.hideAsync();
    }
  }, [error, ready]);

  return (
    <SafeAreaProvider>
      <StatusBar style="dark" />
      <ShareIntentProvider>
        <RefreshSignalProvider>
          {error ? (
            <View style={styles.center}>
              <Text style={styles.errorTitle}>Unable to open local database</Text>
              <Text style={styles.errorText}>{error.message}</Text>
            </View>
          ) : !ready ? (
            <View style={styles.center}>
              <ActivityIndicator size="large" color={colors.primary} />
              <Text style={styles.loadingText}>Opening Second Brain…</Text>
            </View>
          ) : (
            <AppShell dbReady={ready} />
          )}
          <ToastHost />
        </RefreshSignalProvider>
      </ShareIntentProvider>
    </SafeAreaProvider>
  );
}

const styles = StyleSheet.create({
  center: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: colors.background,
    padding: spacing.xl,
    gap: spacing.md,
  },
  loadingText: {
    ...typography.body,
    color: colors.textMuted,
  },
  errorTitle: {
    ...typography.section,
    color: colors.danger,
  },
  errorText: {
    ...typography.caption,
    textAlign: 'center',
  },
});
