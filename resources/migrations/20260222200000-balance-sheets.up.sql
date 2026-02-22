CREATE TABLE IF NOT EXISTS balance_sheets (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    project_id INTEGER NOT NULL UNIQUE REFERENCES projects(id),
    created_at TEXT NOT NULL);
--;;
CREATE TABLE IF NOT EXISTS balance_sheet_entries (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    balance_sheet_id INTEGER NOT NULL REFERENCES balance_sheets(id),
    date TEXT NOT NULL,
    description TEXT NOT NULL,
    amount REAL NOT NULL CHECK (amount > 0),
    side TEXT NOT NULL CHECK (side IN ('debit', 'credit')),
    posted_by INTEGER NOT NULL REFERENCES accounts(id),
    posted_at TEXT NOT NULL);
