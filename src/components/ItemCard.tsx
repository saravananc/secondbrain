import { Ionicons } from '@expo/vector-icons';
import { Image } from 'expo-image';
import React, { useState } from 'react';
import {
  Alert,
  Linking,
  Modal,
  Pressable,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

import { formatRelativeTime } from '../domain/format';
import type { Item, ItemSource, ItemType } from '../domain/types';
import { extractFirstUrl, getHostname } from '../domain/urls';
import { cardShadow, colors, radii, spacing, typography } from '../theme/tokens';
import { TagChip } from './TagChip';
import { showToast } from './Toast';
import { TypeBadge } from './TypeBadge';

const REDUNDANT_DEFAULT_TAGS: Record<ItemType, string[]> = {
  screenshot: ['screenshot', 'screenshots'],
  youtube: ['youtube'],
  reel: ['reel', 'reels'],
  note: ['note', 'notes'],
};

const SOURCE_LABELS: Record<ItemSource, string> = {
  manual: 'Manual',
  share_sheet: 'Shared',
  auto_screenshot: 'Auto sync',
};

interface ItemCardProps {
  item: Item;
  onDelete: (item: Item) => void;
  onPressTag?: (tag: string) => void;
}

export function ItemCard({
  item,
  onDelete,
  onPressTag,
}: ItemCardProps) {
  const [viewerVisible, setViewerVisible] = useState(false);
  const insets = useSafeAreaInsets();

  const handleOpenLink = async (targetUrl: string) => {
    try {
      await Linking.openURL(targetUrl);
    } catch {
      showToast('Failed to open link', 'error');
    }
  };

  const handleDeletePress = () => {
    Alert.alert(
      'Delete item',
      "Delete this item? This can't be undone.",
      [
        { text: 'Cancel', style: 'cancel' },
        {
          text: 'Delete',
          style: 'destructive',
          onPress: () => onDelete(item),
        },
      ]
    );
  };

  const host =
    item.type === 'youtube' || item.type === 'reel'
      ? getHostname(item.content) ?? item.content
      : null;

  const noteUrl =
    item.type === 'note' ? extractFirstUrl(item.content) : null;

  const showTagChip = Boolean(
    item.tag &&
      !REDUNDANT_DEFAULT_TAGS[item.type].includes(item.tag.trim().toLowerCase())
  );

  return (
    <View style={styles.card}>
      <View style={styles.topRow}>
        <View style={styles.badges}>
          <TypeBadge type={item.type} />
          {showTagChip ? (
            <TagChip
              tag={item.tag}
              onPress={onPressTag ? () => onPressTag(item.tag) : undefined}
            />
          ) : null}
        </View>
        <Text style={styles.timestamp}>{formatRelativeTime(item.createdAt)}</Text>
      </View>

      <Text style={styles.title} numberOfLines={2}>
        {item.title}
      </Text>

      {item.type === 'screenshot' ? (
        <>
          <Pressable
            onPress={() => setViewerVisible(true)}
            accessibilityRole="button"
            accessibilityLabel={`View screenshot ${item.title}`}
            style={({ pressed }) => [
              styles.imageWrap,
              pressed && styles.pressed,
            ]}
          >
            <Image
              source={{ uri: item.content }}
              style={styles.thumbnail}
              contentFit="cover"
              transition={150}
            />
          </Pressable>

          <Modal
            visible={viewerVisible}
            transparent={false}
            animationType="fade"
            onRequestClose={() => setViewerVisible(false)}
          >
            <View
              style={[
                styles.modalRoot,
                { paddingTop: insets.top, paddingBottom: insets.bottom },
              ]}
            >
              <View style={styles.modalHeader}>
                <Text style={styles.modalTitle} numberOfLines={1}>
                  {item.title}
                </Text>
                <Pressable
                  onPress={() => setViewerVisible(false)}
                  accessibilityRole="button"
                  accessibilityLabel="Close full screen viewer"
                  style={styles.modalCloseBtn}
                >
                  <Ionicons name="close" size={24} color="#FFFFFF" />
                </Pressable>
              </View>
              <Image
                source={{ uri: item.content }}
                style={styles.fullImage}
                contentFit="contain"
              />
            </View>
          </Modal>
        </>
      ) : null}

      {item.type === 'youtube' || item.type === 'reel' ? (
        <View style={styles.linkRow}>
          <Text style={styles.hostText} numberOfLines={1}>
            {host}
          </Text>
          <Pressable
            onPress={() => void handleOpenLink(item.content)}
            accessibilityRole="button"
            accessibilityLabel={`Open link for ${item.title}`}
            style={({ pressed }) => [
              styles.openLinkBtn,
              pressed && styles.pressed,
            ]}
          >
            <Ionicons name="open-outline" size={15} color={colors.primary} />
            <Text style={styles.openLinkText}>Open link</Text>
          </Pressable>
        </View>
      ) : null}

      {item.type === 'note' ? (
        <>
          <Text style={styles.notePreview} numberOfLines={3}>
            {item.content}
          </Text>
          {noteUrl ? (
            <View style={styles.linkRow}>
              <Text style={styles.hostText} numberOfLines={1}>
                {getHostname(noteUrl) ?? noteUrl}
              </Text>
              <Pressable
                onPress={() => void handleOpenLink(noteUrl)}
                accessibilityRole="button"
                accessibilityLabel={`Open link for ${item.title}`}
                style={({ pressed }) => [
                  styles.openLinkBtn,
                  pressed && styles.pressed,
                ]}
              >
                <Ionicons name="open-outline" size={15} color={colors.primary} />
                <Text style={styles.openLinkText}>Open link</Text>
              </Pressable>
            </View>
          ) : null}
        </>
      ) : null}

      <View style={styles.footer}>
        <Text style={styles.sourceText}>{SOURCE_LABELS[item.source]}</Text>
        <Pressable
          onPress={handleDeletePress}
          accessibilityRole="button"
          accessibilityLabel={`Delete ${item.title}`}
          style={({ pressed }) => [
            styles.deleteBtn,
            pressed && styles.pressed,
          ]}
        >
          <Ionicons name="trash-outline" size={19} color={colors.textMuted} />
        </Pressable>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  card: {
    backgroundColor: colors.surface,
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: radii.card,
    padding: spacing.lg,
    gap: spacing.md,
    ...cardShadow,
  },
  topRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: spacing.sm,
  },
  badges: {
    flexDirection: 'row',
    alignItems: 'center',
    flexWrap: 'wrap',
    gap: spacing.sm,
    flex: 1,
  },
  timestamp: {
    ...typography.caption,
  },
  title: {
    ...typography.section,
    color: colors.text,
  },
  imageWrap: {
    borderRadius: radii.button,
    overflow: 'hidden',
    backgroundColor: colors.background,
  },
  thumbnail: {
    width: '100%',
    aspectRatio: 16 / 9,
  },
  linkRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: spacing.sm,
  },
  hostText: {
    ...typography.caption,
    fontSize: 13,
    flex: 1,
  },
  openLinkBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    paddingHorizontal: spacing.md,
    borderRadius: radii.button,
    backgroundColor: colors.primarySoft,
    minHeight: 44,
  },
  openLinkText: {
    fontSize: 13,
    fontWeight: '600',
    color: colors.primary,
  },
  notePreview: {
    ...typography.body,
    color: colors.textMuted,
  },
  footer: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingTop: spacing.xs,
  },
  sourceText: {
    ...typography.caption,
  },
  deleteBtn: {
    minWidth: 44,
    minHeight: 44,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: radii.button,
  },
  pressed: {
    opacity: 0.72,
  },
  modalRoot: {
    flex: 1,
    backgroundColor: '#000000',
  },
  modalHeader: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingHorizontal: spacing.lg,
    paddingVertical: spacing.sm,
    gap: spacing.md,
  },
  modalTitle: {
    flex: 1,
    color: '#FFFFFF',
    fontSize: 15,
    fontWeight: '600',
  },
  modalCloseBtn: {
    minWidth: 44,
    minHeight: 44,
    alignItems: 'center',
    justifyContent: 'center',
  },
  fullImage: {
    flex: 1,
    width: '100%',
  },
});
