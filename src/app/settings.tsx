import { Ionicons } from '@expo/vector-icons';
import * as MediaLibrary from 'expo-media-library';
import React, { useCallback, useEffect, useState } from 'react';
import {
  Linking,
  Platform,
  Pressable,
  ScrollView,
  StyleSheet,
  Switch,
  Text,
  View,
} from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

import { showToast } from '../components/Toast';
import {
  getLastScreenshotSyncAt,
  isAutoScreenshotEnabled,
  setAutoScreenshotEnabled,
} from '../db/settingsRepo';
import { formatRelativeTime } from '../domain/format';
import { useRefreshSignal } from '../hooks/useRefreshSignal';
import {
  getPhotoPermissionStatus,
  requestPhotoPermissions,
  syncScreenshots,
} from '../services/screenshotWatcher';
import { cardShadow, colors, radii, spacing, typography } from '../theme/tokens';

export default function SettingsScreen() {
  const insets = useSafeAreaInsets();
  const { bump } = useRefreshSignal();

  const [enabled, setEnabled] = useState(true);
  const [permission, setPermission] =
    useState<MediaLibrary.PermissionResponse | null>(null);
  const [lastSyncAt, setLastSyncAt] = useState<string | null>(null);
  const [syncing, setSyncing] = useState(false);

  const loadState = useCallback(async () => {
    const [isOn, perm, lastSync] = await Promise.all([
      isAutoScreenshotEnabled(),
      getPhotoPermissionStatus(),
      getLastScreenshotSyncAt(),
    ]);
    setEnabled(isOn);
    setPermission(perm);
    setLastSyncAt(lastSync);
  }, []);

  useEffect(() => {
    let active = true;
    Promise.all([
      isAutoScreenshotEnabled(),
      getPhotoPermissionStatus(),
      getLastScreenshotSyncAt(),
    ])
      .then(([isOn, perm, lastSync]) => {
        if (!active) {
          return;
        }
        setEnabled(isOn);
        setPermission(perm);
        setLastSyncAt(lastSync);
      })
      .catch((err) => {
        console.warn('Failed to load settings:', err);
      });
    return () => {
      active = false;
    };
  }, []);

  const handleToggle = async (nextValue: boolean) => {
    if (!nextValue) {
      await setAutoScreenshotEnabled(false);
      setEnabled(false);
      bump();
      showToast('Screenshot sync paused', 'info');
      return;
    }

    const currentPerm = await getPhotoPermissionStatus();
    const finalPerm = currentPerm.granted
      ? currentPerm
      : await requestPhotoPermissions();
    setPermission(finalPerm);

    if (!finalPerm.granted) {
      await setAutoScreenshotEnabled(false);
      setEnabled(false);
      bump();
      showToast('Photo permission denied', 'error');
      return;
    }

    await setAutoScreenshotEnabled(true);
    setEnabled(true);
    setSyncing(true);
    try {
      const result = await syncScreenshots(bump);
      if (result.isFirstBaseline) {
        showToast(
          'Screenshot sync is on — new screenshots will appear here.',
          'info'
        );
      } else if (result.added > 0) {
        const plural = result.added === 1 ? 'screenshot' : 'screenshots';
        showToast(`Added ${result.added} new ${plural}`, 'success');
      }
      bump();
      await loadState();
    } finally {
      setSyncing(false);
    }
  };

  const handleSyncNow = async () => {
    if (syncing) {
      return;
    }
    setSyncing(true);
    try {
      const currentPerm = await getPhotoPermissionStatus();
      setPermission(currentPerm);
      if (!currentPerm.granted) {
        const req = await requestPhotoPermissions();
        setPermission(req);
        if (!req.granted) {
          showToast('Enable photo access to sync screenshots', 'error');
          return;
        }
      }
      if (!enabled) {
        await setAutoScreenshotEnabled(true);
        setEnabled(true);
      }
      const res = await syncScreenshots(bump);
      if (res.isFirstBaseline) {
        showToast(
          'Screenshot sync is on — new screenshots will appear here.',
          'info'
        );
      } else if (res.added > 0) {
        const plural = res.added === 1 ? 'screenshot' : 'screenshots';
        showToast(`Added ${res.added} new ${plural}`, 'success');
      } else {
        showToast('Already up to date', 'info');
      }
      await loadState();
    } finally {
      setSyncing(false);
    }
  };

  const permissionLabel = (() => {
    if (!permission) {
      return 'Checking…';
    }
    if (permission.granted && permission.accessPrivileges === 'limited') {
      return 'Limited access (selected photos only)';
    }
    if (permission.granted) {
      return 'Granted (photos only)';
    }
    if (permission.status === 'denied') {
      return 'Denied';
    }
    return 'Not requested yet';
  })();

  const lastSyncLabel = lastSyncAt
    ? `${formatRelativeTime(lastSyncAt)} (${new Date(lastSyncAt).toLocaleString()})`
    : 'Never synced';

  return (
    <ScrollView
      style={styles.screen}
      contentContainerStyle={[
        styles.container,
        { paddingBottom: Math.max(insets.bottom, spacing.xl) },
      ]}
    >
      <View style={styles.card}>
        <View style={styles.rowBetween}>
          <View style={styles.rowTextWrap}>
            <Text style={styles.cardTitle}>Automatic Screenshot Sync</Text>
            <Text style={styles.cardSubtitle}>
              Imports new screenshots when you open or return to Second Brain.
            </Text>
          </View>
          <Switch
            value={enabled && Boolean(permission?.granted)}
            onValueChange={(val) => void handleToggle(val)}
            trackColor={{ false: colors.border, true: colors.primary }}
            thumbColor="#FFFFFF"
            accessibilityLabel="Toggle automatic screenshot sync"
          />
        </View>

        <View style={styles.divider} />

        <View style={styles.metaRow}>
          <Text style={styles.metaLabel}>Photo permission</Text>
          <Text style={styles.metaValue}>{permissionLabel}</Text>
        </View>

        <View style={styles.metaRow}>
          <Text style={styles.metaLabel}>Last sync</Text>
          <Text style={styles.metaValue}>{lastSyncLabel}</Text>
        </View>

        {permission?.granted && permission.accessPrivileges === 'limited' ? (
          <View style={styles.noticeBox}>
            <Ionicons name="information-circle" size={18} color={colors.primary} />
            <Text style={styles.noticeText}>
              You granted limited photo access. Second Brain can only sync screenshots
              you make visible to the app.
            </Text>
            {Platform.OS === 'ios' ? (
              <Pressable
                onPress={() => void MediaLibrary.presentPermissionsPicker(['photo'])}
                accessibilityRole="button"
                accessibilityLabel="Select more photos"
                style={styles.inlineLinkBtn}
              >
                <Text style={styles.inlineLinkText}>Choose allowed photos</Text>
              </Pressable>
            ) : null}
          </View>
        ) : null}

        {permission && !permission.granted && permission.status === 'denied' ? (
          <Pressable
            onPress={() => void Linking.openSettings()}
            accessibilityRole="button"
            accessibilityLabel="Open system settings"
            style={({ pressed }) => [
              styles.secondaryBtn,
              pressed && styles.pressed,
            ]}
          >
            <Ionicons name="settings-outline" size={18} color={colors.primary} />
            <Text style={styles.secondaryBtnText}>Open System Settings</Text>
          </Pressable>
        ) : null}

        <Pressable
          onPress={() => void handleSyncNow()}
          disabled={syncing}
          accessibilityRole="button"
          accessibilityLabel="Sync screenshots now"
          style={({ pressed }) => [
            styles.primaryBtn,
            syncing && styles.disabled,
            pressed && styles.pressed,
          ]}
        >
          <Ionicons name="sync-outline" size={18} color="#FFFFFF" />
          <Text style={styles.primaryBtnText}>
            {syncing ? 'Syncing…' : 'Sync now'}
          </Text>
        </Pressable>
      </View>

      <View style={styles.card}>
        <Text style={styles.cardTitle}>How local storage works</Text>
        <Text style={styles.cardSubtitle}>
          All notes, links, and copied screenshots live privately on your device in
          SQLite and app document storage. Uninstalling the app deletes everything.
        </Text>
      </View>
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  screen: {
    flex: 1,
    backgroundColor: colors.background,
  },
  container: {
    padding: spacing.lg,
    gap: spacing.lg,
  },
  card: {
    backgroundColor: colors.surface,
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: radii.card,
    padding: spacing.lg,
    gap: spacing.md,
    ...cardShadow,
  },
  rowBetween: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: spacing.md,
  },
  rowTextWrap: {
    flex: 1,
    gap: 4,
  },
  cardTitle: {
    ...typography.section,
  },
  cardSubtitle: {
    ...typography.body,
    color: colors.textMuted,
    fontSize: 14,
  },
  divider: {
    height: 1,
    backgroundColor: colors.border,
  },
  metaRow: {
    gap: 2,
  },
  metaLabel: {
    ...typography.caption,
  },
  metaValue: {
    ...typography.body,
    fontSize: 14,
    fontWeight: '500',
  },
  noticeBox: {
    backgroundColor: colors.primarySoft,
    borderRadius: radii.button,
    padding: spacing.md,
    gap: spacing.xs,
  },
  noticeText: {
    ...typography.caption,
    fontSize: 13,
    color: colors.text,
    lineHeight: 18,
  },
  inlineLinkBtn: {
    minHeight: 36,
    justifyContent: 'center',
  },
  inlineLinkText: {
    fontSize: 13,
    fontWeight: '600',
    color: colors.primary,
  },
  primaryBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: spacing.sm,
    backgroundColor: colors.primary,
    borderRadius: radii.button,
    minHeight: 46,
  },
  primaryBtnText: {
    color: '#FFFFFF',
    fontSize: 15,
    fontWeight: '600',
  },
  secondaryBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: spacing.sm,
    backgroundColor: colors.primarySoft,
    borderRadius: radii.button,
    minHeight: 46,
  },
  secondaryBtnText: {
    color: colors.primary,
    fontSize: 15,
    fontWeight: '600',
  },
  disabled: {
    opacity: 0.6,
  },
  pressed: {
    opacity: 0.8,
  },
});
