import { Ionicons } from '@expo/vector-icons';
import { router, useFocusEffect, useLocalSearchParams } from 'expo-router';
import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
  ActivityIndicator,
  FlatList,
  Pressable,
  RefreshControl,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

import { EmptyState } from '../../components/EmptyState';
import { Fab } from '../../components/Fab';
import { FilterChips } from '../../components/FilterChips';
import { ItemCard } from '../../components/ItemCard';
import { SearchBar } from '../../components/SearchBar';
import { TagChip } from '../../components/TagChip';
import { showToast } from '../../components/Toast';
import { isAutoScreenshotEnabled, setAutoScreenshotEnabled } from '../../db/settingsRepo';
import type { Item, ItemType } from '../../domain/types';
import { useItems } from '../../hooks/useItems';
import { useRefreshSignal } from '../../hooks/useRefreshSignal';
import {
  getPhotoPermissionStatus,
  requestPhotoPermissions,
  syncScreenshots,
} from '../../services/screenshotWatcher';
import { colors, radii, spacing, typography } from '../../theme/tokens';

const VALID_TYPES = new Set<ItemType>(['screenshot', 'reel', 'youtube', 'note']);

export default function LibraryScreen() {
  const insets = useSafeAreaInsets();
  const params = useLocalSearchParams<{ tag?: string; type?: string }>();
  const { version, bump } = useRefreshSignal();

  const [searchInput, setSearchInput] = useState('');
  const [debouncedSearch, setDebouncedSearch] = useState('');
  const [selectedType, setSelectedType] = useState<ItemType | undefined>(undefined);
  const [selectedTag, setSelectedTag] = useState<string | undefined>(undefined);
  const [refreshing, setRefreshing] = useState(false);
  const [syncActive, setSyncActive] = useState(false);

  // Debounce search input by 200 ms
  useEffect(() => {
    const timer = setTimeout(() => {
      setDebouncedSearch(searchInput.trim());
    }, 200);
    return () => clearTimeout(timer);
  }, [searchInput]);

  // Apply deep-link / Insights tag or type params when navigated with query params
  const paramKey = `${typeof params.tag === 'string' ? params.tag : ''}|${
    typeof params.type === 'string' ? params.type : ''
  }`;
  const [lastParamKey, setLastParamKey] = useState('');
  if (paramKey !== lastParamKey) {
    setLastParamKey(paramKey);
    if (typeof params.tag === 'string' && params.tag.length > 0) {
      setSelectedTag(params.tag);
      setSelectedType(undefined);
    }
    if (typeof params.type === 'string' && VALID_TYPES.has(params.type as ItemType)) {
      setSelectedType(params.type as ItemType);
      if (!params.tag) {
        setSelectedTag(undefined);
      }
    }
  }

  // Track whether screenshot sync is both enabled and permitted for the header badge
  useEffect(() => {
    let active = true;
    void (async () => {
      const [enabled, perm] = await Promise.all([
        isAutoScreenshotEnabled(),
        getPhotoPermissionStatus(),
      ]);
      if (active) {
        setSyncActive(enabled && perm.granted);
      }
    })();
    return () => {
      active = false;
    };
  }, [version]);

  const filters = useMemo(
    () => ({
      type: selectedType,
      tag: selectedTag,
      search: debouncedSearch || undefined,
    }),
    [debouncedSearch, selectedTag, selectedType]
  );

  const {
    items,
    totalCount,
    byType,
    loading,
    loadingMore,
    reload,
    loadMore,
    handleDelete,
  } = useItems(filters);

  useFocusEffect(
    useCallback(() => {
      void reload();
    }, [reload])
  );

  const handleRefresh = useCallback(async () => {
    setRefreshing(true);
    try {
      const syncResult = await syncScreenshots(bump);
      if (syncResult.added > 0) {
        const plural = syncResult.added === 1 ? 'screenshot' : 'screenshots';
        showToast(`Added ${syncResult.added} new ${plural}`, 'success');
      }
      await reload();
    } finally {
      setRefreshing(false);
    }
  }, [bump, reload]);

  const handleClearFilters = useCallback(() => {
    setSearchInput('');
    setDebouncedSearch('');
    setSelectedType(undefined);
    setSelectedTag(undefined);
    router.setParams({ tag: undefined, type: undefined });
  }, []);

  const handleClearTag = useCallback(() => {
    setSelectedTag(undefined);
    router.setParams({ tag: undefined });
  }, []);

  const handleEnableScreenshotSync = useCallback(async () => {
    const perm = await requestPhotoPermissions();
    if (perm.granted) {
      await setAutoScreenshotEnabled(true);
      const res = await syncScreenshots(bump);
      if (res.isFirstBaseline) {
        showToast('Screenshot sync is on — new screenshots will appear here.', 'info');
      } else if (res.added > 0) {
        showToast(`Added ${res.added} new screenshot(s)`, 'success');
      }
      bump();
    } else {
      showToast('Photo permission required for screenshot sync', 'error');
      router.push('/settings');
    }
  }, [bump]);

  const hasActiveFilters = Boolean(
    selectedType || selectedTag || debouncedSearch
  );

  const renderItem = useCallback(
    ({ item }: { item: Item }) => (
      <ItemCard
        item={item}
        onDelete={(target) => void handleDelete(target)}
        onPressTag={(tag) => {
          setSelectedTag(tag);
          router.setParams({ tag });
        }}
      />
    ),
    [handleDelete]
  );

  return (
    <View style={[styles.screen, { paddingTop: insets.top }]}>
      <View style={styles.header}>
        <View>
          <Text style={styles.title}>Library</Text>
          <Text style={styles.subtitle}>{totalCount} saved</Text>
        </View>
        <Pressable
          onPress={() => router.push('/settings')}
          accessibilityRole="button"
          accessibilityLabel="Screenshot sync and settings"
          style={({ pressed }) => [
            styles.settingsBtn,
            syncActive && styles.settingsBtnActive,
            pressed && styles.pressed,
          ]}
        >
          <Ionicons
            name={syncActive ? 'images' : 'images-outline'}
            size={20}
            color={syncActive ? colors.primary : colors.textMuted}
          />
          <View
            style={[
              styles.syncDot,
              { backgroundColor: syncActive ? colors.success : colors.border },
            ]}
          />
        </Pressable>
      </View>

      <View style={styles.searchWrap}>
        <SearchBar value={searchInput} onChangeText={setSearchInput} />
      </View>

      {selectedTag ? (
        <View style={styles.controlsRow}>
          <TagChip
            tag={selectedTag}
            active
            removable
            onPress={handleClearTag}
          />
        </View>
      ) : null}

      <View style={styles.chipsWrap}>
        <FilterChips
          selectedType={selectedType}
          onSelectType={(type) => {
            setSelectedType(type);
            router.setParams({ type: type ?? undefined });
          }}
          totalCount={totalCount}
          byType={byType}
        />
      </View>

      <FlatList
        data={items}
        keyExtractor={(item) => item.id}
        renderItem={renderItem}
        initialNumToRender={10}
        contentContainerStyle={[
          styles.listContent,
          { paddingBottom: Math.max(insets.bottom, spacing.md) + 84 },
        ]}
        ItemSeparatorComponent={() => <View style={styles.separator} />}
        onEndReached={() => void loadMore()}
        onEndReachedThreshold={0.4}
        refreshControl={
          <RefreshControl
            refreshing={refreshing}
            onRefresh={() => void handleRefresh()}
            tintColor={colors.primary}
          />
        }
        ListFooterComponent={
          loadingMore ? (
            <View style={styles.footerLoader}>
              <ActivityIndicator size="small" color={colors.primary} />
            </View>
          ) : undefined
        }
        ListEmptyComponent={
          loading ? (
            <View style={styles.footerLoader}>
              <ActivityIndicator size="small" color={colors.primary} />
            </View>
          ) : (
            <EmptyState
              hasActiveFilters={hasActiveFilters}
              onClearFilters={handleClearFilters}
              showScreenshotCta={!syncActive}
              onEnableScreenshotSync={() => void handleEnableScreenshotSync()}
              onOpenCapture={() => router.push('/capture')}
            />
          )
        }
      />

      <Fab
        onPress={() => router.push('/capture')}
        bottomOffset={spacing.lg}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  screen: {
    flex: 1,
    backgroundColor: colors.background,
  },
  header: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingHorizontal: spacing.lg,
    paddingTop: spacing.md,
    paddingBottom: spacing.sm,
  },
  title: {
    ...typography.title,
  },
  subtitle: {
    ...typography.caption,
    fontSize: 13,
    marginTop: 2,
  },
  settingsBtn: {
    minWidth: 44,
    minHeight: 44,
    borderRadius: radii.chip,
    backgroundColor: colors.surface,
    borderWidth: 1,
    borderColor: colors.border,
    alignItems: 'center',
    justifyContent: 'center',
  },
  settingsBtnActive: {
    backgroundColor: colors.primarySoft,
    borderColor: colors.primary,
  },
  syncDot: {
    position: 'absolute',
    top: 9,
    right: 9,
    width: 8,
    height: 8,
    borderRadius: 4,
  },
  searchWrap: {
    paddingHorizontal: spacing.lg,
    marginBottom: spacing.sm,
  },
  controlsRow: {
    flexDirection: 'row',
    alignItems: 'center',
    flexWrap: 'wrap',
    gap: spacing.sm,
    paddingHorizontal: spacing.lg,
    marginBottom: spacing.xs,
  },
  chipsWrap: {
    marginBottom: spacing.xs,
  },
  listContent: {
    paddingHorizontal: spacing.lg,
    paddingTop: spacing.sm,
  },
  separator: {
    height: spacing.md,
  },
  footerLoader: {
    paddingVertical: spacing.xl,
    alignItems: 'center',
  },
  pressed: {
    opacity: 0.78,
  },
});
