(ns pos1.ui.db)

(def default-db
  {:page           :setup
   :loading?       false
   :error          nil
   :success        nil
   :system-ready?  false
   :accounts       []
   :setup-form     {:name "" :email ""}
   :create-form    {:name "" :email "" :role "cashier"}
   :projects       []
   :project-form   {:name ""}
   :selected-project nil
   :members        []
   :add-member-form {:account-id ""}})
