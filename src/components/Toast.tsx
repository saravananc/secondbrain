import { Ionicons } from '@expo/vector-icons';
import React, { useEffect, useRef, useState } from 'react';
import { Animated, StyleSheet, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

import type { ToastVariant } from '../domain/types';
import { colors, radii, spacing } from '../theme/tokens';

interface ToastPayload {
  id: number;
  message: string;
  variant: ToastVariant;
}

type ToastListener = (payload: ToastPayload) => void;

let listener: ToastListener | null = null;
let nextToastId = 1;

export function showToast(message: string, variant: ToastVariant = 'info'): void {
  listener?.({
    id: nextToastId++,
    message,
    variant,
  });
}

const VARIANT_CONFIG: Record<
  ToastVariant,
  { bg: string; icon: keyof typeof Ionicons.glyphMap }
> = {
  success: { bg: '#111827', icon: 'checkmark-circle' },
  info: { bg: '#1F2937', icon: 'information-circle' },
  error: { bg: colors.danger, icon: 'alert-circle' },
};

export function ToastHost() {
  const insets = useSafeAreaInsets();
  const [current, setCurrent] = useState<ToastPayload | null>(null);
  const [opacity] = useState(() => new Animated.Value(0));
  const [translateY] = useState(() => new Animated.Value(16));
  const hideTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  useEffect(() => {
    listener = (payload) => {
      if (hideTimerRef.current) {
        clearTimeout(hideTimerRef.current);
      }

      setCurrent(payload);
      opacity.setValue(0);
      translateY.setValue(16);

      Animated.parallel([
        Animated.timing(opacity, {
          toValue: 1,
          duration: 180,
          useNativeDriver: true,
        }),
        Animated.timing(translateY, {
          toValue: 0,
          duration: 180,
          useNativeDriver: true,
        }),
      ]).start();

      hideTimerRef.current = setTimeout(() => {
        Animated.parallel([
          Animated.timing(opacity, {
            toValue: 0,
            duration: 180,
            useNativeDriver: true,
          }),
          Animated.timing(translateY, {
            toValue: 12,
            duration: 180,
            useNativeDriver: true,
          }),
        ]).start(({ finished }) => {
          if (finished) {
            setCurrent(null);
          }
        });
      }, 2200);
    };

    return () => {
      listener = null;
      if (hideTimerRef.current) {
        clearTimeout(hideTimerRef.current);
      }
    };
  }, [opacity, translateY]);

  if (!current) {
    return null;
  }

  const config = VARIANT_CONFIG[current.variant];

  return (
    <View
      pointerEvents="none"
      style={[styles.wrapper, { bottom: Math.max(insets.bottom, spacing.md) + 64 }]}
    >
      <Animated.View
        accessibilityLiveRegion="polite"
        style={[
          styles.toast,
          { backgroundColor: config.bg, opacity, transform: [{ translateY }] },
        ]}
      >
        <Ionicons name={config.icon} size={18} color="#FFFFFF" />
        <Text style={styles.text} numberOfLines={2}>
          {current.message}
        </Text>
      </Animated.View>
    </View>
  );
}

const styles = StyleSheet.create({
  wrapper: {
    position: 'absolute',
    left: spacing.lg,
    right: spacing.lg,
    alignItems: 'center',
    zIndex: 999,
  },
  toast: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing.sm,
    paddingHorizontal: spacing.lg,
    paddingVertical: spacing.md,
    borderRadius: radii.chip,
    maxWidth: '100%',
    shadowColor: '#000000',
    shadowOffset: { width: 0, height: 4 },
    shadowOpacity: 0.16,
    shadowRadius: 8,
    elevation: 4,
  },
  text: {
    color: '#FFFFFF',
    fontSize: 14,
    fontWeight: '600',
    flexShrink: 1,
  },
});
