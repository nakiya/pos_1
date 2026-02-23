(ns pos1.db
  (:require [migratus.core :as migratus]
            [next.jdbc :as jdbc]
            [next.jdbc.result-set :as rs]))

(defn datasource
  "Creates a SQLite datasource for the given db file path."
  [dbfile]
  (jdbc/get-datasource
    {:dbtype "sqlite" :dbname dbfile}))

(defn migrate!
  "Runs pending migratus migrations."
  [ds]
  (migratus/migrate
    {:store         :database
     :migration-dir "migrations/"
     :db            {:datasource ds}}))

(def ^:private as-unqualified
  {:builder-fn rs/as-unqualified-kebab-maps})

(defn system-initialized?
  "Returns true when the system row has initialized = 1."
  [ds]
  (let [row (jdbc/execute-one!
              ds
              ["SELECT initialized FROM system WHERE id = 1"]
              as-unqualified)]
    (= 1 (:initialized row))))

(defn mark-initialized!
  "Sets the system row to initialized."
  [ds]
  (jdbc/execute!
    ds
    ["UPDATE system SET initialized = 1 WHERE id = 1"]))

(defn find-account-by-id
  "Finds an account by its integer id."
  [ds id]
  (jdbc/execute-one!
    ds
    ["SELECT * FROM accounts WHERE id = ?" id]
    as-unqualified))

(defn find-account-by-email
  "Finds an account by email."
  [ds email]
  (jdbc/execute-one!
    ds
    ["SELECT * FROM accounts WHERE email = ?" email]
    as-unqualified))

(defn insert-account!
  "Inserts an account and returns the new row."
  [ds {:keys [name email role created-by]}]
  (let [now (.toString (java.time.Instant/now))
        res (jdbc/execute-one!
              ds
              ["INSERT INTO accounts
                  (name, email, role, status,
                   created_at, created_by)
                VALUES (?, ?, ?, 'active', ?, ?)"
               name email role now created-by]
              (merge as-unqualified
                     {:return-keys true}))
        id  (or (:id res)
                (:last-insert-rowid res)
                (get res (keyword "last-insert-rowid()")))]
    (find-account-by-id ds id)))

(defn update-account-status!
  "Sets the status of an account and returns the updated row."
  [ds id status]
  (jdbc/execute!
    ds
    ["UPDATE accounts SET status = ? WHERE id = ?"
     status id])
  (find-account-by-id ds id))

(defn list-accounts
  "Returns all accounts."
  [ds]
  (jdbc/execute!
    ds
    ["SELECT * FROM accounts ORDER BY id"]
    as-unqualified))

;; ----------------------------------------------------------
;; Project queries
;; ----------------------------------------------------------

(defn find-project-by-id
  "Finds a project by its integer id."
  [ds id]
  (jdbc/execute-one!
    ds
    ["SELECT * FROM projects WHERE id = ?" id]
    as-unqualified))

(defn insert-project!
  "Inserts a project and returns the new row."
  [ds {:keys [name created-by]}]
  (let [now (.toString (java.time.Instant/now))
        res (jdbc/execute-one!
              ds
              ["INSERT INTO projects
                  (name, status, created_at, created_by)
                VALUES (?, 'active', ?, ?)"
               name now created-by]
              (merge as-unqualified
                     {:return-keys true}))
        id  (or (:id res)
                (:last-insert-rowid res)
                (get res
                  (keyword "last-insert-rowid()")))]
    (find-project-by-id ds id)))

(defn update-project-status!
  "Sets the status of a project and returns the updated row."
  [ds id status]
  (jdbc/execute!
    ds
    ["UPDATE projects SET status = ? WHERE id = ?"
     status id])
  (find-project-by-id ds id))

(defn list-projects
  "Returns all projects."
  [ds]
  (jdbc/execute!
    ds
    ["SELECT * FROM projects ORDER BY id"]
    as-unqualified))

(defn list-projects-for-account
  "Returns active projects where the account is an active
   member."
  [ds account-id]
  (jdbc/execute!
    ds
    ["SELECT p.* FROM projects p
      JOIN project_memberships pm
        ON pm.project_id = p.id
      WHERE pm.account_id = ?
        AND pm.status = 'active'
        AND p.status = 'active'
      ORDER BY p.id"
     account-id]
    as-unqualified))

