(ns pos1.ui.events
  (:require [pos1.ui.db :as db]
            [re-frame.core :as rf]))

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
    {:db db/default-db
     :dispatch [:fetch-accounts]}))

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
    (let [{:keys [name email]} (:setup-form db)]
      {:db   (assoc db :loading? true :error nil)
       :http {:method     :post
              :url        "/api/setup"
              :body       {:name name :email email}
              :on-success [:setup-success]
              :on-failure [:request-failure]}})))

(rf/reg-event-fx
  :setup-success
  (fn [{:keys [db]} [_ resp]]
    {:db       (assoc db
                 :loading?      false
                 :system-ready? true
                 :setup-form    {:name "" :email ""}
                 :success       "System initialized"
                 :page          :accounts)
     :dispatch [:fetch-accounts]}))

;; ----------------------------------------------------------
;; Fetch accounts
;; ----------------------------------------------------------

(rf/reg-event-fx
  :fetch-accounts
  (fn [{:keys [db]} _]
    {:db   (assoc db :loading? true)
     :http {:method     :get
            :url        "/api/accounts"
            :on-success [:fetch-accounts-success]
            :on-failure [:request-failure]}}))

(rf/reg-event-db
  :fetch-accounts-success
  (fn [db [_ resp]]
    (let [accounts (:accounts resp)]
      (assoc db
        :loading?      false
        :accounts      accounts
        :system-ready? (seq accounts)))))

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
    (let [{:keys [name email role]} (:create-form db)]
      {:db   (assoc db :loading? true :error nil)
       :http {:method     :post
              :url        "/api/accounts"
              :body       {:name name :email email :role role}
              :headers    {"X-Admin-Id" "1"}
              :on-success [:create-account-success]
              :on-failure [:request-failure]}})))

(rf/reg-event-fx
  :create-account-success
  (fn [{:keys [db]} [_ resp]]
    {:db       (assoc db
                 :loading?    false
                 :create-form {:name  ""
                               :email ""
                               :role  "cashier"}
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
            :headers    {"X-Admin-Id" "1"}}}))

(rf/reg-event-fx
  :enable-account
  (fn [{:keys [db]} [_ id]]
    {:db   (assoc db :loading? true :error nil)
     :http {:method     :put
            :url        (str "/api/accounts/" id "/enable")
            :on-success [:toggle-account-success
                         "Account enabled"]
            :on-failure [:request-failure]
            :headers    {"X-Admin-Id" "1"}}}))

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
              :headers    {"X-User-Id" "1"}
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
            :headers    {"X-User-Id" "1"}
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
    {:db         (assoc db
                   :selected-project project
                   :page             :project-detail)
     :dispatch-n [[:fetch-members (:id project)]
                  [:fetch-accounts]]}))

(rf/reg-event-fx
  :fetch-members
  (fn [{:keys [db]} [_ project-id]]
    {:db   (assoc db :loading? true)
     :http {:method     :get
            :url        (str "/api/projects/"
                          project-id "/members")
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
              :headers    {"X-User-Id" "1"}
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
            :headers    {"X-User-Id" "1"}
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
;; Generic failure
;; ----------------------------------------------------------

(rf/reg-event-db
  :request-failure
  (fn [db [_ resp]]
    (assoc db
      :loading? false
      :error    (or (:error resp) "Request failed"))))
