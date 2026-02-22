(ns pos1.ui.views
  (:require [re-frame.core :as rf]
            [reagent.core :as r]))

;; ----------------------------------------------------------
;; Shared components
;; ----------------------------------------------------------

(defn messages []
  (let [error   @(rf/subscribe [:error])
        success @(rf/subscribe [:success])]
    [:div
     (when error
       [:div.message.error
        [:span error]
        [:button.close {:on-click #(rf/dispatch
                                     [:clear-messages])}
         "\u00d7"]])
     (when success
       [:div.message.success
        [:span success]
        [:button.close {:on-click #(rf/dispatch
                                     [:clear-messages])}
         "\u00d7"]])]))

(defn nav []
  (let [page    @(rf/subscribe [:page])
        ready?  @(rf/subscribe [:system-ready?])]
    [:nav
     [:div.nav-brand "POS1"]
     [:div.nav-links
      (when-not ready?
        [:button.nav-btn
         {:class    (when (= page :setup) "active")
          :on-click #(rf/dispatch [:navigate :setup])}
         "Setup"])
      (when ready?
        [:button.nav-btn
         {:class    (when (= page :accounts) "active")
          :on-click #(rf/dispatch [:navigate :accounts])}
         "Accounts"])
      (when ready?
        [:button.nav-btn
         {:class    (when (= page :create) "active")
          :on-click #(rf/dispatch [:navigate :create])}
         "Create Account"])
      (when ready?
        [:button.nav-btn
         {:class    (when (#{:projects :create-project
                             :project-detail} page)
                      "active")
          :on-click #(rf/dispatch [:navigate :projects])}
         "Projects"])]]))

;; ----------------------------------------------------------
;; Setup page
;; ----------------------------------------------------------

(defn setup-page []
  (let [form     @(rf/subscribe [:setup-form])
        loading? @(rf/subscribe [:loading?])]
    [:div.page
     [:h2 "System Setup"]
     [:p.subtitle "Create the initial admin account"]
     [:form.form
      {:on-submit (fn [e]
                    (.preventDefault e)
                    (rf/dispatch [:submit-setup]))}
      [:div.field
       [:label "Name"]
       [:input {:type      "text"
                :value     (:name form)
                :on-change #(rf/dispatch
                              [:update-setup-form
                               :name
                               (.. % -target -value)])
                :required  true}]]
      [:div.field
       [:label "Email"]
       [:input {:type      "email"
                :value     (:email form)
                :on-change #(rf/dispatch
                              [:update-setup-form
                               :email
                               (.. % -target -value)])
                :required  true}]]
      [:button.btn.primary
       {:type     "submit"
        :disabled loading?}
       (if loading? "Initializing..." "Initialize System")]]]))

;; ----------------------------------------------------------
;; Account list page
;; ----------------------------------------------------------

(defn account-row [{:keys [id name email role status]}]
  (let [active? (= status "active")
        admin?  (= role "admin")]
    [:tr {:key id}
     [:td id]
     [:td name]
     [:td email]
     [:td.role role]
     [:td [:span.badge {:class status} status]]
     [:td
      (when-not admin?
        (if active?
          [:button.btn.small.danger
           {:on-click #(rf/dispatch
                         [:disable-account id])}
           "Disable"]
          [:button.btn.small.success
           {:on-click #(rf/dispatch
                         [:enable-account id])}
           "Enable"]))]]))

(defn accounts-page []
  (let [accounts @(rf/subscribe [:accounts])
        loading? @(rf/subscribe [:loading?])]
    [:div.page
     [:div.page-header
      [:h2 "Accounts"]
      [:button.btn.primary
       {:on-click #(rf/dispatch [:navigate :create])}
       "New Account"]]
     (if (and loading? (empty? accounts))
       [:p "Loading..."]
       [:table.table
        [:thead
         [:tr
          [:th "ID"]
          [:th "Name"]
          [:th "Email"]
          [:th "Role"]
          [:th "Status"]
          [:th "Actions"]]]
        [:tbody
         (for [acct accounts]
           ^{:key (:id acct)}
           [account-row acct])]])]))

;; ----------------------------------------------------------
;; Create account page
;; ----------------------------------------------------------

(defn create-account-page []
  (let [form     @(rf/subscribe [:create-form])
        loading? @(rf/subscribe [:loading?])]
    [:div.page
     [:h2 "Create Account"]
     [:form.form
      {:on-submit (fn [e]
                    (.preventDefault e)
                    (rf/dispatch [:submit-create-account]))}
      [:div.field
       [:label "Name"]
       [:input {:type      "text"
                :value     (:name form)
                :on-change #(rf/dispatch
                              [:update-create-form
                               :name
                               (.. % -target -value)])
                :required  true}]]
      [:div.field
       [:label "Email"]
       [:input {:type      "email"
                :value     (:email form)
                :on-change #(rf/dispatch
                              [:update-create-form
                               :email
                               (.. % -target -value)])
                :required  true}]]
      [:div.field
       [:label "Role"]
       [:select {:value     (:role form)
                 :on-change #(rf/dispatch
                               [:update-create-form
                                :role
                                (.. % -target -value)])}
        [:option {:value "cashier"} "Cashier"]
        [:option {:value "manager"} "Manager"]
        [:option {:value "inventory_clerk"}
         "Inventory Clerk"]
        [:option {:value "accountant"} "Accountant"]]]
      [:button.btn.primary
       {:type     "submit"
        :disabled loading?}
       (if loading? "Creating..." "Create Account")]]]))

