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
