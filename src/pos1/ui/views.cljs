(ns pos1.ui.views
  (:require [re-frame.core :as rf]
            [reagent.core :as r]))

(declare balance-sheet-section)

;; ----------------------------------------------------------
;; Shared components
;; ----------------------------------------------------------

(defn messages []
  (let [error   @(rf/subscribe [:error])
        success @(rf/subscribe [:success])]
    [:div
     (when error
       [:div.alert.alert-error
        {:role "alert"}
        [:span error]
        [:button.btn.btn-ghost.btn-xs
         {:on-click #(rf/dispatch [:clear-messages])}
         "\u00d7"]])
     (when success
       [:div.alert.alert-success
        {:role "alert"}
        [:span success]
        [:button.btn.btn-ghost.btn-xs
         {:on-click #(rf/dispatch [:clear-messages])}
         "\u00d7"]])]))

(defn nav []
  (let [page    @(rf/subscribe [:page])
        ready?  @(rf/subscribe [:system-ready?])
        auth?   @(rf/subscribe [:authenticated?])
        user    @(rf/subscribe [:current-user])
        role    (:role user)
        admin?  (= "admin" role)]
    [:nav.navbar.bg-base-300
     [:div.navbar-start
      [:span.text-xl.font-bold.mr-8 "POS1"]
      [:div.flex.gap-1
       (when-not ready?
         [:button.btn.btn-ghost.btn-sm.nav-btn
          {:class    (when (= page :setup) "btn-active")
           :on-click #(rf/dispatch [:navigate :setup])}
          "Setup"])
       (when (and ready? auth? admin?)
         [:button.btn.btn-ghost.btn-sm.nav-btn
          {:class    (when (= page :accounts) "btn-active")
           :on-click #(rf/dispatch [:navigate :accounts])}
          "Accounts"])
       (when (and ready? auth?)
         [:button.btn.btn-ghost.btn-sm.nav-btn
          {:class    (when (#{:projects :create-project
                              :project-detail} page)
                       "btn-active")
           :on-click #(rf/dispatch [:navigate :projects])}
          "Projects"])]]
     (when auth?
       [:div.navbar-end.flex.items-center.gap-3
        [:span.text-sm.opacity-70.subtitle (:name user)]
        [:button.btn.btn-sm.btn-outline
         {:on-click #(rf/dispatch [:logout])}
         "Logout"]])]))

;; ----------------------------------------------------------
;; Setup page
;; ----------------------------------------------------------

(defn setup-page []
  (let [form     @(rf/subscribe [:setup-form])
        loading? @(rf/subscribe [:loading?])]
    [:div.page
     [:h2.text-2xl.font-bold.mb-2 "System Setup"]
     [:p.text-sm.opacity-60.mb-6 "Create the initial admin account"]
     [:form.max-w-sm
      {:on-submit (fn [e]
                    (.preventDefault e)
                    (rf/dispatch [:submit-setup]))}
      [:fieldset.fieldset
       [:label.fieldset-label "Name"]
       [:input.input.input-bordered.w-full
        {:type      "text"
         :value     (:name form)
         :on-change #(rf/dispatch
                       [:update-setup-form
                        :name
                        (.. % -target -value)])
         :required  true}]]
      [:fieldset.fieldset
       [:label.fieldset-label "Email"]
       [:input.input.input-bordered.w-full
        {:type      "email"
         :value     (:email form)
         :on-change #(rf/dispatch
                       [:update-setup-form
                        :email
                        (.. % -target -value)])
         :required  true}]]
      [:fieldset.fieldset
       [:label.fieldset-label "Password"]
       [:input.input.input-bordered.w-full
        {:type      "password"
         :value     (:password form)
         :on-change #(rf/dispatch
                       [:update-setup-form
                        :password
                        (.. % -target -value)])
         :min-length 8
         :required  true}]]
      [:div.mt-4
       [:button.btn.btn-primary
        {:type     "submit"
         :disabled loading?}
        (if loading? "Initializing..." "Initialize System")]]]]))

;; ----------------------------------------------------------
;; Login page
;; ----------------------------------------------------------

(defn login-page []
  (let [form     @(rf/subscribe [:login-form])
        loading? @(rf/subscribe [:loading?])]
    [:div.page
     [:h2.text-2xl.font-bold.mb-2 "Login"]
     [:p.text-sm.opacity-60.mb-6 "Sign in to your account"]
     [:form.max-w-sm
      {:on-submit (fn [e]
                    (.preventDefault e)
                    (rf/dispatch [:submit-login]))}
      [:fieldset.fieldset
       [:label.fieldset-label "Email"]
       [:input.input.input-bordered.w-full
        {:type      "email"
         :value     (:email form)
         :on-change #(rf/dispatch
                       [:update-login-form
                        :email
                        (.. % -target -value)])
         :required  true}]]
      [:fieldset.fieldset
       [:label.fieldset-label "Password"]
       [:input.input.input-bordered.w-full
        {:type      "password"
         :value     (:password form)
         :on-change #(rf/dispatch
                       [:update-login-form
                        :password
                        (.. % -target -value)])
         :required  true}]]
      [:div.mt-4
       [:button.btn.btn-primary
        {:type     "submit"
         :disabled loading?}
        (if loading? "Signing in..." "Sign In")]]]]))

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
     [:td.role.capitalize role]
     [:td [:span.badge
           {:class (if active?
                     "badge-success"
                     "badge-error")}
           status]]
     [:td
      (when-not admin?
        (if active?
          [:button.btn.btn-error.btn-sm
           {:on-click #(rf/dispatch
                         [:disable-account id])}
           "Disable"]
          [:button.btn.btn-success.btn-sm
           {:on-click #(rf/dispatch
                         [:enable-account id])}
           "Enable"]))]]))

