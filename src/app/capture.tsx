import { Ionicons } from '@expo/vector-icons';
import * as Clipboard from 'expo-clipboard';
import * as Haptics from 'expo-haptics';
import { Image } from 'expo-image';
import * as ImagePicker from 'expo-image-picker';
import { router } from 'expo-router';
import React, { useEffect, useState } from 'react';
import {
  KeyboardAvoidingView,
  Platform,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

import { showToast } from '../components/Toast';
import { TypeBadge } from '../components/TypeBadge';
import { addItem } from '../db/itemsRepo';
import { classify } from '../domain/classify';
import type { ItemType } from '../domain/types';
import { useRefreshSignal } from '../hooks/useRefreshSignal';
import { importImage } from '../services/mediaStore';
import { enrichYouTubeTitle } from '../services/youtubeMeta';
import { colors, radii, spacing, typography } from '../theme/tokens';

type CaptureMode = 'text' | 'image';

export default function CaptureScreen() {
  const insets = useSafeAreaInsets();
  const { bump } = useRefreshSignal();

  const [mode, setMode] = useState<CaptureMode>('text');
  const [text, setText] = useState('');
  const [pickedImageUri, setPickedImageUri] = useState<string | null>(null);
  const [detectedType, setDetectedType] = useState<ItemType>('note');
  const [title, setTitle] = useState('');
  const [tag, setTag] = useState('');
  const [titleDirty, setTitleDirty] = useState(false);
  const [saving, setSaving] = useState(false);

  // Debounced live classification for text/links
  useEffect(() => {
    if (mode !== 'text') {
      return;
    }
    const timer = setTimeout(() => {
      if (!text.trim()) {
        setDetectedType('note');
        if (!titleDirty) {
          setTitle('');
        }
        return;
      }
      const res = classify({ text, isManual: true });
      setDetectedType(res.type);
      if (!titleDirty) {
        setTitle(res.title);
      }
    }, 300);

    return () => clearTimeout(timer);
  }, [mode, text, titleDirty]);

  const handleSelectMode = (nextMode: CaptureMode) => {
    setMode(nextMode);
    if (nextMode === 'image') {
      setDetectedType('screenshot');
      if (pickedImageUri && !titleDirty) {
        setTitle(classify({ imageUri: pickedImageUri }).title);
      }
    } else {
      const res = classify({ text, isManual: true });
      setDetectedType(text.trim() ? res.type : 'note');
      if (!titleDirty) {
        setTitle(text.trim() ? res.title : '');
      }
    }
  };

  const handlePasteClipboard = async () => {
    try {
      const clip = await Clipboard.getStringAsync();
      if (!clip.trim()) {
        showToast('Clipboard is empty', 'info');
        return;
      }
      setText(clip);
    } catch {
      showToast('Unable to read clipboard', 'error');
    }
  };

  const handlePickImage = async () => {
    const result = await ImagePicker.launchImageLibraryAsync({
      mediaTypes: ['images'],
      quality: 0.8,
    });
    if (result.canceled || result.assets.length === 0) {
      return;
    }
    const uri = result.assets[0].uri;
    setPickedImageUri(uri);
    const res = classify({ imageUri: uri });
    setDetectedType('screenshot');
    if (!titleDirty) {
      setTitle(res.title);
    }
  };

  const isValid =
    mode === 'text' ? text.trim().length > 0 : pickedImageUri !== null;

  const handleSave = async () => {
    if (!isValid || saving) {
      return;
    }
    setSaving(true);
    try {
      const normalizedTag = tag.trim().replace(/^#+/, '');

      if (mode === 'image' && pickedImageUri) {
        const localUri = await importImage(pickedImageUri);
        const res = classify({ imageUri: localUri });
        await addItem({
          type: 'screenshot',
          title: title.trim() || res.title,
          content: localUri,
          tag: normalizedTag,
          source: 'manual',
          sourceRef: null,
        });
        await Haptics.impactAsync(Haptics.ImpactFeedbackStyle.Light).catch(() => {});
        bump();
        showToast('Saved', 'success');
        router.back();
        return;
      }

      const res = classify({ text, isManual: true });
      const { item, duplicate } = await addItem({
        type: res.type,
        title: title.trim() || res.title,
        content: res.content,
        tag: normalizedTag,
        source: 'manual',
        sourceRef: res.sourceRef,
      });

      if (!duplicate && item.type === 'youtube') {
        enrichYouTubeTitle(item.id, item.content, bump);
      }

      await Haptics.impactAsync(Haptics.ImpactFeedbackStyle.Light).catch(() => {});
      bump();
      showToast(
        duplicate ? 'Already in your Second Brain' : 'Saved',
        duplicate ? 'info' : 'success'
      );
      router.back();
    } catch (err) {
      console.warn('Manual save failed:', err);
      showToast("Couldn't save — try again", 'error');
    } finally {
      setSaving(false);
    }
  };

  return (
    <KeyboardAvoidingView
      behavior={Platform.OS === 'ios' ? 'padding' : 'height'}
      style={styles.flex}
    >
      <ScrollView
        contentContainerStyle={[
          styles.container,
          { paddingBottom: Math.max(insets.bottom, spacing.lg) },
        ]}
        keyboardShouldPersistTaps="handled"
      >
        <View style={styles.segmentWrap}>
          <Pressable
            onPress={() => handleSelectMode('text')}
            accessibilityRole="button"
            accessibilityState={{ selected: mode === 'text' }}
            style={[styles.segmentBtn, mode === 'text' && styles.segmentBtnActive]}
          >
            <Text
              style={[
                styles.segmentText,
                mode === 'text' && styles.segmentTextActive,
              ]}
            >
              Link / Note
            </Text>
          </Pressable>
          <Pressable
            onPress={() => handleSelectMode('image')}
            accessibilityRole="button"
            accessibilityState={{ selected: mode === 'image' }}
            style={[styles.segmentBtn, mode === 'image' && styles.segmentBtnActive]}
          >
            <Text
              style={[
                styles.segmentText,
                mode === 'image' && styles.segmentTextActive,
              ]}
            >
              Image
            </Text>
          </Pressable>
        </View>

        {mode === 'text' ? (
          <View style={styles.section}>
            <View style={styles.labelRow}>
              <Text style={styles.label}>Content</Text>
              <Pressable
                onPress={() => void handlePasteClipboard()}
                accessibilityRole="button"
                accessibilityLabel="Paste from clipboard"
                style={styles.pasteBtn}
              >
                <Ionicons name="clipboard-outline" size={15} color={colors.primary} />
                <Text style={styles.pasteBtnText}>Paste from clipboard</Text>
              </Pressable>
            </View>
            <TextInput
              value={text}
              onChangeText={setText}
              placeholder="Paste a YouTube link, Instagram Reel, URL, or write a note…"
              placeholderTextColor={colors.textMuted}
              multiline
              textAlignVertical="top"
              style={styles.multilineInput}
              accessibilityLabel="Link or note content"
            />
            {text.trim().length > 0 ? (
              <View style={styles.detectedRow}>
                <TypeBadge type={detectedType} labelPrefix="Detected: " />
              </View>
            ) : null}
          </View>
        ) : (
          <View style={styles.section}>
            <Pressable
              onPress={() => void handlePickImage()}
              accessibilityRole="button"
              accessibilityLabel="Choose an image from library"
              style={({ pressed }) => [
                styles.imagePickerBtn,
                pressed && styles.pressed,
              ]}
            >
              <Ionicons name="image-outline" size={20} color={colors.primary} />
              <Text style={styles.imagePickerText}>
                {pickedImageUri ? 'Choose a different image' : 'Pick image from photos'}
              </Text>
            </Pressable>

            {pickedImageUri ? (
              <Image
                source={{ uri: pickedImageUri }}
                style={styles.previewImage}
                contentFit="cover"
              />
            ) : null}
          </View>
        )}

        <View style={styles.section}>
          <Text style={styles.label}>Title (optional)</Text>
          <TextInput
            value={title}
            onChangeText={(val) => {
              setTitleDirty(true);
              setTitle(val);
            }}
            placeholder="Auto-filled from content"
            placeholderTextColor={colors.textMuted}
            style={styles.input}
            accessibilityLabel="Title"
          />
        </View>

        <View style={styles.section}>
          <Text style={styles.label}>Tag (optional)</Text>
          <TextInput
            value={tag}
            onChangeText={setTag}
            placeholder="e.g. Ideas, Work, Receipts"
            placeholderTextColor={colors.textMuted}
            autoCapitalize="words"
            style={styles.input}
            accessibilityLabel="Tag"
          />
        </View>

        <View style={styles.footerRow}>
          <Pressable
            onPress={() => router.back()}
            accessibilityRole="button"
            accessibilityLabel="Cancel capture"
            style={({ pressed }) => [
              styles.cancelBtn,
              pressed && styles.pressed,
            ]}
          >
            <Text style={styles.cancelText}>Cancel</Text>
          </Pressable>
          <Pressable
            onPress={() => void handleSave()}
            disabled={!isValid || saving}
            accessibilityRole="button"
            accessibilityLabel="Save item"
            style={({ pressed }) => [
              styles.saveBtn,
              (!isValid || saving) && styles.saveBtnDisabled,
              pressed && isValid && styles.pressed,
            ]}
          >
            <Text style={styles.saveText}>{saving ? 'Saving…' : 'Save'}</Text>
          </Pressable>
        </View>
      </ScrollView>
    </KeyboardAvoidingView>
  );
}

const styles = StyleSheet.create({
  flex: {
    flex: 1,
    backgroundColor: colors.background,
  },
  container: {
    padding: spacing.lg,
    gap: spacing.lg,
  },
  segmentWrap: {
    flexDirection: 'row',
    backgroundColor: colors.border,
    borderRadius: radii.button,
    padding: 3,
  },
  segmentBtn: {
    flex: 1,
    minHeight: 40,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: radii.button - 2,
  },
  segmentBtnActive: {
    backgroundColor: colors.surface,
  },
  segmentText: {
    fontSize: 14,
    fontWeight: '600',
    color: colors.textMuted,
  },
  segmentTextActive: {
    color: colors.text,
  },
  section: {
    gap: spacing.xs,
  },
  labelRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  label: {
    ...typography.caption,
    fontSize: 13,
    color: colors.text,
  },
  pasteBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
    minHeight: 36,
    paddingHorizontal: spacing.sm,
  },
  pasteBtnText: {
    fontSize: 13,
    fontWeight: '600',
    color: colors.primary,
  },
  multilineInput: {
    backgroundColor: colors.surface,
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: radii.button,
    padding: spacing.md,
    minHeight: 120,
    fontSize: 15,
    color: colors.text,
  },
  detectedRow: {
    flexDirection: 'row',
    marginTop: spacing.xs,
  },
  input: {
    backgroundColor: colors.surface,
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: radii.button,
    paddingHorizontal: spacing.md,
    minHeight: 44,
    fontSize: 15,
    color: colors.text,
  },
  imagePickerBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: spacing.sm,
    backgroundColor: colors.primarySoft,
    borderWidth: 1,
    borderColor: colors.primary,
    borderStyle: 'dashed',
    borderRadius: radii.button,
    minHeight: 56,
  },
  imagePickerText: {
    fontSize: 15,
    fontWeight: '600',
    color: colors.primary,
  },
  previewImage: {
    width: '100%',
    aspectRatio: 16 / 9,
    borderRadius: radii.button,
    marginTop: spacing.sm,
    backgroundColor: colors.surface,
  },
  footerRow: {
    flexDirection: 'row',
    gap: spacing.md,
    marginTop: spacing.sm,
  },
  cancelBtn: {
    flex: 1,
    minHeight: 48,
    borderRadius: radii.button,
    borderWidth: 1,
    borderColor: colors.border,
    backgroundColor: colors.surface,
    alignItems: 'center',
    justifyContent: 'center',
  },
  cancelText: {
    fontSize: 15,
    fontWeight: '600',
    color: colors.text,
  },
  saveBtn: {
    flex: 2,
    minHeight: 48,
    borderRadius: radii.button,
    backgroundColor: colors.primary,
    alignItems: 'center',
    justifyContent: 'center',
  },
  saveBtnDisabled: {
    opacity: 0.45,
  },
  saveText: {
    fontSize: 15,
    fontWeight: '700',
    color: '#FFFFFF',
  },
  pressed: {
    opacity: 0.8,
  },
});
