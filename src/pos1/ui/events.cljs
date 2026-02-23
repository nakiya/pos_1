(ns pos1.ui.events
  (:require [pos1.ui.db :as db]
            [re-frame.core :as rf]))

;; ----------------------------------------------------------
;; Helper: auth headers from db
;; ----------------------------------------------------------

(defn- auth-headers [db]
  (when-let [token (:session-token db)]
    {"Authorization" (str "Bearer " token)}))

;; ----------------------------------------------------------
;; HTTP effect handler
;; ----------------------------------------------------------

(rf/reg-fx
  :http
  (fn [{:keys [method url body on-success on-failure
               headers]}]
    (let [opts (cond-> {:method  (name method)
                        :headers (merge
                                   {"Content-Type"
                                    "application/json"
                                    "Accept"
                                    "application/json"}
                                   headers)}
                 body (assoc :body
                        (js/JSON.stringify
                          (clj->js body))))]
      (-> (js/fetch url (clj->js opts))
          (.then (fn [resp]
                   (.then (.json resp)
                          (fn [data]
                            (let [parsed (js->clj data
                                           :keywordize-keys
                                           true)]
                              (if (.-ok resp)
                                (rf/dispatch
                                  (conj on-success parsed))
                                (rf/dispatch
                                  (conj on-failure
                                    parsed))))))))
          (.catch (fn [err]
                    (rf/dispatch
                      (conj on-failure
                        {:error (.-message err)}))))))))

(rf/reg-fx
  :download-csv
  (fn [{:keys [url headers filename]}]
    (-> (js/fetch url (clj->js {:headers headers}))
        (.then (fn [resp]
                 (if (.-ok resp)
                   (.blob resp)
                   (throw (js/Error. "Download failed")))))
        (.then (fn [blob]
                 (let [obj-url (.createObjectURL js/URL blob)
                       a       (.createElement js/document "a")]
                   (set! (.-href a) obj-url)
                   (set! (.-download a) filename)
                   (.appendChild (.-body js/document) a)
                   (.click a)
                   (.removeChild (.-body js/document) a)
                   (.revokeObjectURL js/URL obj-url))))
        (.catch (fn [err]
                  (rf/dispatch
                    [:request-failure
                     {:error (.-message err)}]))))))

;; ----------------------------------------------------------
;; Navigation
;; ----------------------------------------------------------

