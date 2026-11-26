import React from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';

import { TYPE_LABELS } from '../domain/format';
import type { ItemType } from '../domain/types';
import { colors, radii, spacing, typography } from '../theme/tokens';

interface TypeBarChartProps {
  byType: Record<ItemType, number>;
  onSelectType: (type: ItemType) => void;
}

const ORDERED_TYPES: ItemType[] = ['screenshot', 'reel', 'youtube', 'note'];

export function TypeBarChart({ byType, onSelectType }: TypeBarChartProps) {
  const maxTotal = Math.max(
    1,
    ...ORDERED_TYPES.map((type) => byType[type])
  );

  return (
    <View style={styles.container}>
      {ORDERED_TYPES.map((type) => {
        const count = byType[type];
        const totalPct = (count / maxTotal) * 100;

        return (
          <Pressable
            key={type}
            onPress={() => onSelectType(type)}
            accessibilityRole="button"
            accessibilityLabel={`${TYPE_LABELS[type]}: ${count} saved. Tap to filter Library.`}
            style={({ pressed }) => [styles.row, pressed && styles.pressed]}
          >
            <View style={styles.labelRow}>
              <Text style={styles.typeLabel}>{TYPE_LABELS[type]}</Text>
              <Text style={styles.countText}>{count}</Text>
            </View>
            <View style={styles.track}>
              {count > 0 ? (
                <View
                  style={[
                    styles.barFill,
                    {
                      width: `${totalPct}%`,
                      backgroundColor: colors.type[type],
                    },
                  ]}
                />
              ) : null}
            </View>
          </Pressable>
        );
      })}
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    gap: spacing.md,
  },
  row: {
    gap: 6,
    minHeight: 44,
    justifyContent: 'center',
  },
  labelRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
  },
  typeLabel: {
    fontSize: 14,
    fontWeight: '600',
    color: colors.text,
  },
  countText: {
    ...typography.caption,
    fontSize: 13,
  },
  track: {
    height: 12,
    borderRadius: radii.chip,
    backgroundColor: colors.background,
    overflow: 'hidden',
  },
  barFill: {
    height: '100%',
    borderRadius: radii.chip,
  },
  pressed: {
    opacity: 0.72,
  },
});
