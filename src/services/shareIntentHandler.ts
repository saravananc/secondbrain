import * as Haptics from 'expo-haptics';
import type { ShareIntent } from 'expo-share-intent';

import { addItem } from '../db/itemsRepo';
import { classify } from '../domain/classify';
import { importImage } from './mediaStore';
import { enrichYouTubeTitle } from './youtubeMeta';

export type ShareIntentResult =
  | { status: 'saved'; itemId: string }
  | { status: 'duplicate'; itemId: string }
  | { status: 'ignored' };

export function getShareIntentKey(intent: ShareIntent): string {
  return (
    intent.webUrl ??
    intent.text ??
    intent.files?.[0]?.path ??
    ''
  );
}

/**
 * Converts an incoming OS share sheet payload into a locally stored Item.
 * Runs with zero prompts or confirmation dialogs.
 */
export async function handleShareIntent(
  intent: ShareIntent,
  bump: () => void
): Promise<ShareIntentResult> {
  const firstFile = intent.files?.[0];

  if (firstFile?.path && firstFile.mimeType.startsWith('image/')) {
    const localUri = await importImage(firstFile.path);
    const classified = classify({
      imageUri: localUri,
      mimeType: firstFile.mimeType,
    });
    const { item, duplicate } = await addItem({
      type: classified.type,
      title: classified.title,
      content: classified.content,
      tag: classified.tag,
      source: 'share_sheet',
      sourceRef: classified.sourceRef,
    });

    await Haptics.impactAsync(Haptics.ImpactFeedbackStyle.Light).catch(() => {});
    bump();
    return { status: duplicate ? 'duplicate' : 'saved', itemId: item.id };
  }

  const rawText = (intent.webUrl ?? intent.text ?? '').trim();
  if (!rawText) {
    return { status: 'ignored' };
  }

  const classified = classify({ text: rawText });
  const { item, duplicate } = await addItem({
    type: classified.type,
    title: classified.title,
    content: classified.content,
    tag: classified.tag,
    source: 'share_sheet',
    sourceRef: classified.sourceRef,
  });

  if (!duplicate && item.type === 'youtube') {
    enrichYouTubeTitle(item.id, item.content, bump);
  }

  await Haptics.impactAsync(Haptics.ImpactFeedbackStyle.Light).catch(() => {});
  bump();
  return { status: duplicate ? 'duplicate' : 'saved', itemId: item.id };
}