(defn accounts-page []
  (let [accounts @(rf/subscribe [:accounts])
        loading? @(rf/subscribe [:loading?])]
    [:div.page
     [:div.flex.items-center.justify-between.mb-4
      [:h2.text-2xl.font-bold "Accounts"]
      [:button.btn.btn-primary
       {:on-click #(rf/dispatch [:navigate :create])}
       "New Account"]]
     (if (and loading? (empty? accounts))
       [:p "Loading..."]
       [:table.table.table-zebra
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
     [:h2.text-2xl.font-bold.mb-4 "Create Account"]
     [:form.max-w-sm
      {:on-submit (fn [e]
                    (.preventDefault e)
                    (rf/dispatch [:submit-create-account]))}
      [:fieldset.fieldset
       [:label.fieldset-label "Name"]
       [:input.input.input-bordered.w-full
        {:type      "text"
         :value     (:name form)
         :on-change #(rf/dispatch
                       [:update-create-form
                        :name
                        (.. % -target -value)])
         :required  true}]]
      [:fieldset.fieldset
       [:label.fieldset-label "Email"]
       [:input.input.input-bordered.w-full
        {:type      "email"
         :value     (:email form)
         :on-change #(rf/dispatch
                       [:update-create-form
                        :email
                        (.. % -target -value)])
         :required  true}]]
      [:fieldset.fieldset
       [:label.fieldset-label "Role"]
       [:select.select.select-bordered.w-full
        {:value     (:role form)
         :on-change #(rf/dispatch
                       [:update-create-form
                        :role
                        (.. % -target -value)])}
        [:option {:value "cashier"} "Cashier"]
        [:option {:value "manager"} "Manager"]
        [:option {:value "inventory_clerk"}
         "Inventory Clerk"]
        [:option {:value "accountant"} "Accountant"]]]
      [:fieldset.fieldset
       [:label.fieldset-label "Password"]
       [:input.input.input-bordered.w-full
        {:type      "password"
         :value     (:password form)
         :on-change #(rf/dispatch
                       [:update-create-form
                        :password
                        (.. % -target -value)])
         :min-length 8
         :required  true}]]
      [:div.mt-4
       [:button.btn.btn-primary
        {:type     "submit"
         :disabled loading?}
        (if loading? "Creating..." "Create Account")]]]]))

;; ----------------------------------------------------------
;; Project list page
;; ----------------------------------------------------------

