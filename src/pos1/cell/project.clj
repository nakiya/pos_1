(ns pos1.cell.project
  (:require [mycelium.cell :as cell]
            [pos1.db :as db]))

;; ----------------------------------------------------------
;; Create project workflow cells
;; ----------------------------------------------------------

(defmethod cell/cell-spec :project/validate-create [_]
  {:id :project/validate-create
   :handler (fn [{:keys [db]} {:keys [user-id] :as data}]
              (let [user (db/find-account-by-id db user-id)]
                (cond
                  (nil? user)
                  (assoc data :error "User not found")

                  (not (#{"admin" "manager"} (:role user)))
                  (assoc data
                         :error
                         "Only admins and managers can create projects")

                  (not= "active" (:status user))
                  (assoc data :error "User account is not active")

                  :else
                  (assoc data :user user))))
   :schema {:input [:map
                    [:user-id :int]
                    [:name :string]]
            :output {:valid [:map
                             [:user :map]
                             [:name :string]]
                     :invalid [:map [:error :string]]}}})

(defmethod cell/cell-spec :project/create-project [_]
  {:id :project/create-project
   :handler (fn [{:keys [db]} {:keys [user name] :as data}]
              (let [project (db/insert-project!
                             db
                             {:name name
                              :created-by (:id user)})
                    _sheet (db/insert-balance-sheet!
                            db
                            {:project-id (:id project)})]
                (assoc data :project project)))
   :schema {:input [:map
                    [:user :map]
                    [:name :string]]
            :output [:map [:project :map]]}})

;; ----------------------------------------------------------
;; Archive project workflow cells
;; ----------------------------------------------------------

(defmethod cell/cell-spec :project/validate-archive [_]
  {:id :project/validate-archive
   :handler (fn [{:keys [db]} {:keys [user-id project-id]
                               :as data}]
              (let [user (db/find-account-by-id db user-id)
                    project (db/find-project-by-id
                             db project-id)]
                (cond
                  (or (nil? user)
                      (not (#{"admin" "manager"}
                            (:role user))))
                  (assoc data
                         :error
                         "Only admins and managers can archive projects")

                  (not= "active" (:status user))
                  (assoc data
                         :error "User account is not active")

                  (nil? project)
                  (assoc data :error "Project not found")

                  (not= "active" (:status project))
                  (assoc data
                         :error "Project is not active")

                  :else
                  (assoc data :project project))))
   :schema {:input [:map
                    [:user-id :int]
                    [:project-id :int]]
            :output {:valid [:map [:project :map]]
                     :invalid [:map [:error :string]]}}})

(defmethod cell/cell-spec :project/archive-project [_]
  {:id :project/archive-project
   :handler (fn [{:keys [db]} {:keys [project] :as data}]
              (let [updated (db/update-project-status!
                             db (:id project) "archived")]
                (assoc data :project updated)))
   :schema {:input [:map [:project :map]]
            :output [:map [:project :map]]}})

;; ----------------------------------------------------------
;; Add member workflow cells
;; ----------------------------------------------------------

(defmethod cell/cell-spec :project/validate-add-member [_]
  {:id :project/validate-add-member
   :handler
   (fn [{:keys [db]} {:keys [user-id project-id account-id]
                      :as data}]
     (let [user (db/find-account-by-id db user-id)
           project (db/find-project-by-id db project-id)
           account (db/find-account-by-id db account-id)]
       (cond
         (or (nil? user)
             (not (#{"admin" "manager"} (:role user))))
         (assoc data
                :error
                "Only admins and managers can add members")

         (not= "active" (:status user))
         (assoc data :error "User account is not active")

         (nil? project)
         (assoc data :error "Project not found")

         (not= "active" (:status project))
         (assoc data :error "Project is not active")

         (nil? account)
         (assoc data :error "Account not found")

         (not= "active" (:status account))
         (assoc data :error "Account is not active")

         (db/find-active-membership
          db project-id account-id)
         (assoc data
                :error "Account is already a member")

         :else
         (assoc data
                :user user
                :project project
                :account account))))
   :schema {:input [:map
                    [:user-id :int]
                    [:project-id :int]
                    [:account-id :int]]
            :output {:valid [:map
                             [:user :map]
                             [:project :map]
                             [:account :map]]
                     :invalid [:map [:error :string]]}}})

(defmethod cell/cell-spec :project/add-member [_]
  {:id :project/add-member
   :handler (fn [{:keys [db]} {:keys [user project account]
                               :as data}]
              (let [membership
                    (db/insert-membership!
                     db
                     {:project-id (:id project)
                      :account-id (:id account)
                      :added-by (:id user)})]
                (assoc data :membership membership)))
   :schema {:input [:map
                    [:user :map]
                    [:project :map]
                    [:account :map]]
            :output [:map [:membership :map]]}})

;; ----------------------------------------------------------
;; Remove member workflow cells
;; ----------------------------------------------------------

(defmethod cell/cell-spec :project/validate-remove-member [_]
  {:id :project/validate-remove-member
   :handler
   (fn [{:keys [db]} {:keys [user-id project-id membership-id]
                      :as data}]
     (let [user (db/find-account-by-id db user-id)
           project (db/find-project-by-id db project-id)
           membership (db/find-membership-by-id
                       db membership-id)]
       (cond
         (or (nil? user)
             (not (#{"admin" "manager"} (:role user))))
         (assoc data
                :error
                "Only admins and managers can remove members")

         (not= "active" (:status user))
         (assoc data :error "User account is not active")

         (nil? project)
         (assoc data :error "Project not found")

         (not= "active" (:status project))
         (assoc data :error "Project is not active")

         (nil? membership)
         (assoc data :error "Membership not found")

         (not= "active" (:status membership))
         (assoc data :error "Membership is not active")

         (not= (:id project) (:project-id membership))
         (assoc data
                :error "Membership does not belong to project")

         (= (:account-id membership) user-id)
         (assoc data :error "Cannot remove yourself")

         :else
         (assoc data :membership membership))))
   :schema {:input [:map
                    [:user-id :int]
                    [:project-id :int]
                    [:membership-id :int]]
            :output {:valid [:map [:membership :map]]
                     :invalid [:map [:error :string]]}}})

(defmethod cell/cell-spec :project/remove-member [_]
  {:id :project/remove-member
   :handler (fn [{:keys [db]} {:keys [membership] :as data}]
              (let [updated (db/update-membership-status!
                             db (:id membership) "removed")]
                (assoc data :membership updated)))
   :schema {:input [:map [:membership :map]]
            :output [:map [:membership :map]]}})