(rf/reg-event-fx
  :navigate
  (fn [{:keys [db]} [_ page]]
    (cond-> {:db (assoc db :page page
                   :error nil :success nil)}
      (#{:projects :create-project} page)
      (assoc :dispatch [:fetch-projects]))))

;; ----------------------------------------------------------
;; Clear messages
;; ----------------------------------------------------------

(rf/reg-event-db
  :clear-messages
  (fn [db _]
    (assoc db :error nil :success nil)))

;; ----------------------------------------------------------
;; Initialize app-db
;; ----------------------------------------------------------

(rf/reg-event-fx
  :initialize
  (fn [_ _]
    {:db       db/default-db
     :dispatch [:check-session]}))

;; ----------------------------------------------------------
;; Auth: check existing session on startup
;; ----------------------------------------------------------

(rf/reg-event-fx
  :check-session
  (fn [{:keys [db]} _]
    (let [token (.getItem js/localStorage "session-token")]
      (if token
        {:db   (assoc db :session-token token)
         :http {:method     :get
                :url        "/api/auth/session"
                :headers    {"Authorization"
                             (str "Bearer " token)}
                :on-success [:check-session-success]
                :on-failure [:check-session-failure]}}
        {:dispatch [:check-system-ready]}))))

(rf/reg-event-fx
  :check-session-success
  (fn [{:keys [db]} [_ resp]]
    (let [user (:account resp)
          role (:role user)]
      {:db       (assoc db
                   :authenticated? true
                   :current-user   user
                   :system-ready?  true
                   :page           (if (= "admin" role)
                                     :accounts
                                     :projects))
       :dispatch (if (= "admin" role)
                   [:fetch-accounts]
                   [:fetch-projects])})))

(rf/reg-event-fx
  :check-session-failure
  (fn [{:keys [db]} _]
    (.removeItem js/localStorage "session-token")
    {:db       (assoc db
                 :session-token  nil
                 :authenticated? false
                 :current-user   nil)
     :dispatch [:check-system-ready]}))

(rf/reg-event-fx
  :check-system-ready
  (fn [_ _]
    {:http {:method     :get
            :url        "/api/health"
            :on-success [:check-system-ready-success]
            :on-failure [:check-system-ready-failure]}}))

(rf/reg-event-db
  :check-system-ready-success
  (fn [db [_ resp]]
    (let [ready? (boolean (:initialized resp))]
      (assoc db
        :system-ready? ready?
        :page          (if ready? :login :setup)))))

(rf/reg-event-db
  :check-system-ready-failure
  (fn [db _]
    (assoc db :page :setup :system-ready? false)))

;; ----------------------------------------------------------
;; Auth: login
;; ----------------------------------------------------------

(rf/reg-event-db
  :update-login-form
  (fn [db [_ field value]]
    (assoc-in db [:login-form field] value)))

(rf/reg-event-fx
  :submit-login
  (fn [{:keys [db]} _]
    (let [{:keys [email password]} (:login-form db)]
      {:db   (assoc db :loading? true :error nil)
       :http {:method     :post
              :url        "/api/auth/login"
              :body       {:email email :password password}
              :on-success [:login-success]
              :on-failure [:request-failure]}})))

(rf/reg-event-fx
  :login-success
  (fn [{:keys [db]} [_ resp]]
    (let [token (:token resp)
          user  (:account resp)
          role  (:role user)]
      (.setItem js/localStorage "session-token" token)
      {:db       (assoc db
                   :loading?       false
                   :authenticated? true
                   :session-token  token
                   :current-user   user
                   :system-ready?  true
                   :login-form     {:email "" :password ""}
                   :page           (if (= "admin" role)
                                     :accounts
                                     :projects))
       :dispatch (if (= "admin" role)
                   [:fetch-accounts]
                   [:fetch-projects])})))

;; ----------------------------------------------------------
;; Auth: logout
;; ----------------------------------------------------------

(rf/reg-event-fx
  :logout
  (fn [{:keys [db]} _]
    {:db   (assoc db :loading? true)
     :http {:method     :post
            :url        "/api/auth/logout"
            :headers    (auth-headers db)
            :on-success [:logout-success]
            :on-failure [:logout-success]}}))

(rf/reg-event-db
  :logout-success
  (fn [db _]
    (.removeItem js/localStorage "session-token")
    (merge db db/default-db
           {:system-ready? true
            :page          :login})))

;; ----------------------------------------------------------
;; Setup
;; ----------------------------------------------------------

(rf/reg-event-db
  :update-setup-form
  (fn [db [_ field value]]
    (assoc-in db [:setup-form field] value)))

(rf/reg-event-fx
  :submit-setup
  (fn [{:keys [db]} _]
    (let [{:keys [name email password]} (:setup-form db)]
      {:db   (assoc db :loading? true :error nil)
       :http {:method     :post
              :url        "/api/setup"
              :body       {:name     name
                           :email    email
                           :password password}
              :on-success [:setup-success]
              :on-failure [:request-failure]}})))

(rf/reg-event-fx
  :setup-success
  (fn [{:keys [db]} [_ _resp]]
    {:db       (assoc db
                 :loading?      false
                 :system-ready? true
                 :setup-form    {:name "" :email ""
                                 :password ""}
                 :success       "System initialized"
                 :page          :login)
     :dispatch-n []}))

;; ----------------------------------------------------------
;; Fetch accounts
;; ----------------------------------------------------------

(rf/reg-event-fx
  :fetch-accounts
  (fn [{:keys [db]} _]
    {:db   (assoc db :loading? true)
     :http {:method     :get
            :url        "/api/accounts"
            :headers    (auth-headers db)
            :on-success [:fetch-accounts-success]
            :on-failure [:request-failure]}}))

(rf/reg-event-db
  :fetch-accounts-success
  (fn [db [_ resp]]
    (let [accounts (:accounts resp)]
      (assoc db
        :loading?      false
        :accounts      accounts
        :system-ready? (boolean (seq accounts))))))

;; ----------------------------------------------------------
;; Create account
;; ----------------------------------------------------------

(rf/reg-event-db
  :update-create-form
  (fn [db [_ field value]]
    (assoc-in db [:create-form field] value)))

(rf/reg-event-fx
  :submit-create-account
  (fn [{:keys [db]} _]
    (let [{:keys [name email role password]}
          (:create-form db)]
      {:db   (assoc db :loading? true :error nil)
       :http {:method     :post
              :url        "/api/accounts"
              :body       {:name     name
                           :email    email
                           :role     role
                           :password password}
              :headers    (auth-headers db)
              :on-success [:create-account-success]
              :on-failure [:request-failure]}})))

(rf/reg-event-fx
  :create-account-success
  (fn [{:keys [db]} [_ resp]]
    {:db       (assoc db
                 :loading?    false
                 :create-form {:name     ""
                               :email    ""
                               :role     "cashier"
                               :password ""}
                 :success     "Account created")
     :dispatch [:fetch-accounts]}))

;; ----------------------------------------------------------
;; Disable / Enable account
;; ----------------------------------------------------------

(rf/reg-event-fx
  :disable-account
  (fn [{:keys [db]} [_ id]]
    {:db   (assoc db :loading? true :error nil)
     :http {:method     :put
            :url        (str "/api/accounts/" id "/disable")
            :on-success [:toggle-account-success
                         "Account disabled"]
            :on-failure [:request-failure]
            :headers    (auth-headers db)}}))

(rf/reg-event-fx
  :enable-account
  (fn [{:keys [db]} [_ id]]
    {:db   (assoc db :loading? true :error nil)
     :http {:method     :put
            :url        (str "/api/accounts/" id "/enable")
            :on-success [:toggle-account-success
                         "Account enabled"]
            :on-failure [:request-failure]
            :headers    (auth-headers db)}}))

(rf/reg-event-fx
  :toggle-account-success
  (fn [{:keys [db]} [_ message _resp]]
    {:db       (assoc db :loading? false :success message)
     :dispatch [:fetch-accounts]}))

;; ----------------------------------------------------------
;; Fetch projects
;; ----------------------------------------------------------

(rf/reg-event-fx
  :fetch-projects
  (fn [{:keys [db]} _]
    {:db   (assoc db :loading? true)
     :http {:method     :get
            :url        "/api/projects"
            :headers    (auth-headers db)
            :on-success [:fetch-projects-success]
            :on-failure [:request-failure]}}))

(rf/reg-event-db
  :fetch-projects-success
  (fn [db [_ resp]]
    (assoc db
      :loading? false
      :projects (:projects resp))))

;; ----------------------------------------------------------
;; Create project
;; ----------------------------------------------------------

(rf/reg-event-db
  :update-project-form
  (fn [db [_ field value]]
    (assoc-in db [:project-form field] value)))

(rf/reg-event-fx
  :submit-create-project
  (fn [{:keys [db]} _]
    (let [{:keys [name]} (:project-form db)]
      {:db   (assoc db :loading? true :error nil)
       :http {:method     :post
              :url        "/api/projects"
              :body       {:name name}
              :headers    (auth-headers db)
              :on-success [:create-project-success]
              :on-failure [:request-failure]}})))

(rf/reg-event-fx
  :create-project-success
  (fn [{:keys [db]} _]
    {:db       (assoc db
                 :loading?     false
                 :project-form {:name ""}
                 :success      "Project created")
     :dispatch [:fetch-projects]}))

;; ----------------------------------------------------------
;; Archive project
;; ----------------------------------------------------------

(rf/reg-event-fx
  :archive-project
  (fn [{:keys [db]} [_ id]]
    {:db   (assoc db :loading? true :error nil)
     :http {:method     :put
            :url        (str "/api/projects/" id "/archive")
            :headers    (auth-headers db)
            :on-success [:archive-project-success]
            :on-failure [:request-failure]}}))

(rf/reg-event-fx
  :archive-project-success
  (fn [{:keys [db]} _]
    {:db       (assoc db
                 :loading? false
                 :success  "Project archived")
     :dispatch [:fetch-projects]}))

;; ----------------------------------------------------------
;; Select project / view members
;; ----------------------------------------------------------

(rf/reg-event-fx
  :select-project
  (fn [{:keys [db]} [_ project]]
    (let [mgr? (#{"admin" "manager"}
                 (get-in db [:current-user :role]))]
      {:db         (assoc db
                     :selected-project project
                     :page             :project-detail)
       :dispatch-n (cond-> [[:fetch-balance-sheet (:id project)]]
                     mgr? (into [[:fetch-members (:id project)]
                                 [:fetch-accounts]]))})))

(rf/reg-event-fx
  :fetch-members
  (fn [{:keys [db]} [_ project-id]]
    {:db   (assoc db :loading? true)
     :http {:method     :get
            :url        (str "/api/projects/"
                          project-id "/members")
            :headers    (auth-headers db)
            :on-success [:fetch-members-success]
            :on-failure [:request-failure]}}))

(rf/reg-event-db
  :fetch-members-success
  (fn [db [_ resp]]
    (assoc db
      :loading? false
      :members  (:memberships resp))))

;; ----------------------------------------------------------
;; Add member to project
;; ----------------------------------------------------------

(rf/reg-event-db
  :update-add-member-form
  (fn [db [_ field value]]
    (assoc-in db [:add-member-form field] value)))

(rf/reg-event-fx
  :submit-add-member
  (fn [{:keys [db]} _]
    (let [project-id (get-in db [:selected-project :id])
          account-id (js/parseInt
                       (get-in db
                         [:add-member-form :account-id])
                       10)]
      {:db   (assoc db :loading? true :error nil)
       :http {:method     :post
              :url        (str "/api/projects/"
                            project-id "/members")
              :body       {:account-id account-id}
              :headers    (auth-headers db)
              :on-success [:add-member-success]
              :on-failure [:request-failure]}})))

(rf/reg-event-fx
  :add-member-success
  (fn [{:keys [db]} _]
    (let [project-id (get-in db [:selected-project :id])]
      {:db       (assoc db
                   :loading?        false
                   :add-member-form {:account-id ""}
                   :success         "Member added")
       :dispatch [:fetch-members project-id]})))

;; ----------------------------------------------------------
;; Remove member from project
;; ----------------------------------------------------------

(rf/reg-event-fx
  :remove-member
  (fn [{:keys [db]} [_ project-id membership-id]]
    {:db   (assoc db :loading? true :error nil)
     :http {:method     :delete
            :url        (str "/api/projects/"
                          project-id "/members/"
                          membership-id)
            :headers    (auth-headers db)
            :on-success [:remove-member-success]
            :on-failure [:request-failure]}}))

(rf/reg-event-fx
  :remove-member-success
  (fn [{:keys [db]} _]
    (let [project-id (get-in db [:selected-project :id])]
      {:db       (assoc db
                   :loading? false
                   :success  "Member removed")
       :dispatch [:fetch-members project-id]})))

;; ----------------------------------------------------------
;; Balance sheet
;; ----------------------------------------------------------

(rf/reg-event-fx
  :fetch-balance-sheet
  (fn [{:keys [db]} [_ project-id]]
    {:db   (assoc db :loading? true)
     :http {:method     :get
            :url        (str "/api/projects/"
                          project-id "/balance-sheet")
            :headers    (auth-headers db)
            :on-success [:fetch-balance-sheet-success]
            :on-failure [:request-failure]}}))

(rf/reg-event-db
  :fetch-balance-sheet-success
  (fn [db [_ resp]]
    (assoc db
      :loading?      false
      :balance-sheet (:balance-sheet resp))))

(rf/reg-event-db
  :update-entry-form
  (fn [db [_ field value]]
    (assoc-in db [:entry-form field] value)))

(rf/reg-event-fx
  :submit-post-entry
  (fn [{:keys [db]} _]
    (let [project-id (get-in db [:selected-project :id])
          {:keys [date description amount side]}
          (:entry-form db)]
      {:db   (assoc db :loading? true :error nil)
       :http {:method     :post
              :url        (str "/api/projects/"
                            project-id
                            "/balance-sheet/entries")
              :body       {:date        date
                           :description description
                           :amount      (js/parseFloat amount)
                           :side        side}
              :headers    (auth-headers db)
              :on-success [:post-entry-success]
              :on-failure [:request-failure]}})))

(rf/reg-event-fx
  :post-entry-success
  (fn [{:keys [db]} _]
    (let [project-id (get-in db [:selected-project :id])]
      {:db       (assoc db
                   :loading?   false
                   :entry-form {:date "" :description ""
                                :amount "" :side "debit"}
                   :success    "Entry posted")
       :dispatch [:fetch-balance-sheet project-id]})))

;; ----------------------------------------------------------
;; Edit entry
;; ----------------------------------------------------------

(rf/reg-event-db
  :start-edit-entry
  (fn [db [_ entry]]
    (assoc db
      :editing-entry entry
      :entry-form    {:date        (:date entry)
                      :description (:description entry)
                      :amount      (str (:amount entry))
                      :side        (:side entry)})))

(rf/reg-event-db
  :cancel-edit-entry
  (fn [db _]
    (assoc db
      :editing-entry nil
      :entry-form    {:date "" :description ""
                      :amount "" :side "debit"})))

(rf/reg-event-fx
  :submit-edit-entry
  (fn [{:keys [db]} _]
    (let [project-id (get-in db [:selected-project :id])
          entry-id   (:id (:editing-entry db))
          {:keys [date description amount side]}
          (:entry-form db)]
      {:db   (assoc db :loading? true :error nil)
       :http {:method     :put
              :url        (str "/api/projects/"
                            project-id
                            "/balance-sheet/entries/"
                            entry-id)
              :body       {:date        date
                           :description description
                           :amount      (js/parseFloat amount)
                           :side        side}
              :headers    (auth-headers db)
              :on-success [:edit-entry-success]
              :on-failure [:request-failure]}})))

(rf/reg-event-fx
  :edit-entry-success
  (fn [{:keys [db]} _]
    (let [project-id (get-in db [:selected-project :id])]
      {:db       (assoc db
                   :loading?      false
                   :editing-entry nil
                   :entry-form    {:date "" :description ""
                                   :amount "" :side "debit"}
                   :success       "Entry updated")
       :dispatch [:fetch-balance-sheet project-id]})))

;; ----------------------------------------------------------
;; Delete entry
;; ----------------------------------------------------------

(rf/reg-event-fx
  :delete-entry
  (fn [{:keys [db]} [_ entry-id]]
    (let [project-id (get-in db [:selected-project :id])]
      {:db   (assoc db :loading? true :error nil)
       :http {:method     :delete
              :url        (str "/api/projects/"
                            project-id
                            "/balance-sheet/entries/"
                            entry-id)
              :headers    (auth-headers db)
              :on-success [:delete-entry-success]
              :on-failure [:request-failure]}})))

(rf/reg-event-fx
  :delete-entry-success
  (fn [{:keys [db]} _]
    (let [project-id (get-in db [:selected-project :id])]
      {:db       (assoc db
                   :loading? false
                   :success  "Entry deleted")
       :dispatch [:fetch-balance-sheet project-id]})))

;; ----------------------------------------------------------
;; Export balance sheet CSV
;; ----------------------------------------------------------

(rf/reg-event-fx
  :export-balance-sheet-csv
  (fn [{:keys [db]} _]
    (let [project-id   (get-in db [:selected-project :id])
          project-name (get-in db [:selected-project :name])]
      {:download-csv
       {:url      (str "/api/projects/" project-id
                       "/balance-sheet/csv")
        :headers  (auth-headers db)
        :filename (str "balance-sheet-"
                       project-name ".csv")}})))

;; ----------------------------------------------------------
;; Generic failure
;; ----------------------------------------------------------

(rf/reg-event-db
  :request-failure
  (fn [db [_ resp]]
    (assoc db
      :loading? false
      :error    (or (:error resp) "Request failed"))))
