(ns pos1.handler.balance-sheet-test
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing
                                  use-fixtures]]
            [pos1.db :as db]
            [pos1.handler.account :as account]
            [pos1.handler.project :as project]
            [pos1.handler.balance-sheet :as handler]))

;; ----- temp-file SQLite fixture -----

(def ds-atom (atom nil))

(defn- tmp-db-fixture [f]
  (let [tmp  (java.io.File/createTempFile
               "pos1-bs-test" ".db")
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

(defn- admin-account []
  (db/find-account-by-id @ds-atom 1))

(defn- account-by-id [id]
  (db/find-account-by-id @ds-atom id))

(defn- req
  ([body]
   {:ds @ds-atom :body-params body})
  ([body session-account]
   {:ds              @ds-atom
    :body-params     body
    :session-account session-account})
  ([body session-account path-params]
   {:ds              @ds-atom
    :body-params     body
    :session-account session-account
    :path-params     path-params}))

(defn- setup! []
  (account/setup-handler
    {:ds          @ds-atom
     :body-params {:name     "Admin"
                   :email    "admin@test.com"
                   :password "admin123pw"}}))

(defn- create-accountant! []
  (account/create-account-handler
    {:ds              @ds-atom
     :body-params     {:name     "Accountant"
                       :email    "acct@test.com"
                       :role     "accountant"
                       :password "acctant1pw"}
     :session-account (admin-account)}))

(defn- create-cashier! []
  (account/create-account-handler
    {:ds              @ds-atom
     :body-params     {:name     "Cashier"
                       :email    "cash@test.com"
                       :role     "cashier"
                       :password "cashier1pw"}
     :session-account (admin-account)}))

(defn- create-project! []
  (project/create-project-handler
    (req {:name "Alpha"} (admin-account))))

(defn- add-member! [account-id]
  (project/add-member-handler
    (req {:account-id account-id}
         (admin-account) {:id "1"})))

(defn- entry-body []
  {:date        "2026-02-22"
   :description "Office supplies"
   :amount      42.50
   :side        "debit"})

;; ==========================================================
;; GET /api/projects/:id/balance-sheet
;; ==========================================================

(deftest get-balance-sheet-success
  (testing "returns balance sheet with totals"
    (setup!)
    (create-project!)
    (add-member! 1)
    ;; post an entry first
    (handler/post-entry-handler
      (req (entry-body) (admin-account) {:id "1"}))
    (let [resp (handler/get-balance-sheet-handler
                 (req {} (admin-account) {:id "1"}))]
      (is (= 200 (:status resp)))
      (is (= 1 (count
                 (get-in resp
                         [:body :balance-sheet :entries]))))
      (is (= 42.5
             (get-in resp
                     [:body :balance-sheet :total-debits]))))))

(deftest get-balance-sheet-not-found
  (testing "returns 404 for non-existent project"
    (setup!)
    (let [resp (handler/get-balance-sheet-handler
                 (req {} (admin-account) {:id "999"}))]
      (is (= 404 (:status resp))))))

(deftest get-balance-sheet-not-authenticated
  (testing "returns 401 without session"
    (setup!)
    (create-project!)
    (let [resp (handler/get-balance-sheet-handler
                 {:ds          @ds-atom
                  :path-params {:id "1"}})]
      (is (= 401 (:status resp))))))

;; ==========================================================
;; POST /api/projects/:id/balance-sheet/entries
;; ==========================================================

(deftest post-entry-success
  (testing "admin posts entry, returns 201"
    (setup!)
    (create-project!)
    (add-member! 1)
    (let [resp (handler/post-entry-handler
                 (req (entry-body) (admin-account)
                      {:id "1"}))]
      (is (= 201 (:status resp)))
      (is (= "Office supplies"
             (get-in resp [:body :entry :description])))
      (is (= "debit"
             (get-in resp [:body :entry :side]))))))

(deftest post-entry-by-accountant
  (testing "accountant member can post entry"
    (setup!)
    (create-accountant!)
    (create-project!)
    (add-member! 2)
    (let [resp (handler/post-entry-handler
                 (req (entry-body) (account-by-id 2)
                      {:id "1"}))]
      (is (= 201 (:status resp))))))

(deftest post-entry-cashier-rejected
  (testing "cashier cannot post entry"
    (setup!)
    (create-cashier!)
    (create-project!)
    (add-member! 2)
    (let [resp (handler/post-entry-handler
                 (req (entry-body) (account-by-id 2)
                      {:id "1"}))]
      (is (= 400 (:status resp))))))

(deftest post-entry-non-member-rejected
  (testing "non-member cannot post entry"
    (setup!)
    (create-accountant!)
    (create-project!)
    ;; accountant is not added as member
    (let [resp (handler/post-entry-handler
                 (req (entry-body) (account-by-id 2)
                      {:id "1"}))]
      (is (= 400 (:status resp))))))

(deftest post-entry-not-authenticated
  (testing "returns 401 without session"
    (setup!)
    (create-project!)
    (let [resp (handler/post-entry-handler
                 {:ds          @ds-atom
                  :body-params (entry-body)
                  :path-params {:id "1"}})]
      (is (= 401 (:status resp))))))

;; ==========================================================
;; PUT /api/projects/:id/balance-sheet/entries/:eid
;; ==========================================================

(deftest edit-entry-success
  (testing "admin edits entry, returns 200"
    (setup!)
    (create-project!)
    (add-member! 1)
    (handler/post-entry-handler
      (req (entry-body) (admin-account) {:id "1"}))
    (let [resp (handler/edit-entry-handler
                 (req {:date        "2026-02-23"
                       :description "Updated supplies"
                       :amount      99.00
                       :side        "credit"}
                   (admin-account) {:id "1" :eid "1"}))]
      (is (= 200 (:status resp)))
      (is (= "Updated supplies"
             (get-in resp [:body :entry :description])))
      (is (= "credit"
             (get-in resp [:body :entry :side]))))))

(deftest edit-entry-not-authenticated
  (testing "returns 401 without session"
    (setup!)
    (create-project!)
    (let [resp (handler/edit-entry-handler
                 {:ds          @ds-atom
                  :body-params (entry-body)
                  :path-params {:id "1" :eid "1"}})]
      (is (= 401 (:status resp))))))

;; ==========================================================
;; DELETE /api/projects/:id/balance-sheet/entries/:eid
;; ==========================================================

(deftest delete-entry-success
  (testing "admin deletes entry, returns 200"
    (setup!)
    (create-project!)
    (add-member! 1)
    (handler/post-entry-handler
      (req (entry-body) (admin-account) {:id "1"}))
    (let [resp (handler/delete-entry-handler
                 (req {} (admin-account)
                      {:id "1" :eid "1"}))]
      (is (= 200 (:status resp)))
      (is (true? (get-in resp [:body :deleted]))))
    ;; verify entry is gone
    (let [resp (handler/get-balance-sheet-handler
                 (req {} (admin-account) {:id "1"}))]
      (is (= 0 (count
                 (get-in resp
                         [:body :balance-sheet :entries])))))))

(deftest delete-entry-cashier-rejected
  (testing "cashier cannot delete entry"
    (setup!)
    (create-cashier!)
    (create-project!)
    (add-member! 1)
    (add-member! 2)
    (handler/post-entry-handler
      (req (entry-body) (admin-account) {:id "1"}))
    (let [resp (handler/delete-entry-handler
                 (req {} (account-by-id 2)
                      {:id "1" :eid "1"}))]
      (is (= 400 (:status resp))))))

;; ==========================================================
;; GET /api/projects/:id/balance-sheet/csv
;; ==========================================================

(deftest export-csv-success
  (testing "returns CSV with header, entries, and totals"
    (setup!)
    (create-project!)
    (add-member! 1)
    (handler/post-entry-handler
      (req (entry-body) (admin-account) {:id "1"}))
    (let [resp (handler/export-csv-handler
                 (req {} (admin-account) {:id "1"}))]
      (is (= 200 (:status resp)))
      (is (str/includes?
            (get-in resp [:headers "Content-Type"])
            "text/csv"))
      (is (str/includes?
            (get-in resp [:headers "Content-Disposition"])
            "balance-sheet-1.csv"))
      (let [body (:body resp)]
        (is (str/includes?
              body
              "Date,Description,Amount,Side,Posted By,Posted At"))
        (is (str/includes? body "Office supplies"))
        (is (str/includes? body "Admin"))
        (is (str/includes? body "Totals"))))))

(deftest export-csv-escapes-commas
  (testing "descriptions with commas are properly escaped"
    (setup!)
    (create-project!)
    (add-member! 1)
    (handler/post-entry-handler
      (req {:date        "2026-02-22"
            :description "Rent, utilities"
            :amount      100.0
            :side        "debit"}
        (admin-account) {:id "1"}))
    (let [resp (handler/export-csv-handler
                 (req {} (admin-account) {:id "1"}))]
      (is (= 200 (:status resp)))
      (is (str/includes?
            (:body resp) "\"Rent, utilities\"")))))

(deftest export-csv-not-authenticated
  (testing "returns 401 without session"
    (setup!)
    (create-project!)
    (let [resp (handler/export-csv-handler
                 {:ds          @ds-atom
                  :path-params {:id "1"}})]
      (is (= 401 (:status resp))))))

(deftest export-csv-not-found
  (testing "returns 404 for non-existent project"
    (setup!)
    (let [resp (handler/export-csv-handler
                 (req {} (admin-account) {:id "999"}))]
      (is (= 404 (:status resp))))))
