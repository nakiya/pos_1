(ns pos1.handler.account
  (:require [pos1.workflow.account :as wf]))

(defn- error-response
  "Builds an error HTTP response from a workflow result."
  [status result]
  {:status status
   :body   {:error (:error result)}})

(defn- admin-id
  "Extracts the admin id from the X-Admin-Id header."
  [request]
  (some-> (get-in request [:headers "x-admin-id"])
          parse-long))

(defn setup-handler
  "POST /api/setup — one-time system initialization."
  [{:keys [ds body-params]}]
  (let [{:keys [name email]} body-params
        result (wf/initialize-system! ds name email)]
    (if (:workflow/error result)
      (error-response 409 result)
      {:status 201
       :body   {:account (:account result)}})))

(defn create-account-handler
  "POST /api/accounts — admin creates a new account."
  [{:keys [ds body-params] :as request}]
  (let [aid (admin-id request)]
    (if-not aid
      {:status 401
       :body   {:error "X-Admin-Id header required"}}
      (let [{:keys [name email role]} body-params
            result (wf/create-account!
                     ds aid name email role)]
        (if (:workflow/error result)
          (error-response 400 result)
          {:status 201
           :body   {:account (:account result)}})))))

(defn list-accounts-handler
  "GET /api/accounts — list all accounts."
  [{:keys [ds]}]
  {:status 200
   :body   {:accounts (wf/list-accounts ds)}})

(defn disable-account-handler
  "PUT /api/accounts/:id/disable"
  [{:keys [ds path-params] :as request}]
  (let [aid        (admin-id request)
        account-id (parse-long (:id path-params))]
    (if-not aid
      {:status 401
       :body   {:error "X-Admin-Id header required"}}
      (let [result (wf/disable-account!
                     ds aid account-id)]
        (if (:workflow/error result)
          (error-response 400 result)
          {:status 200
           :body   {:account (:account result)}})))))

(defn enable-account-handler
  "PUT /api/accounts/:id/enable"
  [{:keys [ds path-params] :as request}]
  (let [aid        (admin-id request)
        account-id (parse-long (:id path-params))]
    (if-not aid
      {:status 401
       :body   {:error "X-Admin-Id header required"}}
      (let [result (wf/enable-account!
                     ds aid account-id)]
        (if (:workflow/error result)
          (error-response 400 result)
          {:status 200
           :body   {:account (:account result)}})))))
