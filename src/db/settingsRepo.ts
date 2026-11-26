import { getDb } from './database';

export type SettingKey =
  | 'auto_screenshot_enabled'
  | 'screenshot_last_sync_at'
  | 'seeded';

export async function getSetting(key: SettingKey): Promise<string | null> {
  const db = await getDb();
  const row = await db.getFirstAsync<{ value: string }>(
    'SELECT value FROM settings WHERE key = ?',
    [key]
  );
  return row ? row.value : null;
}

export async function setSetting(key: SettingKey, value: string): Promise<void> {
  const db = await getDb();
  await db.runAsync(
    'INSERT INTO settings (key, value) VALUES (?, ?) ON CONFLICT(key) DO UPDATE SET value = excluded.value',
    [key, value]
  );
}

export async function isAutoScreenshotEnabled(): Promise<boolean> {
  const value = await getSetting('auto_screenshot_enabled');
  // Default is '1' (enabled) per spec §3.2 unless explicitly disabled
  return value !== '0';
}

export async function setAutoScreenshotEnabled(enabled: boolean): Promise<void> {
  await setSetting('auto_screenshot_enabled', enabled ? '1' : '0');
}

export async function getLastScreenshotSyncAt(): Promise<string | null> {
  return getSetting('screenshot_last_sync_at');
}

export async function setLastScreenshotSyncAt(iso: string): Promise<void> {
  await setSetting('screenshot_last_sync_at', iso);
}
