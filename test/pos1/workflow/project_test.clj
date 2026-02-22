(ns pos1.workflow.project-test
  (:require [clojure.test :refer [deftest is testing]]
            [pos1.db :as db]
            [pos1.workflow.project :as wf]))

;; ----- in-memory store -----

(def ^:private state (atom nil))

(defn- reset-state! []
  (reset! state {:initialized  false
                 :accounts     {}
                 :projects     {}
                 :memberships  {}
                 :next-acct-id 1
                 :next-proj-id 1
                 :next-memb-id 1}))

;; ----- db mocks -----

(defn- mock-system-initialized? [_ds]
  (:initialized @state))

(defn- mock-mark-initialized! [_ds]
  (swap! state assoc :initialized true))

(defn- mock-find-account-by-id [_ds id]
  (get-in @state [:accounts id]))

(defn- mock-find-account-by-email [_ds email]
  (->> (:accounts @state)
       vals
       (filter #(= email (:email %)))
       first))

(defn- mock-insert-account!
  [_ds {:keys [name email role created-by]}]
  (let [id  (:next-acct-id @state)
        now (.toString (java.time.Instant/now))
        acc {:id         id
             :name       name
             :email      email
             :role       role
             :status     "active"
             :created-at now
             :created-by created-by}]
    (swap! state #(-> %
                      (assoc-in [:accounts id] acc)
                      (update :next-acct-id inc)))
    acc))

(defn- mock-update-account-status! [_ds id status]
  (swap! state assoc-in [:accounts id :status] status)
  (get-in @state [:accounts id]))

(defn- mock-list-accounts [_ds]
  (sort-by :id (vals (:accounts @state))))

(defn- mock-find-project-by-id [_ds id]
  (get-in @state [:projects id]))

(defn- mock-insert-project!
  [_ds {:keys [name created-by]}]
  (let [id  (:next-proj-id @state)
        now (.toString (java.time.Instant/now))
        prj {:id         id
             :name       name
             :status     "active"
             :created-at now
             :created-by created-by}]
    (swap! state #(-> %
                      (assoc-in [:projects id] prj)
                      (update :next-proj-id inc)))
    prj))

(defn- mock-update-project-status! [_ds id status]
  (swap! state assoc-in [:projects id :status] status)
  (get-in @state [:projects id]))

(defn- mock-list-projects [_ds]
  (sort-by :id (vals (:projects @state))))

(defn- mock-find-membership-by-id [_ds id]
  (get-in @state [:memberships id]))

(defn- mock-find-active-membership
  [_ds project-id account-id]
  (->> (:memberships @state)
       vals
       (filter #(and (= project-id (:project-id %))
                     (= account-id (:account-id %))
                     (= "active" (:status %))))
       first))

(defn- mock-insert-membership!
  [_ds {:keys [project-id account-id added-by]}]
  (let [id  (:next-memb-id @state)
        now (.toString (java.time.Instant/now))
        mem {:id         id
             :project-id project-id
             :account-id account-id
             :status     "active"
             :added-at   now
             :added-by   added-by}]
    (swap! state #(-> %
                      (assoc-in [:memberships id] mem)
                      (update :next-memb-id inc)))
    mem))

(defn- mock-update-membership-status! [_ds id status]
  (swap! state assoc-in
         [:memberships id :status] status)
  (get-in @state [:memberships id]))

(defn- mock-list-project-memberships [_ds project-id]
  (->> (:memberships @state)
       vals
       (filter #(and (= project-id (:project-id %))
                     (= "active" (:status %))))
       (sort-by :id)))

(defn- mock-insert-balance-sheet! [_ds {:keys [project-id]}]
  (let [now (.toString (java.time.Instant/now))]
    {:id         project-id
     :project-id project-id
     :created-at now}))

