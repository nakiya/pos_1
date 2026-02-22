(ns pos1.handler.project
  (:require [pos1.workflow.project :as wf]))

(defn- error-response
  "Builds an error HTTP response from a workflow result."
  [status result]
  {:status status
   :body   {:error (:error result)}})

(defn- user-id
  "Extracts the user id from the X-User-Id header."
  [request]
  (some-> (get-in request [:headers "x-user-id"])
          parse-long))

(defn create-project-handler
  "POST /api/projects — create a new project."
  [{:keys [ds body-params] :as request}]
  (let [uid (user-id request)]
    (if-not uid
      {:status 401
       :body   {:error "X-User-Id header required"}}
      (let [{:keys [name]} body-params
            result (wf/create-project! ds uid name)]
        (if (:workflow/error result)
          (error-response 400 result)
          {:status 201
           :body   {:project (:project result)}})))))

(defn list-projects-handler
  "GET /api/projects — list all projects."
  [{:keys [ds]}]
  {:status 200
   :body   {:projects (wf/list-projects ds)}})

(defn archive-project-handler
  "PUT /api/projects/:id/archive"
  [{:keys [ds path-params] :as request}]
  (let [uid        (user-id request)
        project-id (parse-long (:id path-params))]
    (if-not uid
      {:status 401
       :body   {:error "X-User-Id header required"}}
      (let [result (wf/archive-project!
                     ds uid project-id)]
        (if (:workflow/error result)
          (error-response 400 result)
          {:status 200
           :body   {:project (:project result)}})))))

(defn add-member-handler
  "POST /api/projects/:id/members — add a member."
  [{:keys [ds body-params path-params] :as request}]
  (let [uid        (user-id request)
        project-id (parse-long (:id path-params))
        account-id (:account-id body-params)]
    (if-not uid
      {:status 401
       :body   {:error "X-User-Id header required"}}
      (let [result (wf/add-member!
                     ds uid project-id account-id)]
        (if (:workflow/error result)
          (error-response 400 result)
          {:status 201
           :body   {:membership
                    (:membership result)}})))))

(defn remove-member-handler
  "DELETE /api/projects/:id/members/:mid"
  [{:keys [ds path-params] :as request}]
  (let [uid           (user-id request)
        project-id    (parse-long (:id path-params))
        membership-id (parse-long (:mid path-params))]
    (if-not uid
      {:status 401
       :body   {:error "X-User-Id header required"}}
      (let [result (wf/remove-member!
                     ds uid project-id membership-id)]
        (if (:workflow/error result)
          (error-response 400 result)
          {:status 200
           :body   {:membership
                    (:membership result)}})))))

(defn list-members-handler
  "GET /api/projects/:id/members"
  [{:keys [ds path-params]}]
  (let [project-id (parse-long (:id path-params))]
    {:status 200
     :body   {:memberships
              (wf/list-project-memberships
                ds project-id)}}))
