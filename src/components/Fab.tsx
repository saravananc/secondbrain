import { Ionicons } from '@expo/vector-icons';
import React from 'react';
import { Pressable, StyleSheet, Text } from 'react-native';

import { colors, radii, spacing } from '../theme/tokens';

interface FabProps {
  onPress: () => void;
  bottomOffset?: number;
}

export function Fab({ onPress, bottomOffset = spacing.lg }: FabProps) {
  return (
    <Pressable
      onPress={onPress}
      accessibilityRole="button"
      accessibilityLabel="Capture new item"
      style={({ pressed }) => [
        styles.fab,
        { bottom: bottomOffset },
        pressed && styles.pressed,
      ]}
    >
      <Ionicons name="add" size={20} color="#FFFFFF" />
      <Text style={styles.label}>Capture</Text>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  fab: {
    position: 'absolute',
    right: spacing.lg,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    backgroundColor: colors.primary,
    paddingHorizontal: spacing.lg,
    minHeight: 50,
    borderRadius: radii.chip,
    shadowColor: '#111827',
    shadowOffset: { width: 0, height: 4 },
    shadowOpacity: 0.18,
    shadowRadius: 8,
    elevation: 4,
  },
  pressed: {
    backgroundColor: colors.primaryPressed,
  },
  label: {
    color: '#FFFFFF',
    fontSize: 15,
    fontWeight: '700',
  },
});