(defmacro with-mock-db [& body]
  `(do
     (reset-state!)
     (with-redefs
       [db/system-initialized?     mock-system-initialized?
        db/mark-initialized!       mock-mark-initialized!
        db/find-account-by-id      mock-find-account-by-id
        db/find-account-by-email   mock-find-account-by-email
        db/insert-account!         mock-insert-account!
        db/update-account-status!  mock-update-account-status!
        db/list-accounts           mock-list-accounts
        db/find-project-by-id      mock-find-project-by-id
        db/insert-project!         mock-insert-project!
        db/update-project-status!  mock-update-project-status!
        db/list-projects           mock-list-projects
        db/find-membership-by-id   mock-find-membership-by-id
        db/find-active-membership  mock-find-active-membership
        db/insert-membership!      mock-insert-membership!
        db/update-membership-status!
        mock-update-membership-status!
        db/list-project-memberships
        mock-list-project-memberships
        db/insert-balance-sheet!
        mock-insert-balance-sheet!]
       ~@body)))

;; ----- helpers -----

(def ^:private ds :mock-ds)

(defn- setup-admin! []
  (mock-insert-account!
    ds {:name "Admin" :email "admin@test.com"
        :role "admin" :created-by nil}))

(defn- setup-manager! []
  (mock-insert-account!
    ds {:name "Manager" :email "mgr@test.com"
        :role "manager" :created-by 1}))

(defn- setup-cashier! []
  (mock-insert-account!
    ds {:name "Cashier" :email "cash@test.com"
        :role "cashier" :created-by 1}))

(defn- error? [result]
  (:workflow/error result))

;; ==========================================================
;; CreateProject
;; ==========================================================

(deftest create-project-success
  (with-mock-db
    (testing "admin creates a project"
      (setup-admin!)
      (let [result (wf/create-project!
                     ds 1 "Project Alpha")]
        (is (not (error? result)))
        (is (= "Project Alpha"
               (get-in result [:project :name])))
        (is (= "active"
               (get-in result [:project :status])))
        (is (= 1
               (get-in result [:project :created-by])))))))

(deftest create-project-by-manager
  (with-mock-db
    (testing "manager can create a project"
      (setup-admin!)
      (setup-manager!)
      (let [result (wf/create-project!
                     ds 2 "Project Beta")]
        (is (not (error? result)))
        (is (= "Project Beta"
               (get-in result [:project :name])))))))

(deftest create-project-cashier-rejected
  (with-mock-db
    (testing "cashier cannot create a project"
      (setup-admin!)
      (setup-cashier!)
      (let [result (wf/create-project!
                     ds 2 "Project Gamma")]
        (is (error? result))
        (is (= "Only admins and managers can create projects"
               (:error result)))))))

(deftest create-project-unknown-user
  (with-mock-db
    (testing "unknown user cannot create a project"
      (let [result (wf/create-project!
                     ds 99 "Project X")]
        (is (error? result))
        (is (= "User not found" (:error result)))))))

;; ==========================================================
;; ArchiveProject
;; ==========================================================

(deftest archive-project-success
  (with-mock-db
    (testing "admin archives an active project"
      (setup-admin!)
      (wf/create-project! ds 1 "Project Alpha")
      (let [result (wf/archive-project! ds 1 1)]
        (is (not (error? result)))
        (is (= "archived"
               (get-in result [:project :status])))))))

(deftest archive-project-already-archived
  (with-mock-db
    (testing "cannot archive already-archived project"
      (setup-admin!)
      (wf/create-project! ds 1 "Project Alpha")
      (wf/archive-project! ds 1 1)
      (let [result (wf/archive-project! ds 1 1)]
        (is (error? result))
        (is (= "Project is not active"
               (:error result)))))))

(deftest archive-project-not-found
  (with-mock-db
    (testing "cannot archive non-existent project"
      (setup-admin!)
      (let [result (wf/archive-project! ds 1 99)]
        (is (error? result))
        (is (= "Project not found" (:error result)))))))

;; ==========================================================
;; AddMember
;; ==========================================================

(deftest add-member-success
  (with-mock-db
    (testing "admin adds a member to a project"
      (setup-admin!)
      (setup-cashier!)
      (wf/create-project! ds 1 "Project Alpha")
      (let [result (wf/add-member! ds 1 1 2)]
        (is (not (error? result)))
        (is (= 1 (get-in result
                         [:membership :project-id])))
        (is (= 2 (get-in result
                         [:membership :account-id])))
        (is (= "active"
               (get-in result
                       [:membership :status])))))))

(deftest add-member-already-member
  (with-mock-db
    (testing "cannot add duplicate member"
      (setup-admin!)
      (setup-cashier!)
      (wf/create-project! ds 1 "Project Alpha")
      (wf/add-member! ds 1 1 2)
      (let [result (wf/add-member! ds 1 1 2)]
        (is (error? result))
        (is (= "Account is already a member"
               (:error result)))))))

(deftest add-member-project-archived
  (with-mock-db
    (testing "cannot add member to archived project"
      (setup-admin!)
      (setup-cashier!)
      (wf/create-project! ds 1 "Project Alpha")
      (wf/archive-project! ds 1 1)
      (let [result (wf/add-member! ds 1 1 2)]
        (is (error? result))
        (is (= "Project is not active"
               (:error result)))))))

(deftest add-member-disabled-account
  (with-mock-db
    (testing "cannot add disabled account"
      (setup-admin!)
      (setup-cashier!)
      (mock-update-account-status! ds 2 "disabled")
      (wf/create-project! ds 1 "Project Alpha")
      (let [result (wf/add-member! ds 1 1 2)]
        (is (error? result))
        (is (= "Account is not active"
               (:error result)))))))

;; ==========================================================
;; RemoveMember
;; ==========================================================

(deftest remove-member-success
  (with-mock-db
    (testing "admin removes a member"
      (setup-admin!)
      (setup-cashier!)
      (wf/create-project! ds 1 "Project Alpha")
      (wf/add-member! ds 1 1 2)
      (let [result (wf/remove-member! ds 1 1 1)]
        (is (not (error? result)))
        (is (= "removed"
               (get-in result
                       [:membership :status])))))))

(deftest remove-member-cannot-remove-self
  (with-mock-db
    (testing "cannot remove yourself"
      (setup-admin!)
      (wf/create-project! ds 1 "Project Alpha")
      (wf/add-member! ds 1 1 1)
      (let [result (wf/remove-member! ds 1 1 1)]
        (is (error? result))
        (is (= "Cannot remove yourself"
               (:error result)))))))

(deftest remove-member-already-removed
  (with-mock-db
    (testing "cannot remove already-removed member"
      (setup-admin!)
      (setup-cashier!)
      (wf/create-project! ds 1 "Project Alpha")
      (wf/add-member! ds 1 1 2)
      (wf/remove-member! ds 1 1 1)
      (let [result (wf/remove-member! ds 1 1 1)]
        (is (error? result))
        (is (= "Membership is not active"
               (:error result)))))))

(deftest remove-member-wrong-project
  (with-mock-db
    (testing "membership must belong to the project"
      (setup-admin!)
      (setup-cashier!)
      (wf/create-project! ds 1 "Alpha")
      (wf/create-project! ds 1 "Beta")
      (wf/add-member! ds 1 1 2)
      (let [result (wf/remove-member! ds 1 2 1)]
        (is (error? result))
        (is (= "Membership does not belong to project"
               (:error result)))))))
