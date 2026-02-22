CREATE TABLE IF NOT EXISTS projects (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'active'
      CHECK (status IN ('active', 'archived')),
    created_at TEXT NOT NULL,
    created_by INTEGER NOT NULL REFERENCES accounts(id));
--;;
CREATE TABLE IF NOT EXISTS project_memberships (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    project_id INTEGER NOT NULL REFERENCES projects(id),
    account_id INTEGER NOT NULL REFERENCES accounts(id),
    status TEXT NOT NULL DEFAULT 'active'
      CHECK (status IN ('active', 'removed')),
    added_at TEXT NOT NULL,
    added_by INTEGER NOT NULL REFERENCES accounts(id));
