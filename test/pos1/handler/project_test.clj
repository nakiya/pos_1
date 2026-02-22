(ns pos1.handler.project-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing
                                  use-fixtures]]
            [pos1.db :as db]
            [pos1.handler.account :as account]
            [pos1.handler.project :as handler]))

;; ----- temp-file SQLite fixture -----

(def ds-atom (atom nil))

(defn- tmp-db-fixture [f]
  (let [tmp  (java.io.File/createTempFile
               "pos1-proj-test" ".db")
        path (.getAbsolutePath tmp)
        ds   (db/datasource path)]
    (try
      (db/migrate! ds)
      (reset! ds-atom ds)
      (f)
      (finally
        (reset! ds-atom nil)
        (io/delete-file tmp true)))))

(use-fixtures :each tmp-db-fixture)

;; ----- request helpers -----

(defn- req
  ([body]
   {:ds @ds-atom :body-params body})
  ([body user-id]
   {:ds          @ds-atom
    :body-params body
    :headers     {"x-user-id" (str user-id)}})
  ([body user-id path-params]
   {:ds          @ds-atom
    :body-params body
    :headers     {"x-user-id" (str user-id)}
    :path-params path-params}))

(defn- setup! []
  (account/setup-handler
    {:ds          @ds-atom
     :body-params {:name  "Admin"
                   :email "admin@test.com"}}))

(defn- create-cashier! []
  (account/create-account-handler
    {:ds          @ds-atom
     :body-params {:name  "Cashier"
                   :email "cash@test.com"
                   :role  "cashier"}
     :headers     {"x-admin-id" "1"}}))

(defn- create-manager! []
  (account/create-account-handler
    {:ds          @ds-atom
     :body-params {:name  "Manager"
                   :email "mgr@test.com"
                   :role  "manager"}
     :headers     {"x-admin-id" "1"}}))

;; ==========================================================
;; POST /api/projects
;; ==========================================================

(deftest create-project-success
  (testing "admin creates project, returns 201"
    (setup!)
    (let [resp (handler/create-project-handler
                 (req {:name "Alpha"} 1))]
      (is (= 201 (:status resp)))
      (is (= "Alpha"
             (get-in resp [:body :project :name])))
      (is (= "active"
             (get-in resp [:body :project :status]))))))

(deftest create-project-missing-user-header
  (testing "returns 401 without X-User-Id"
    (setup!)
    (let [resp (handler/create-project-handler
                 (req {:name "Alpha"}))]
      (is (= 401 (:status resp))))))

(deftest create-project-cashier-rejected
  (testing "cashier cannot create project"
    (setup!)
    (create-cashier!)
    (let [resp (handler/create-project-handler
                 (req {:name "Alpha"} 2))]
      (is (= 400 (:status resp))))))

;; ==========================================================
;; GET /api/projects
;; ==========================================================

(deftest list-projects-returns-all
  (testing "lists created projects"
    (setup!)
    (handler/create-project-handler
      (req {:name "Alpha"} 1))
    (handler/create-project-handler
      (req {:name "Beta"} 1))
    (let [resp (handler/list-projects-handler
                 {:ds @ds-atom})]
      (is (= 200 (:status resp)))
      (is (= 2 (count
                 (get-in resp [:body :projects])))))))

;; ==========================================================
;; PUT /api/projects/:id/archive
;; ==========================================================

(deftest archive-project-success
  (testing "admin archives project, returns 200"
    (setup!)
    (handler/create-project-handler
      (req {:name "Alpha"} 1))
    (let [resp (handler/archive-project-handler
                 (req {} 1 {:id "1"}))]
      (is (= 200 (:status resp)))
      (is (= "archived"
             (get-in resp [:body :project :status]))))))

(deftest archive-project-twice-returns-400
  (testing "archiving archived project returns 400"
    (setup!)
    (handler/create-project-handler
      (req {:name "Alpha"} 1))
    (handler/archive-project-handler
      (req {} 1 {:id "1"}))
    (let [resp (handler/archive-project-handler
                 (req {} 1 {:id "1"}))]
      (is (= 400 (:status resp))))))

;; ==========================================================
;; POST /api/projects/:id/members
;; ==========================================================

(deftest add-member-success
  (testing "admin adds cashier to project, returns 201"
    (setup!)
    (create-cashier!)
    (handler/create-project-handler
      (req {:name "Alpha"} 1))
    (let [resp (handler/add-member-handler
                 (req {:account-id 2} 1 {:id "1"}))]
      (is (= 201 (:status resp)))
      (is (= "active"
             (get-in resp
                     [:body :membership :status]))))))

(deftest add-member-duplicate-returns-400
  (testing "adding same member twice returns 400"
    (setup!)
    (create-cashier!)
    (handler/create-project-handler
      (req {:name "Alpha"} 1))
    (handler/add-member-handler
      (req {:account-id 2} 1 {:id "1"}))
    (let [resp (handler/add-member-handler
                 (req {:account-id 2} 1 {:id "1"}))]
      (is (= 400 (:status resp))))))

;; ==========================================================
;; DELETE /api/projects/:id/members/:mid
;; ==========================================================

(deftest remove-member-success
  (testing "admin removes member, returns 200"
    (setup!)
    (create-cashier!)
    (handler/create-project-handler
      (req {:name "Alpha"} 1))
    (handler/add-member-handler
      (req {:account-id 2} 1 {:id "1"}))
    (let [resp (handler/remove-member-handler
                 (req {} 1 {:id "1" :mid "1"}))]
      (is (= 200 (:status resp)))
      (is (= "removed"
             (get-in resp
                     [:body :membership :status]))))))

(deftest remove-member-missing-header
  (testing "returns 401 without X-User-Id"
    (setup!)
    (let [resp (handler/remove-member-handler
                 {:ds          @ds-atom
                  :path-params {:id "1" :mid "1"}})]
      (is (= 401 (:status resp))))))

;; ==========================================================
;; GET /api/projects/:id/members
;; ==========================================================

(deftest list-members-returns-active
  (testing "lists active members"
    (setup!)
    (create-cashier!)
    (create-manager!)
    (handler/create-project-handler
      (req {:name "Alpha"} 1))
    (handler/add-member-handler
      (req {:account-id 2} 1 {:id "1"}))
    (handler/add-member-handler
      (req {:account-id 3} 1 {:id "1"}))
    (let [resp (handler/list-members-handler
                 {:ds          @ds-atom
                  :path-params {:id "1"}})]
      (is (= 200 (:status resp)))
      (is (= 2 (count
                 (get-in resp
                         [:body :memberships])))))))
