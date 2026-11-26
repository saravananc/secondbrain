import { Ionicons } from '@expo/vector-icons';
import React from 'react';
import { StyleSheet, Text, View } from 'react-native';

import type { ItemType } from '../domain/types';
import { colors, radii, spacing, typeTintSoft } from '../theme/tokens';

const TYPE_META: Record<
  ItemType,
  { label: string; icon: keyof typeof Ionicons.glyphMap }
> = {
  youtube: { label: 'YouTube', icon: 'logo-youtube' },
  reel: { label: 'Reel', icon: 'film-outline' },
  screenshot: { label: 'Screenshot', icon: 'image-outline' },
  note: { label: 'Note', icon: 'document-text-outline' },
};

interface TypeBadgeProps {
  type: ItemType;
  labelPrefix?: string;
}

export function TypeBadge({ type, labelPrefix }: TypeBadgeProps) {
  const meta = TYPE_META[type];
  const tint = colors.type[type];

  return (
    <View style={[styles.badge, { backgroundColor: typeTintSoft[type] }]}>
      <Ionicons name={meta.icon} size={13} color={tint} />
      <Text style={[styles.label, { color: tint }]}>
        {labelPrefix ? `${labelPrefix}${meta.label}` : meta.label}
      </Text>
    </View>
  );
}

const styles = StyleSheet.create({
  badge: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing.xs,
    paddingHorizontal: spacing.sm,
    paddingVertical: 4,
    borderRadius: radii.chip,
  },
  label: {
    fontSize: 12,
    fontWeight: '600',
  },
});