;; ----------------------------------------------------------
;; Project list page
;; ----------------------------------------------------------

(defn project-row
  [{:keys [id name status created-at]}]
  (let [active? (= status "active")]
    [:tr {:key id}
     [:td id]
     [:td.project-name
      {:on-click #(rf/dispatch
                    [:select-project
                     {:id id :name name :status status}])
       :style    {:cursor "pointer"
                  :color  "#4a6cf7"}}
      name]
     [:td [:span.badge {:class status} status]]
     [:td created-at]
     [:td
      (when active?
        [:button.btn.small.danger
         {:on-click #(rf/dispatch [:archive-project id])}
         "Archive"])]]))

(defn projects-page []
  (let [projects @(rf/subscribe [:projects])
        loading? @(rf/subscribe [:loading?])]
    [:div.page
     [:div.page-header
      [:h2 "Projects"]
      [:button.btn.primary
       {:on-click #(rf/dispatch
                     [:navigate :create-project])}
       "New Project"]]
     (if (and loading? (empty? projects))
       [:p "Loading..."]
       [:table.table
        [:thead
         [:tr
          [:th "ID"]
          [:th "Name"]
          [:th "Status"]
          [:th "Created"]
          [:th "Actions"]]]
        [:tbody
         (for [proj projects]
           ^{:key (:id proj)}
           [project-row proj])]])]))

;; ----------------------------------------------------------
;; Create project page
;; ----------------------------------------------------------

(defn create-project-page []
  (let [form     @(rf/subscribe [:project-form])
        loading? @(rf/subscribe [:loading?])]
    [:div.page
     [:h2 "Create Project"]
     [:form.form
      {:on-submit (fn [e]
                    (.preventDefault e)
                    (rf/dispatch [:submit-create-project]))}
      [:div.field
       [:label "Project Name"]
       [:input {:type      "text"
                :value     (:name form)
                :on-change #(rf/dispatch
                              [:update-project-form
                               :name
                               (.. % -target -value)])
                :required  true}]]
      [:button.btn.primary
       {:type     "submit"
        :disabled loading?}
       (if loading? "Creating..." "Create Project")]]]))

;; ----------------------------------------------------------
;; Project detail / members page
;; ----------------------------------------------------------

(defn member-row [project-id
                  {:keys [id account-id status
                          added-at]}]
  (let [active? (= status "active")]
    [:tr {:key id}
     [:td id]
     [:td account-id]
     [:td [:span.badge {:class status} status]]
     [:td added-at]
     [:td
      (when active?
        [:button.btn.small.danger
         {:on-click #(rf/dispatch
                       [:remove-member project-id id])}
         "Remove"])]]))

(defn project-detail-page []
  (let [project  @(rf/subscribe [:selected-project])
        members  @(rf/subscribe [:members])
        accounts @(rf/subscribe [:accounts])
        form     @(rf/subscribe [:add-member-form])
        loading? @(rf/subscribe [:loading?])]
    (when project
      [:div.page
       [:div.page-header
        [:div
         [:h2 (:name project)]
         [:p.subtitle
          (str "Project #" (:id project)
            " \u2014 " (:status project))]]
        [:button.btn.small
         {:on-click #(rf/dispatch [:navigate :projects])}
         "\u2190 Back"]]

       ;; Add member form
       [:div.member-add
        [:h3 "Add Member"]
        [:form.form.inline-form
         {:on-submit (fn [e]
                       (.preventDefault e)
                       (rf/dispatch [:submit-add-member]))}
         [:div.field
          [:label "Account"]
          [:select
           {:value     (:account-id form)
            :on-change #(rf/dispatch
                          [:update-add-member-form
                           :account-id
                           (.. % -target -value)])}
           [:option {:value ""} "Select account..."]
           (for [acct accounts
                 :when (= (:status acct) "active")]
             ^{:key (:id acct)}
             [:option {:value (:id acct)}
              (str (:name acct)
                " (" (:email acct) ")")])]]
         [:button.btn.primary.small
          {:type     "submit"
           :disabled (or loading?
                       (= "" (:account-id form)))}
          "Add"]]]

       ;; Members table
       [:h3 {:style {:margin-top "24px"
                      :margin-bottom "12px"}}
        "Members"]
       (if (empty? members)
         [:p.subtitle "No members yet"]
         [:table.table
          [:thead
           [:tr
            [:th "ID"]
            [:th "Account"]
            [:th "Status"]
            [:th "Added"]
            [:th "Actions"]]]
          [:tbody
           (for [m members]
             ^{:key (:id m)}
             [member-row (:id project) m])]])])))

;; ----------------------------------------------------------
;; Root
;; ----------------------------------------------------------

(defn root []
  (let [page @(rf/subscribe [:page])]
    [:div#root
     [nav]
     [messages]
     [:main
      (case page
        :setup          [setup-page]
        :accounts       [accounts-page]
        :create         [create-account-page]
        :projects       [projects-page]
        :create-project [create-project-page]
        :project-detail [project-detail-page]
        [accounts-page])]]))
