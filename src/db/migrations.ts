export interface Migration {
  version: number;
  up: string;
}

export const MIGRATIONS: Migration[] = [
  {
    version: 1,
    up: `
      CREATE TABLE IF NOT EXISTS items (
        id          TEXT PRIMARY KEY NOT NULL,
        type        TEXT NOT NULL CHECK (type IN ('screenshot','reel','youtube','note')),
        title       TEXT NOT NULL,
        content     TEXT NOT NULL,
        tag         TEXT NOT NULL DEFAULT '',
        source      TEXT NOT NULL DEFAULT 'manual' CHECK (source IN ('manual','share_sheet','auto_screenshot')),
        source_ref  TEXT,
        reviewed    INTEGER NOT NULL DEFAULT 0 CHECK (reviewed IN (0,1)),
        created_at  TEXT NOT NULL,
        updated_at  TEXT NOT NULL
      );
      CREATE INDEX IF NOT EXISTS idx_items_type       ON items(type);
      CREATE INDEX IF NOT EXISTS idx_items_reviewed   ON items(reviewed);
      CREATE INDEX IF NOT EXISTS idx_items_created_at ON items(created_at DESC);
      CREATE INDEX IF NOT EXISTS idx_items_tag        ON items(tag);
      CREATE UNIQUE INDEX IF NOT EXISTS idx_items_source_ref
        ON items(source, source_ref) WHERE source_ref IS NOT NULL;

      CREATE TABLE IF NOT EXISTS settings (
        key   TEXT PRIMARY KEY NOT NULL,
        value TEXT NOT NULL
      );
    `,
  },
];
