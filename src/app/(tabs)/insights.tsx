import { Ionicons } from '@expo/vector-icons';
import * as Clipboard from 'expo-clipboard';
import * as Haptics from 'expo-haptics';
import { router, useFocusEffect } from 'expo-router';
import React, { useCallback, useState } from 'react';
import {
  ActivityIndicator,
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

import { ItemCard } from '../../components/ItemCard';
import { KpiTile } from '../../components/KpiTile';
import { TagChip } from '../../components/TagChip';
import { showToast } from '../../components/Toast';
import { TypeBarChart } from '../../components/TypeBarChart';
import { deleteItem } from '../../db/itemsRepo';
import {
  TYPE_LABELS,
  buildSmartInsight,
  formatSummaryReport,
} from '../../domain/format';
import type { BrainAnswer, Item, ItemType } from '../../domain/types';
import { useAnalytics } from '../../hooks/useAnalytics';
import { useRefreshSignal } from '../../hooks/useRefreshSignal';
import { brain } from '../../services/brainQuery';
import { cardShadow, colors, radii, spacing, typography } from '../../theme/tokens';

const QUICK_PROMPTS = [
  'Recent YouTube saves',
  'Top YouTube saves',
  'Recent notes',
];

export default function InsightsScreen() {
  const insets = useSafeAreaInsets();
  const { bump } = useRefreshSignal();
  const { summary, reload } = useAnalytics();

  const [question, setQuestion] = useState('');
  const [asking, setAsking] = useState(false);
  const [answer, setAnswer] = useState<BrainAnswer | null>(null);

  useFocusEffect(
    useCallback(() => {
      void reload();
    }, [reload])
  );

  const runQuery = useCallback(async (prompt: string) => {
    const trimmed = prompt.trim();
    if (!trimmed) {
      return;
    }
    setAsking(true);
    try {
      const result = await brain.ask(trimmed);
      setAnswer(result);
    } catch (err) {
      console.warn('Brain query failed:', err);
      showToast('Could not query Second Brain', 'error');
    } finally {
      setAsking(false);
    }
  }, []);

  const handleQuickPrompt = (prompt: string) => {
    setQuestion(prompt);
    void runQuery(prompt);
  };

  const handleDeleteAnswerItem = async (target: Item) => {
    try {
      await deleteItem(target.id);
      setAnswer((curr) =>
        curr
          ? {
              ...curr,
              items: curr.items.filter((item) => item.id !== target.id),
            }
          : null
      );
      await Haptics.impactAsync(Haptics.ImpactFeedbackStyle.Light).catch(() => {});
      showToast('Deleted', 'info');
      bump();
    } catch {
      showToast('Failed to delete item', 'error');
    }
  };

  const handleOpenTagInLibrary = (tag: string) => {
    router.navigate({ pathname: '/', params: { tag } });
  };

  const handleOpenTypeInLibrary = (type: ItemType) => {
    router.navigate({ pathname: '/', params: { type } });
  };

  const handleCopyReport = async () => {
    try {
      const reportText = formatSummaryReport(summary);
      await Clipboard.setStringAsync(reportText);
      await Haptics.impactAsync(Haptics.ImpactFeedbackStyle.Light).catch(() => {});
      showToast('Report copied', 'success');
    } catch {
      showToast('Could not copy report', 'error');
    }
  };

  const smartInsight = buildSmartInsight(summary);
  const topCategoryLabel = summary.topType ? TYPE_LABELS[summary.topType] : '—';

  return (
    <KeyboardAvoidingView
      style={styles.screen}
      behavior={Platform.OS === 'ios' ? 'padding' : undefined}
    >
      <ScrollView
        contentContainerStyle={[
          styles.container,
          {
            paddingTop: insets.top + spacing.md,
            paddingBottom: Math.max(insets.bottom, spacing.xl) + spacing.lg,
          },
        ]}
        keyboardShouldPersistTaps="handled"
      >
        <Text style={styles.pageTitle}>Brain & Report</Text>

        {/* Section 1: Ask your Second Brain */}
        <View style={styles.card}>
          <Text style={styles.sectionTitle}>Ask your Second Brain</Text>
          <View style={styles.inputRow}>
            <TextInput
              value={question}
              onChangeText={setQuestion}
              onSubmitEditing={() => void runQuery(question)}
              placeholder="Ask about your saved videos, notes, or tags…"
              placeholderTextColor={colors.textMuted}
              returnKeyType="send"
              style={styles.askInput}
              accessibilityLabel="Ask your Second Brain"
            />
            <Pressable
              onPress={() => void runQuery(question)}
              disabled={asking || question.trim().length === 0}
              accessibilityRole="button"
              accessibilityLabel="Submit question"
              style={({ pressed }) => [
                styles.sendBtn,
                (asking || question.trim().length === 0) && styles.disabled,
                pressed && styles.pressed,
              ]}
            >
              {asking ? (
                <ActivityIndicator size="small" color="#FFFFFF" />
              ) : (
                <Ionicons name="arrow-up" size={20} color="#FFFFFF" />
              )}
            </Pressable>
          </View>

          <ScrollView
            horizontal
            showsHorizontalScrollIndicator={false}
            contentContainerStyle={styles.promptsRow}
          >
            {QUICK_PROMPTS.map((prompt) => (
              <Pressable
                key={prompt}
                onPress={() => handleQuickPrompt(prompt)}
                accessibilityRole="button"
                accessibilityLabel={`Quick prompt: ${prompt}`}
                style={({ pressed }) => [
                  styles.promptChip,
                  pressed && styles.pressed,
                ]}
              >
                <Text style={styles.promptText}>{prompt}</Text>
              </Pressable>
            ))}
          </ScrollView>

          {answer ? (
            <View style={styles.answerArea}>
              <View style={styles.summaryBanner}>
                <Ionicons name="sparkles" size={16} color={colors.primary} />
                <Text style={styles.summaryText}>{answer.summary}</Text>
              </View>
              {answer.items.map((item) => (
                <ItemCard
                  key={item.id}
                  item={item}
                  onDelete={(target) => void handleDeleteAnswerItem(target)}
                  onPressTag={handleOpenTagInLibrary}
                />
              ))}
            </View>
          ) : null}
        </View>

        {/* Section 2: Report */}
        <View style={styles.reportSection}>
          <Text style={styles.sectionTitle}>Report</Text>

          <View style={styles.kpiRow}>
            <KpiTile label="Total Saved" value={summary.total} />
            <KpiTile
              label="Saved This Week"
              value={summary.last7Days}
              accentColor={colors.primary}
            />
            <KpiTile
              label="Top Category"
              value={topCategoryLabel}
              accentColor={
                summary.topType ? colors.type[summary.topType] : colors.textMuted
              }
            />
          </View>

          <View style={styles.card}>
            <Text style={styles.insightText}>{smartInsight}</Text>
          </View>

          <View style={styles.card}>
            <Text style={styles.subSectionTitle}>Breakdown by type</Text>
            <TypeBarChart
              byType={summary.byType}
              onSelectType={handleOpenTypeInLibrary}
            />
          </View>

          <View style={styles.card}>
            <Text style={styles.subSectionTitle}>Top tags</Text>
            {summary.topTags.length === 0 ? (
              <Text style={styles.mutedBody}>No tags yet.</Text>
            ) : (
              <View style={styles.tagsWrap}>
                {summary.topTags.map((tagItem) => (
                  <TagChip
                    key={tagItem.tag}
                    tag={tagItem.tag}
                    count={tagItem.count}
                    onPress={() => handleOpenTagInLibrary(tagItem.tag)}
                  />
                ))}
              </View>
            )}
          </View>

          <Pressable
            onPress={() => void handleCopyReport()}
            accessibilityRole="button"
            accessibilityLabel="Copy summary report to clipboard"
            style={({ pressed }) => [
              styles.copyReportBtn,
              pressed && styles.pressed,
            ]}
          >
            <Ionicons name="copy-outline" size={18} color="#FFFFFF" />
            <Text style={styles.copyReportText}>Copy Summary Report</Text>
          </Pressable>
        </View>
      </ScrollView>
    </KeyboardAvoidingView>
  );
}

const styles = StyleSheet.create({
  screen: {
    flex: 1,
    backgroundColor: colors.background,
  },
  container: {
    paddingHorizontal: spacing.lg,
    gap: spacing.lg,
  },
  pageTitle: {
    ...typography.title,
  },
  sectionTitle: {
    ...typography.section,
  },
  subSectionTitle: {
    fontSize: 15,
    fontWeight: '600',
    color: colors.text,
  },
  card: {
    backgroundColor: colors.surface,
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: radii.card,
    padding: spacing.lg,
    gap: spacing.md,
    ...cardShadow,
  },
  inputRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing.sm,
  },
  askInput: {
    flex: 1,
    backgroundColor: colors.background,
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: radii.button,
    paddingHorizontal: spacing.md,
    minHeight: 44,
    fontSize: 15,
    color: colors.text,
  },
  sendBtn: {
    minWidth: 44,
    minHeight: 44,
    borderRadius: radii.button,
    backgroundColor: colors.primary,
    alignItems: 'center',
    justifyContent: 'center',
  },
  promptsRow: {
    gap: spacing.sm,
  },
  promptChip: {
    backgroundColor: colors.primarySoft,
    borderRadius: radii.chip,
    paddingHorizontal: spacing.md,
    minHeight: 36,
    justifyContent: 'center',
  },
  promptText: {
    fontSize: 13,
    fontWeight: '600',
    color: colors.primary,
  },
  answerArea: {
    gap: spacing.md,
    paddingTop: spacing.xs,
  },
  summaryBanner: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    gap: spacing.sm,
    backgroundColor: colors.primarySoft,
    borderRadius: radii.button,
    padding: spacing.md,
  },
  summaryText: {
    ...typography.body,
    fontSize: 14,
    fontWeight: '500',
    flex: 1,
  },
  reportSection: {
    gap: spacing.md,
  },
  kpiRow: {
    flexDirection: 'row',
    gap: spacing.sm,
  },
  insightText: {
    ...typography.body,
    fontWeight: '500',
  },
  tagsWrap: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: spacing.sm,
  },
  mutedBody: {
    ...typography.body,
    color: colors.textMuted,
  },
  copyReportBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: spacing.sm,
    backgroundColor: colors.primary,
    borderRadius: radii.button,
    minHeight: 48,
  },
  copyReportText: {
    color: '#FFFFFF',
    fontSize: 15,
    fontWeight: '700',
  },
  disabled: {
    opacity: 0.45,
  },
  pressed: {
    opacity: 0.8,
  },
});
