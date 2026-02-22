(ns pos1.cell.balance-sheet
  (:require [mycelium.cell :as cell]
            [pos1.db :as db]))

;; ----------------------------------------------------------
;; Shared validation: user is active member with write role
;; ----------------------------------------------------------

(defn- writer-role? [role]
  (#{"admin" "manager" "accountant"} role))

(defn- validate-writer
  "Common checks for all write operations on a balance sheet.
   Returns updated data with :user, :project, :sheet or :error."
  [db {:keys [user-id project-id] :as data}]
  (let [user    (db/find-account-by-id db user-id)
        project (db/find-project-by-id db project-id)
        sheet   (when project
                  (db/find-balance-sheet-by-project
                    db project-id))
        member? (when (and project user)
                  (db/find-active-membership
                    db project-id user-id))]
    (cond
      (nil? user)
      (assoc data :error "User not found")

      (not= "active" (:status user))
      (assoc data :error "User account is not active")

      (not (writer-role? (:role user)))
      (assoc data
        :error
        "Only admins, managers, and accountants can write entries")

      (nil? project)
      (assoc data :error "Project not found")

      (not= "active" (:status project))
      (assoc data :error "Project is not active")

      (nil? member?)
      (assoc data :error "User is not a member of this project")

      (nil? sheet)
      (assoc data :error "Balance sheet not found")

      :else
      (assoc data
        :user    user
        :project project
        :sheet   sheet))))

;; ----------------------------------------------------------
;; Create balance sheet (auto on project creation)
;; ----------------------------------------------------------

(defmethod cell/cell-spec :balance-sheet/create-sheet [_]
  {:id      :balance-sheet/create-sheet
   :handler (fn [{:keys [db]} {:keys [project-id] :as data}]
              (let [sheet (db/insert-balance-sheet!
                            db {:project-id project-id})]
                (assoc data :sheet sheet)))
   :schema  {:input  [:map [:project-id :int]]
              :output [:map [:sheet :map]]}})

;; ----------------------------------------------------------
;; Post entry workflow cells
;; ----------------------------------------------------------

(defmethod cell/cell-spec :balance-sheet/validate-post [_]
  {:id      :balance-sheet/validate-post
   :handler (fn [{:keys [db]} {:keys [amount side] :as data}]
              (let [result (validate-writer db data)]
                (cond
                  (:error result)
                  result

                  (not (and (number? amount) (pos? amount)))
                  (assoc data :error "Amount must be positive")

                  (not (#{"debit" "credit"} side))
                  (assoc data :error "Side must be debit or credit")

                  :else
                  result)))
   :schema  {:input  [:map
                      [:user-id :int]
                      [:project-id :int]
                      [:date :string]
                      [:description :string]
                      [:amount :double]
                      [:side :string]]
              :output {:valid   [:map
                                 [:user :map]
                                 [:project :map]
                                 [:sheet :map]]
                       :invalid [:map [:error :string]]}}})

(defmethod cell/cell-spec :balance-sheet/post-entry [_]
  {:id      :balance-sheet/post-entry
   :handler (fn [{:keys [db]} {:keys [user sheet date
                                       description amount side]
                                :as   data}]
              (let [entry (db/insert-entry!
                            db
                            {:balance-sheet-id (:id sheet)
                             :date             date
                             :description      description
                             :amount           amount
                             :side             side
                             :posted-by        (:id user)})]
                (assoc data :entry entry)))
   :schema  {:input  [:map
                      [:user :map]
                      [:sheet :map]
                      [:date :string]
                      [:description :string]
                      [:amount :double]
                      [:side :string]]
              :output [:map [:entry :map]]}})

;; ----------------------------------------------------------
;; Edit entry workflow cells
;; ----------------------------------------------------------

(defmethod cell/cell-spec :balance-sheet/validate-edit [_]
  {:id      :balance-sheet/validate-edit
   :handler (fn [{:keys [db]} {:keys [entry-id amount side]
                                :as   data}]
              (let [result (validate-writer db data)
                    entry  (when-not (:error result)
                             (db/find-entry-by-id db entry-id))]
                (cond
                  (:error result)
                  result

                  (nil? entry)
                  (assoc data :error "Entry not found")

                  (not= (:balance-sheet-id entry)
                        (get-in result [:sheet :id]))
                  (assoc data
                    :error
                    "Entry does not belong to this balance sheet")

                  (not (and (number? amount) (pos? amount)))
                  (assoc data :error "Amount must be positive")

                  (not (#{"debit" "credit"} side))
                  (assoc data :error "Side must be debit or credit")

                  :else
                  (assoc result :entry entry))))
   :schema  {:input  [:map
                      [:user-id :int]
                      [:project-id :int]
                      [:entry-id :int]
                      [:date :string]
                      [:description :string]
                      [:amount :double]
                      [:side :string]]
              :output {:valid   [:map
                                 [:user :map]
                                 [:sheet :map]
                                 [:entry :map]]
                       :invalid [:map [:error :string]]}}})

(defmethod cell/cell-spec :balance-sheet/edit-entry [_]
  {:id      :balance-sheet/edit-entry
   :handler (fn [{:keys [db]} {:keys [entry date description
                                       amount side]
                                :as   data}]
              (let [updated (db/update-entry!
                              db (:id entry)
                              {:date        date
                               :description description
                               :amount      amount
                               :side        side})]
                (assoc data :entry updated)))
   :schema  {:input  [:map
                      [:entry :map]
                      [:date :string]
                      [:description :string]
                      [:amount :double]
                      [:side :string]]
              :output [:map [:entry :map]]}})

;; ----------------------------------------------------------
;; Delete entry workflow cells
;; ----------------------------------------------------------

(defmethod cell/cell-spec :balance-sheet/validate-delete [_]
  {:id      :balance-sheet/validate-delete
   :handler (fn [{:keys [db]} {:keys [entry-id] :as data}]
              (let [result (validate-writer db data)
                    entry  (when-not (:error result)
                             (db/find-entry-by-id db entry-id))]
                (cond
                  (:error result)
                  result

                  (nil? entry)
                  (assoc data :error "Entry not found")

                  (not= (:balance-sheet-id entry)
                        (get-in result [:sheet :id]))
                  (assoc data
                    :error
                    "Entry does not belong to this balance sheet")

                  :else
                  (assoc result :entry entry))))
   :schema  {:input  [:map
                      [:user-id :int]
                      [:project-id :int]
                      [:entry-id :int]]
              :output {:valid   [:map
                                 [:user :map]
                                 [:sheet :map]
                                 [:entry :map]]
                       :invalid [:map [:error :string]]}}})

(defmethod cell/cell-spec :balance-sheet/delete-entry [_]
  {:id      :balance-sheet/delete-entry
   :handler (fn [{:keys [db]} {:keys [entry] :as data}]
              (db/delete-entry! db (:id entry))
              (assoc data :deleted true))
   :schema  {:input  [:map [:entry :map]]
              :output [:map [:deleted :boolean]]}})
