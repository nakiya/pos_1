(ns pos1.ui.subs
  (:require [re-frame.core :as rf]))

(rf/reg-sub :page
  (fn [db _] (:page db)))

(rf/reg-sub :loading?
  (fn [db _] (:loading? db)))

(rf/reg-sub :error
  (fn [db _] (:error db)))

(rf/reg-sub :success
  (fn [db _] (:success db)))

(rf/reg-sub :system-ready?
  (fn [db _] (:system-ready? db)))

(rf/reg-sub :accounts
  (fn [db _] (:accounts db)))

(rf/reg-sub :setup-form
  (fn [db _] (:setup-form db)))

(rf/reg-sub :create-form
  (fn [db _] (:create-form db)))

(rf/reg-sub :projects
  (fn [db _] (:projects db)))

(rf/reg-sub :project-form
  (fn [db _] (:project-form db)))

(rf/reg-sub :selected-project
  (fn [db _] (:selected-project db)))

(rf/reg-sub :members
  (fn [db _] (:members db)))

(rf/reg-sub :add-member-form
  (fn [db _] (:add-member-form db)))
