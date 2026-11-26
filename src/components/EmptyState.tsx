import { Ionicons } from '@expo/vector-icons';
import React from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';

import { colors, radii, spacing, typography } from '../theme/tokens';

interface EmptyStateProps {
  hasActiveFilters: boolean;
  onClearFilters?: () => void;
  showScreenshotCta?: boolean;
  onEnableScreenshotSync?: () => void;
  onOpenCapture?: () => void;
}

export function EmptyState({
  hasActiveFilters,
  onClearFilters,
  showScreenshotCta = false,
  onEnableScreenshotSync,
  onOpenCapture,
}: EmptyStateProps) {
  if (hasActiveFilters) {
    return (
      <View style={styles.container}>
        <View style={styles.iconCircle}>
          <Ionicons name="search-outline" size={28} color={colors.primary} />
        </View>
        <Text style={styles.title}>No matches</Text>
        <Text style={styles.body}>
          No saved items match your current search or filters.
        </Text>
        {onClearFilters ? (
          <Pressable
            onPress={onClearFilters}
            accessibilityRole="button"
            accessibilityLabel="Clear filters"
            style={({ pressed }) => [styles.primaryBtn, pressed && styles.pressed]}
          >
            <Text style={styles.primaryBtnText}>Clear filters</Text>
          </Pressable>
        ) : null}
      </View>
    );
  }

  return (
    <View style={styles.container}>
      <View style={styles.iconCircle}>
        <Ionicons name="sparkles-outline" size={28} color={colors.primary} />
      </View>
      <Text style={styles.title}>Your Second Brain is empty</Text>
      <Text style={styles.body}>
        Save things without friction using any of these three paths:
      </Text>
      <View style={styles.list}>
        <Text style={styles.bullet}>
          1. Share YouTube links, Instagram Reels, text, or images directly from the OS share sheet.
        </Text>
        <Text style={styles.bullet}>
          2. Turn on automatic screenshot sync to capture new screenshots when you open the app.
        </Text>
        <Text style={styles.bullet}>
          3. Tap + Capture below to paste a link, write a note, or pick an image.
        </Text>
      </View>

      <View style={styles.actions}>
        {showScreenshotCta && onEnableScreenshotSync ? (
          <Pressable
            onPress={onEnableScreenshotSync}
            accessibilityRole="button"
            accessibilityLabel="Turn on screenshot sync"
            style={({ pressed }) => [styles.secondaryBtn, pressed && styles.pressed]}
          >
            <Ionicons name="images-outline" size={16} color={colors.primary} />
            <Text style={styles.secondaryBtnText}>Turn on screenshot sync</Text>
          </Pressable>
        ) : null}
        {onOpenCapture ? (
          <Pressable
            onPress={onOpenCapture}
            accessibilityRole="button"
            accessibilityLabel="Open manual capture"
            style={({ pressed }) => [styles.primaryBtn, pressed && styles.pressed]}
          >
            <Ionicons name="add" size={18} color="#FFFFFF" />
            <Text style={styles.primaryBtnText}>Capture something</Text>
          </Pressable>
        ) : null}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: spacing.xl,
    paddingVertical: spacing.xxl * 1.5,
  },
  iconCircle: {
    width: 56,
    height: 56,
    borderRadius: 28,
    backgroundColor: colors.primarySoft,
    alignItems: 'center',
    justifyContent: 'center',
    marginBottom: spacing.md,
  },
  title: {
    ...typography.section,
    textAlign: 'center',
    marginBottom: spacing.xs,
  },
  body: {
    ...typography.body,
    color: colors.textMuted,
    textAlign: 'center',
    marginBottom: spacing.md,
  },
  list: {
    width: '100%',
    gap: spacing.sm,
    marginBottom: spacing.lg,
  },
  bullet: {
    ...typography.caption,
    fontSize: 13,
    lineHeight: 19,
    color: colors.textMuted,
  },
  actions: {
    gap: spacing.sm,
    alignItems: 'center',
  },
  primaryBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    backgroundColor: colors.primary,
    paddingHorizontal: spacing.lg,
    borderRadius: radii.button,
    minHeight: 44,
    justifyContent: 'center',
  },
  primaryBtnText: {
    color: '#FFFFFF',
    fontSize: 15,
    fontWeight: '600',
  },
  secondaryBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    backgroundColor: colors.primarySoft,
    paddingHorizontal: spacing.lg,
    borderRadius: radii.button,
    minHeight: 44,
    justifyContent: 'center',
  },
  secondaryBtnText: {
    color: colors.primary,
    fontSize: 15,
    fontWeight: '600',
  },
  pressed: {
    opacity: 0.82,
  },
});