(defn project-row
  [{:keys [id name status created-at]}]
  (let [active? (= status "active")
        user    @(rf/subscribe [:current-user])
        mgr?    (#{"admin" "manager"} (:role user))]
    [:tr {:key id}
     [:td id]
     [:td.project-name.link.link-primary.cursor-pointer
      {:on-click #(rf/dispatch
                    [:select-project
                     {:id id :name name :status status}])}
      name]
     [:td [:span.badge
           {:class (if active?
                     "badge-success"
                     "badge-error")}
           status]]
     [:td created-at]
     [:td
      (when (and active? mgr?)
        [:button.btn.btn-error.btn-sm
         {:on-click #(rf/dispatch [:archive-project id])}
         "Archive"])]]))

(defn projects-page []
  (let [projects @(rf/subscribe [:projects])
        loading? @(rf/subscribe [:loading?])
        user     @(rf/subscribe [:current-user])
        mgr?     (#{"admin" "manager"} (:role user))]
    [:div.page
     [:div.flex.items-center.justify-between.mb-4
      [:h2.text-2xl.font-bold "Projects"]
      (when mgr?
        [:button.btn.btn-primary
         {:on-click #(rf/dispatch
                       [:navigate :create-project])}
         "New Project"])]
     (if (and loading? (empty? projects))
       [:p "Loading..."]
       [:table.table.table-zebra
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
     [:h2.text-2xl.font-bold.mb-4 "Create Project"]
     [:form.max-w-sm
      {:on-submit (fn [e]
                    (.preventDefault e)
                    (rf/dispatch [:submit-create-project]))}
      [:fieldset.fieldset
       [:label.fieldset-label "Project Name"]
       [:input.input.input-bordered.w-full
        {:type      "text"
         :value     (:name form)
         :on-change #(rf/dispatch
                       [:update-project-form
                        :name
                        (.. % -target -value)])
         :required  true}]]
      [:div.mt-4
       [:button.btn.btn-primary
        {:type     "submit"
         :disabled loading?}
        (if loading? "Creating..." "Create Project")]]]]))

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
     [:td [:span.badge
           {:class (if active?
                     "badge-success"
                     "badge-error")}
           status]]
     [:td added-at]
     [:td
      (when active?
        [:button.btn.btn-error.btn-sm
         {:on-click #(rf/dispatch
                       [:remove-member project-id id])}
         "Remove"])]]))

(defn project-detail-page []
  (let [project  @(rf/subscribe [:selected-project])
        members  @(rf/subscribe [:members])
        accounts @(rf/subscribe [:accounts])
        form     @(rf/subscribe [:add-member-form])
        loading? @(rf/subscribe [:loading?])
        user     @(rf/subscribe [:current-user])
        mgr?     (#{"admin" "manager"} (:role user))]
    (when project
      [:div.page
       [:div.flex.items-center.justify-between.mb-4
        [:div
         [:h2.text-2xl.font-bold (:name project)]
         [:p.text-sm.opacity-60
          (str "Project #" (:id project)
            " \u2014 " (:status project))]]
        [:button.btn.btn-sm.btn-outline
         {:on-click #(rf/dispatch [:navigate :projects])}
         "\u2190 Back"]]

       ;; Add member form (manager only)
       (when mgr?
         [:div.card.bg-base-100.shadow-sm.p-5.mt-4.member-add
          [:h3.font-semibold.mb-3 "Add Member"]
          [:form.flex.items-end.gap-3
           {:on-submit (fn [e]
                         (.preventDefault e)
                         (rf/dispatch [:submit-add-member]))}
           [:fieldset.fieldset.flex-1
            [:label.fieldset-label "Account"]
            [:select.select.select-bordered.w-full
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
           [:button.btn.btn-primary.btn-sm
            {:type     "submit"
             :disabled (or loading?
                         (= "" (:account-id form)))}
            "Add"]]])

       ;; Members table (manager only)
       (when mgr?
         [:<>
          [:h3.font-semibold.mt-6.mb-3 "Members"]
          (if (empty? members)
            [:p.text-sm.opacity-60 "No members yet"]
            [:table.table.table-zebra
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
                [member-row (:id project) m])]])])

       ;; Balance sheet section
       [balance-sheet-section project]])))

;; ----------------------------------------------------------
;; Balance sheet components
;; ----------------------------------------------------------

(defn- entry-form-fields
  "Shared form fields for posting/editing an entry."
  [form loading? submit-event submit-label]
  [:form
   {:on-submit (fn [e]
                 (.preventDefault e)
                 (rf/dispatch [submit-event]))}
   [:div.flex.gap-3.flex-wrap
    [:fieldset.fieldset
     [:label.fieldset-label "Date"]
     [:input.input.input-bordered
      {:type      "date"
       :value     (:date form)
       :on-change #(rf/dispatch
                     [:update-entry-form
                      :date
                      (.. % -target -value)])
       :required  true}]]
    [:fieldset.fieldset
     [:label.fieldset-label "Description"]
     [:input.input.input-bordered
      {:type      "text"
       :value     (:description form)
       :on-change #(rf/dispatch
                     [:update-entry-form
                      :description
                      (.. % -target -value)])
       :required  true}]]
    [:fieldset.fieldset
     [:label.fieldset-label "Amount"]
     [:input.input.input-bordered
      {:type      "number"
       :step      "0.01"
       :min       "0.01"
       :value     (:amount form)
       :on-change #(rf/dispatch
                     [:update-entry-form
                      :amount
                      (.. % -target -value)])
       :required  true}]]
    [:fieldset.fieldset
     [:label.fieldset-label "Side"]
     [:select.select.select-bordered
      {:value     (:side form)
       :on-change #(rf/dispatch
                     [:update-entry-form
                      :side
                      (.. % -target -value)])}
      [:option {:value "debit"} "Debit"]
      [:option {:value "credit"} "Credit"]]]]
   [:div.flex.gap-2.mt-2
    [:button.btn.btn-primary.btn-sm
     {:type "submit" :disabled loading?}
     submit-label]
    (when (= submit-event :submit-edit-entry)
      [:button.btn.btn-sm.btn-outline
       {:type     "button"
        :on-click #(rf/dispatch [:cancel-edit-entry])}
       "Cancel"])]])

