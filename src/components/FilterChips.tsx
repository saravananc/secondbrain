import React from 'react';
import { Pressable, ScrollView, StyleSheet, Text } from 'react-native';

import type { ItemType } from '../domain/types';
import { colors, radii, spacing } from '../theme/tokens';

interface FilterChipsProps {
  selectedType: ItemType | undefined;
  onSelectType: (type: ItemType | undefined) => void;
  totalCount: number;
  byType: Record<ItemType, number>;
}

const CHIPS: { key: ItemType | 'all'; label: string }[] = [
  { key: 'all', label: 'All' },
  { key: 'screenshot', label: 'Screenshots' },
  { key: 'reel', label: 'Reels' },
  { key: 'youtube', label: 'YouTube' },
  { key: 'note', label: 'Notes' },
];

export function FilterChips({
  selectedType,
  onSelectType,
  totalCount,
  byType,
}: FilterChipsProps) {
  return (
    <ScrollView
      horizontal
      showsHorizontalScrollIndicator={false}
      contentContainerStyle={styles.container}
    >
      {CHIPS.map((chip) => {
        const isAll = chip.key === 'all';
        const isActive = isAll ? selectedType === undefined : selectedType === chip.key;
        const count = isAll ? totalCount : byType[chip.key as ItemType];

        return (
          <Pressable
            key={chip.key}
            onPress={() =>
              onSelectType(isAll ? undefined : (chip.key as ItemType))
            }
            accessibilityRole="button"
            accessibilityState={{ selected: isActive }}
            accessibilityLabel={`Filter ${chip.label}, ${count} items`}
            style={({ pressed }) => [
              styles.chip,
              isActive && styles.chipActive,
              pressed && styles.chipPressed,
            ]}
          >
            <Text style={[styles.label, isActive && styles.labelActive]}>
              {chip.label}
            </Text>
            <Text style={[styles.count, isActive && styles.countActive]}>
              {count}
            </Text>
          </Pressable>
        );
      })}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: {
    paddingHorizontal: spacing.lg,
    gap: spacing.sm,
    paddingVertical: spacing.xs,
  },
  chip: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    backgroundColor: colors.surface,
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: radii.chip,
    paddingHorizontal: spacing.md,
    minHeight: 44,
  },
  chipActive: {
    backgroundColor: colors.primary,
    borderColor: colors.primary,
  },
  chipPressed: {
    opacity: 0.85,
  },
  label: {
    fontSize: 13,
    fontWeight: '600',
    color: colors.text,
  },
  labelActive: {
    color: '#FFFFFF',
  },
  count: {
    fontSize: 12,
    fontWeight: '600',
    color: colors.textMuted,
  },
  countActive: {
    color: 'rgba(255,255,255,0.85)',
  },
});
