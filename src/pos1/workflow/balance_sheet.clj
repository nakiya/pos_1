(ns pos1.workflow.balance-sheet
  "Balance sheet workflows built from Mycelium cells.
   Each workflow maps to an Allium surface action."
  (:require [mycelium.core :as myc]
            [pos1.cell.balance-sheet]
            [pos1.db :as db]))

;; ----------------------------------------------------------
;; Workflow definitions
;; ----------------------------------------------------------

(def post-entry-wf
  {:cells      {:start :balance-sheet/validate-post
                :post  :balance-sheet/post-entry}
   :edges      {:start {:valid :post :invalid :error}
                :post  {:done :end}}
   :dispatches {:start [[:valid   #(:sheet %)]
                        [:invalid (constantly true)]]
                :post  [[:done (constantly true)]]}})

(def edit-entry-wf
  {:cells      {:start :balance-sheet/validate-edit
                :edit  :balance-sheet/edit-entry}
   :edges      {:start {:valid :edit :invalid :error}
                :edit  {:done :end}}
   :dispatches {:start [[:valid   #(:entry %)]
                        [:invalid (constantly true)]]
                :edit  [[:done (constantly true)]]}})

(def delete-entry-wf
  {:cells      {:start  :balance-sheet/validate-delete
                :delete :balance-sheet/delete-entry}
   :edges      {:start  {:valid :delete :invalid :error}
                :delete {:done :end}}
   :dispatches {:start  [[:valid   #(:entry %)]
                         [:invalid (constantly true)]]
                :delete [[:done (constantly true)]]}})

;; ----------------------------------------------------------
;; Runner functions
;; ----------------------------------------------------------

(defn- on-error
  "Custom error handler: returns the data map with a
   :workflow/error flag instead of throwing."
  [_resources {:keys [data]}]
  (assoc data :workflow/error true))

(defn- run-wf [wf-def ds data]
  (myc/run-workflow
    wf-def {:db ds} data {:on-error on-error}))

(defn create-sheet!
  "Creates a balance sheet for a project. Called automatically
   when a project is created."
  [ds project-id]
  (db/insert-balance-sheet! ds {:project-id project-id}))

(defn post-entry!
  "Posts a new entry to a project's balance sheet."
  [ds user-id project-id entry-data]
  (run-wf post-entry-wf ds
           (merge {:user-id    user-id
                   :project-id project-id}
                  entry-data)))

(defn edit-entry!
  "Edits an existing balance sheet entry."
  [ds user-id project-id entry-id entry-data]
  (run-wf edit-entry-wf ds
           (merge {:user-id    user-id
                   :project-id project-id
                   :entry-id   entry-id}
                  entry-data)))

(defn delete-entry!
  "Deletes a balance sheet entry."
  [ds user-id project-id entry-id]
  (run-wf delete-entry-wf ds
           {:user-id    user-id
            :project-id project-id
            :entry-id   entry-id}))

(defn get-balance-sheet
  "Returns the balance sheet for a project with its entries
   and computed totals."
  [ds project-id]
  (when-let [sheet (db/find-balance-sheet-by-project
                     ds project-id)]
    (let [entries (db/list-entries ds (:id sheet))
          debits  (->> entries
                       (filter #(= "debit" (:side %)))
                       (map :amount)
                       (reduce + 0.0))
          credits (->> entries
                       (filter #(= "credit" (:side %)))
                       (map :amount)
                       (reduce + 0.0))]
      (assoc sheet
        :entries       entries
        :total-debits  debits
        :total-credits credits
        :net-balance   (- debits credits)))))

(defn get-balance-sheet-for-csv
  "Returns the balance sheet with entries that include poster
   names (for CSV export)."
  [ds project-id]
  (when-let [sheet (db/find-balance-sheet-by-project
                     ds project-id)]
    (let [entries (db/list-entries-with-names ds (:id sheet))
          debits  (->> entries
                       (filter #(= "debit" (:side %)))
                       (map :amount)
                       (reduce + 0.0))
          credits (->> entries
                       (filter #(= "credit" (:side %)))
                       (map :amount)
                       (reduce + 0.0))]
      (assoc sheet
        :entries       entries
        :total-debits  debits
        :total-credits credits
        :net-balance   (- debits credits)))))
