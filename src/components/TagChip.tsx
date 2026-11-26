import { Ionicons } from '@expo/vector-icons';
import React from 'react';
import { Pressable, StyleSheet, Text } from 'react-native';

import { colors, radii, spacing } from '../theme/tokens';

interface TagChipProps {
  tag: string;
  count?: number;
  active?: boolean;
  removable?: boolean;
  onPress?: () => void;
}

export function TagChip({
  tag,
  count,
  active = false,
  removable = false,
  onPress,
}: TagChipProps) {
  const label = count !== undefined ? `#${tag} (${count})` : `#${tag}`;

  return (
    <Pressable
      onPress={onPress}
      disabled={!onPress}
      accessibilityRole={onPress ? 'button' : 'text'}
      accessibilityLabel={
        removable ? `Remove tag filter ${tag}` : `Filter by tag ${tag}`
      }
      hitSlop={6}
      style={({ pressed }) => [
        styles.chip,
        active && styles.chipActive,
        pressed && onPress && styles.chipPressed,
      ]}
    >
      <Text style={[styles.text, active && styles.textActive]}>{label}</Text>
      {removable ? (
        <Ionicons
          name="close"
          size={14}
          color={active ? colors.primary : colors.textMuted}
        />
      ) : null}
    </Pressable>
  );
}

const styles = StyleSheet.create({
  chip: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing.xs,
    backgroundColor: colors.background,
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: radii.chip,
    paddingHorizontal: spacing.md,
    paddingVertical: 6,
    minHeight: 32,
  },
  chipActive: {
    backgroundColor: colors.primarySoft,
    borderColor: colors.primary,
  },
  chipPressed: {
    opacity: 0.75,
  },
  text: {
    fontSize: 12,
    fontWeight: '600',
    color: colors.textMuted,
  },
  textActive: {
    color: colors.primary,
  },
});
