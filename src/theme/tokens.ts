import { Platform } from 'react-native';

import type { ItemType } from '../domain/types';

export const colors = {
  primary: '#4F46E5',
  primaryPressed: '#4338CA',
  primarySoft: '#EEF2FF',
  background: '#F7F7FB',
  surface: '#FFFFFF',
  border: '#E6E6EF',
  text: '#111827',
  textMuted: '#6B7280',
  success: '#16A34A',
  successSoft: '#DCFCE7',
  danger: '#DC2626',
  dangerSoft: '#FEE2E2',
  type: {
    youtube: '#EF4444',
    reel: '#D946EF',
    screenshot: '#0EA5E9',
    note: '#F59E0B',
  } as Record<ItemType, string>,
} as const;

export const typeTintSoft: Record<ItemType, string> = {
  youtube: 'rgba(239, 68, 68, 0.12)',
  reel: 'rgba(217, 70, 239, 0.12)',
  screenshot: 'rgba(14, 165, 233, 0.12)',
  note: 'rgba(245, 158, 11, 0.12)',
};

export const spacing = {
  xs: 4,
  sm: 8,
  md: 12,
  lg: 16,
  xl: 20,
  xxl: 24,
} as const;

export const radii = {
  card: 16,
  chip: 999,
  button: 12,
} as const;

export const typography = {
  title: {
    fontSize: 28,
    fontWeight: '700' as const,
    lineHeight: 34,
    color: colors.text,
  },
  section: {
    fontSize: 17,
    fontWeight: '600' as const,
    lineHeight: 22,
    color: colors.text,
  },
  body: {
    fontSize: 15,
    fontWeight: '400' as const,
    lineHeight: 21,
    color: colors.text,
  },
  caption: {
    fontSize: 12,
    fontWeight: '500' as const,
    lineHeight: 16,
    color: colors.textMuted,
  },
} as const;

export const cardShadow = Platform.select({
  ios: {
    shadowColor: '#111827',
    shadowOffset: { width: 0, height: 2 },
    shadowOpacity: 0.06,
    shadowRadius: 6,
  },
  android: {
    elevation: 1,
  },
  default: {
    shadowColor: '#111827',
    shadowOffset: { width: 0, height: 2 },
    shadowOpacity: 0.06,
    shadowRadius: 6,
  },
});
