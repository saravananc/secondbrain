import React from 'react';
import { StyleSheet, Text, View } from 'react-native';

import { cardShadow, colors, radii, spacing, typography } from '../theme/tokens';

interface KpiTileProps {
  label: string;
  value: number | string;
  accentColor?: string;
}

export function KpiTile({ label, value, accentColor = colors.text }: KpiTileProps) {
  return (
    <View style={styles.tile} accessibilityLabel={`${label}: ${value}`}>
      <Text
        style={[styles.value, { color: accentColor }]}
        numberOfLines={1}
        adjustsFontSizeToFit
      >
        {value}
      </Text>
      <Text style={styles.label} numberOfLines={1}>
        {label}
      </Text>
    </View>
  );
}

const styles = StyleSheet.create({
  tile: {
    flex: 1,
    backgroundColor: colors.surface,
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: radii.card,
    paddingVertical: spacing.md,
    paddingHorizontal: spacing.sm,
    alignItems: 'center',
    justifyContent: 'center',
    gap: 2,
    ...cardShadow,
  },
  value: {
    fontSize: 22,
    fontWeight: '700',
  },
  label: {
    ...typography.caption,
    textAlign: 'center',
  },
});