(defn- entry-row [{:keys [id date description amount side
                          posted-by posted-at]}
                  writer?]
  [:tr {:key id}
   [:td date]
   [:td description]
   [:td.text-right (.toFixed amount 2)]
   [:td [:span.badge
         {:class (if (= side "debit")
                   "badge-warning"
                   "badge-info")}
         side]]
   [:td posted-by]
   [:td posted-at]
   (when writer?
     [:td
      [:div.flex.gap-1
       [:button.btn.btn-sm.btn-outline
        {:on-click #(rf/dispatch
                      [:start-edit-entry
                       {:id id :date date
                        :description description
                        :amount amount :side side}])}
        "Edit"]
       [:button.btn.btn-sm.btn-error
        {:on-click #(rf/dispatch [:delete-entry id])}
        "Delete"]]])])

(defn balance-sheet-section [project]
  (let [sheet    @(rf/subscribe [:balance-sheet])
        form     @(rf/subscribe [:entry-form])
        editing  @(rf/subscribe [:editing-entry])
        loading? @(rf/subscribe [:loading?])
        user     @(rf/subscribe [:current-user])
        writer?  (#{"admin" "manager" "accountant"} (:role user))
        active?  (= "active" (:status project))]
    [:div
     [:div.flex.items-center.justify-between.mt-8.mb-3
      [:h3.font-semibold "Balance Sheet"]
      (when (and sheet (seq (:entries sheet)))
        [:button.btn.btn-sm.btn-outline
         {:on-click #(rf/dispatch
                       [:export-balance-sheet-csv])}
         "Export CSV"])]

     ;; Totals
     (when sheet
       [:div.flex.gap-6.mb-4
        [:div [:strong "Total Debits: "]
         (.toFixed (or (:total-debits sheet) 0) 2)]
        [:div [:strong "Total Credits: "]
         (.toFixed (or (:total-credits sheet) 0) 2)]
        [:div [:strong "Net Balance: "]
         (.toFixed (or (:net-balance sheet) 0) 2)]])

     ;; Post / Edit entry form (only writers on active projects)
     (when (and active? writer?)
       [:div.mb-4
        [:h4.font-medium.mb-2
         (if editing "Edit Entry" "Post Entry")]
        [entry-form-fields form loading?
         (if editing :submit-edit-entry :submit-post-entry)
         (if editing "Save" "Post")]])

     ;; Entries table
     (if (or (nil? sheet) (empty? (:entries sheet)))
       [:p.text-sm.opacity-60 "No entries yet"]
       [:table.table.table-zebra
        [:thead
         [:tr
          [:th "Date"]
          [:th "Description"]
          [:th "Amount"]
          [:th "Side"]
          [:th "Posted By"]
          [:th "Posted At"]
          (when (and active? writer?) [:th "Actions"])]]
        [:tbody
         (for [entry (:entries sheet)]
           ^{:key (:id entry)}
           [entry-row entry (and active? writer?)])]])]))

;; ----------------------------------------------------------
;; Root
;; ----------------------------------------------------------

(defn root []
  (let [page @(rf/subscribe [:page])]
    [:div#root.min-h-screen.bg-base-200
     [nav]
     [messages]
     [:main.max-w-4xl.mx-auto.p-8
      (case page
        :setup          [setup-page]
        :login          [login-page]
        :accounts       [accounts-page]
        :create         [create-account-page]
        :projects       [projects-page]
        :create-project [create-project-page]
        :project-detail [project-detail-page]
        [login-page])]]))
