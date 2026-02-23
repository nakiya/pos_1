(ns pos1.workflow.project
  "Project management workflows built from Mycelium cells.
   Each workflow maps to an Allium surface action."
  (:require [mycelium.core :as myc]
            [pos1.cell.project]
            [pos1.db :as db]))

;; ----------------------------------------------------------
;; Workflow definitions
;; ----------------------------------------------------------

(def create-project-wf
  {:cells      {:start  :project/validate-create
                :create :project/create-project}
   :edges      {:start  {:valid :create :invalid :error}
                :create {:done :end}}
   :dispatches {:start  [[:valid   #(:user %)]
                         [:invalid (constantly true)]]
                :create [[:done (constantly true)]]}})

(def archive-project-wf
  {:cells      {:start   :project/validate-archive
                :archive :project/archive-project}
   :edges      {:start   {:valid :archive :invalid :error}
                :archive {:done :end}}
   :dispatches {:start   [[:valid   #(:project %)]
                          [:invalid (constantly true)]]
                :archive [[:done (constantly true)]]}})

(def add-member-wf
  {:cells      {:start :project/validate-add-member
                :add   :project/add-member}
   :edges      {:start {:valid :add :invalid :error}
                :add   {:done :end}}
   :dispatches {:start [[:valid   #(:account %)]
                        [:invalid (constantly true)]]
                :add   [[:done (constantly true)]]}})

(def remove-member-wf
  {:cells      {:start  :project/validate-remove-member
                :remove :project/remove-member}
   :edges      {:start  {:valid :remove :invalid :error}
                :remove {:done :end}}
   :dispatches {:start  [[:valid   #(:membership %)]
                         [:invalid (constantly true)]]
                :remove [[:done (constantly true)]]}})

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

(defn create-project!
  "Admin or manager creates a new project."
  [ds user-id name]
  (run-wf create-project-wf ds
           {:user-id user-id :name name}))

(defn archive-project!
  "Admin or manager archives an active project."
  [ds user-id project-id]
  (run-wf archive-project-wf ds
           {:user-id    user-id
            :project-id project-id}))

(defn add-member!
  "Admin or manager adds a member to a project."
  [ds user-id project-id account-id]
  (run-wf add-member-wf ds
           {:user-id    user-id
            :project-id project-id
            :account-id account-id}))

(defn remove-member!
  "Admin or manager removes a member from a project."
  [ds user-id project-id membership-id]
  (run-wf remove-member-wf ds
           {:user-id       user-id
            :project-id    project-id
            :membership-id membership-id}))

(defn list-projects
  "Returns all projects."
  [ds]
  (db/list-projects ds))

(defn list-projects-for-account
  "Returns active projects where the account is a member."
  [ds account-id]
  (db/list-projects-for-account ds account-id))

(defn list-project-memberships
  "Returns active memberships for a project."
  [ds project-id]
  (db/list-project-memberships ds project-id))