;; ----------------------------------------------------------
;; Project membership queries
;; ----------------------------------------------------------

(defn find-membership-by-id
  "Finds a project membership by its integer id."
  [ds id]
  (jdbc/execute-one!
    ds
    ["SELECT * FROM project_memberships WHERE id = ?" id]
    as-unqualified))

(defn find-active-membership
  "Finds an active membership for account in project."
  [ds project-id account-id]
  (jdbc/execute-one!
    ds
    ["SELECT * FROM project_memberships
      WHERE project_id = ? AND account_id = ?
        AND status = 'active'"
     project-id account-id]
    as-unqualified))

(defn insert-membership!
  "Inserts a project membership and returns the new row."
  [ds {:keys [project-id account-id added-by]}]
  (let [now (.toString (java.time.Instant/now))
        res (jdbc/execute-one!
              ds
              ["INSERT INTO project_memberships
                  (project_id, account_id, status,
                   added_at, added_by)
                VALUES (?, ?, 'active', ?, ?)"
               project-id account-id now added-by]
              (merge as-unqualified
                     {:return-keys true}))
        id  (or (:id res)
                (:last-insert-rowid res)
                (get res
                  (keyword "last-insert-rowid()")))]
    (find-membership-by-id ds id)))

(defn update-membership-status!
  "Sets the status of a membership and returns the updated
   row."
  [ds id status]
  (jdbc/execute!
    ds
    ["UPDATE project_memberships SET status = ?
      WHERE id = ?" status id])
  (find-membership-by-id ds id))

(defn list-project-memberships
  "Returns active memberships for a project."
  [ds project-id]
  (jdbc/execute!
    ds
    ["SELECT * FROM project_memberships
      WHERE project_id = ? AND status = 'active'
      ORDER BY id"
     project-id]
    as-unqualified))

;; ----------------------------------------------------------
;; Balance sheet queries
;; ----------------------------------------------------------

(defn find-balance-sheet-by-id
  "Finds a balance sheet by its integer id."
  [ds id]
  (jdbc/execute-one!
    ds
    ["SELECT * FROM balance_sheets WHERE id = ?" id]
    as-unqualified))

(defn find-balance-sheet-by-project
  "Finds the balance sheet for a project."
  [ds project-id]
  (jdbc/execute-one!
    ds
    ["SELECT * FROM balance_sheets
      WHERE project_id = ?" project-id]
    as-unqualified))

(defn insert-balance-sheet!
  "Inserts a balance sheet and returns the new row."
  [ds {:keys [project-id]}]
  (let [now (.toString (java.time.Instant/now))
        res (jdbc/execute-one!
              ds
              ["INSERT INTO balance_sheets
                  (project_id, created_at)
                VALUES (?, ?)"
               project-id now]
              (merge as-unqualified
                     {:return-keys true}))
        id  (or (:id res)
                (:last-insert-rowid res)
                (get res (keyword "last-insert-rowid()")))]
    (find-balance-sheet-by-id ds id)))

;; ----------------------------------------------------------
;; Balance sheet entry queries
;; ----------------------------------------------------------

(defn find-entry-by-id
  "Finds a balance sheet entry by its integer id."
  [ds id]
  (jdbc/execute-one!
    ds
    ["SELECT * FROM balance_sheet_entries WHERE id = ?" id]
    as-unqualified))

(defn insert-entry!
  "Inserts a balance sheet entry and returns the new row."
  [ds {:keys [balance-sheet-id date description
              amount side posted-by]}]
  (let [now (.toString (java.time.Instant/now))
        res (jdbc/execute-one!
              ds
              ["INSERT INTO balance_sheet_entries
                  (balance_sheet_id, date, description,
                   amount, side, posted_by, posted_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)"
               balance-sheet-id date description
               amount side posted-by now]
              (merge as-unqualified
                     {:return-keys true}))
        id  (or (:id res)
                (:last-insert-rowid res)
                (get res (keyword "last-insert-rowid()")))]
    (find-entry-by-id ds id)))

(defn update-entry!
  "Updates a balance sheet entry and returns the updated row."
  [ds id {:keys [date description amount side]}]
  (jdbc/execute!
    ds
    ["UPDATE balance_sheet_entries
      SET date = ?, description = ?, amount = ?, side = ?
      WHERE id = ?"
     date description amount side id])
  (find-entry-by-id ds id))

(defn delete-entry!
  "Deletes a balance sheet entry."
  [ds id]
  (jdbc/execute!
    ds
    ["DELETE FROM balance_sheet_entries WHERE id = ?" id]))

(defn list-entries
  "Returns all entries for a balance sheet."
  [ds balance-sheet-id]
  (jdbc/execute!
    ds
    ["SELECT * FROM balance_sheet_entries
      WHERE balance_sheet_id = ?
      ORDER BY date, id"
     balance-sheet-id]
    as-unqualified))

(defn list-entries-with-names
  "Returns all entries for a balance sheet with poster names
   resolved from the accounts table."
  [ds balance-sheet-id]
  (jdbc/execute!
    ds
    ["SELECT e.*, a.name AS poster_name
      FROM balance_sheet_entries e
      JOIN accounts a ON a.id = e.posted_by
      WHERE e.balance_sheet_id = ?
      ORDER BY e.date, e.id"
     balance-sheet-id]
    as-unqualified))

;; ----------------------------------------------------------
;; Credential queries
;; ----------------------------------------------------------

(defn find-credential-by-account
  "Finds a credential by account id."
  [ds account-id]
  (jdbc/execute-one!
    ds
    ["SELECT * FROM credentials WHERE account_id = ?"
     account-id]
    as-unqualified))

(defn find-credential-by-email
  "Finds a credential by joining on account email."
  [ds email]
  (jdbc/execute-one!
    ds
    ["SELECT c.* FROM credentials c
      JOIN accounts a ON a.id = c.account_id
      WHERE a.email = ?"
     email]
    as-unqualified))

(defn insert-credential!
  "Inserts a credential row."
  [ds {:keys [account-id password-hash]}]
  (jdbc/execute-one!
    ds
    ["INSERT INTO credentials
        (account_id, password_hash, failed_attempts)
      VALUES (?, ?, 0)"
     account-id password-hash]
    (merge as-unqualified {:return-keys true})))

(defn update-credential-failed-attempts!
  "Updates failed attempts and optionally locked_until."
  [ds account-id failed-attempts locked-until]
  (jdbc/execute!
    ds
    ["UPDATE credentials
      SET failed_attempts = ?, locked_until = ?
      WHERE account_id = ?"
     failed-attempts locked-until account-id]))

(defn reset-credential-lockout!
  "Clears lockout and resets failed attempts."
  [ds account-id]
  (jdbc/execute!
    ds
    ["UPDATE credentials
      SET failed_attempts = 0, locked_until = NULL
      WHERE account_id = ?"
     account-id]))

(defn update-credential-password!
  "Updates the password hash and resets lockout."
  [ds account-id password-hash]
  (jdbc/execute!
    ds
    ["UPDATE credentials
      SET password_hash = ?, failed_attempts = 0,
          locked_until = NULL
      WHERE account_id = ?"
     password-hash account-id]))

;; ----------------------------------------------------------
;; Session queries
;; ----------------------------------------------------------

(defn find-session-by-token
  "Finds an active session by token."
  [ds token]
  (jdbc/execute-one!
    ds
    ["SELECT * FROM sessions
      WHERE token = ? AND status = 'active'"
     token]
    as-unqualified))

(defn insert-session!
  "Inserts a session and returns the new row."
  [ds {:keys [account-id token expires-at]}]
  (let [now (.toString (java.time.Instant/now))
        res (jdbc/execute-one!
              ds
              ["INSERT INTO sessions
                  (account_id, token, status,
                   created_at, expires_at)
                VALUES (?, ?, 'active', ?, ?)"
               account-id token now expires-at]
              (merge as-unqualified
                     {:return-keys true}))
        id  (or (:id res)
                (:last-insert-rowid res)
                (get res (keyword "last-insert-rowid()")))]
    (jdbc/execute-one!
      ds
      ["SELECT * FROM sessions WHERE id = ?" id]
      as-unqualified)))

(defn revoke-sessions!
  "Revokes all active sessions for an account."
  [ds account-id]
  (jdbc/execute!
    ds
    ["UPDATE sessions SET status = 'revoked'
      WHERE account_id = ? AND status = 'active'"
     account-id]))
