(ns pos1.handler.project
  (:require [pos1.workflow.project :as wf]))

(defn- error-response
  "Builds an error HTTP response from a workflow result."
  [status result]
  {:status status
   :body   {:error (:error result)}})

(defn- session-account
  "Returns the authenticated account from the request."
  [request]
  (:session-account request))

(defn- admin-or-manager? [acct]
  (#{"admin" "manager"} (:role acct)))

(defn create-project-handler
  "POST /api/projects — create a new project."
  [{:keys [ds body-params] :as request}]
  (let [acct (session-account request)]
    (if-not acct
      {:status 401
       :body   {:error "Not authenticated"}}
      (if-not (admin-or-manager? acct)
        {:status 403
         :body   {:error "Forbidden"}}
        (let [{:keys [name]} body-params
              result (wf/create-project! ds (:id acct) name)]
          (if (:workflow/error result)
            (error-response 400 result)
            {:status 201
             :body   {:project (:project result)}}))))))

(defn list-projects-handler
  "GET /api/projects — admin/manager see all projects,
   other roles see only projects they are a member of."
  [request]
  (let [acct (session-account request)]
    (if-not acct
      {:status 401
       :body   {:error "Not authenticated"}}
      {:status 200
       :body   {:projects
                (if (admin-or-manager? acct)
                  (wf/list-projects (:ds request))
                  (wf/list-projects-for-account
                    (:ds request) (:id acct)))}})))

(defn archive-project-handler
  "PUT /api/projects/:id/archive"
  [{:keys [ds path-params] :as request}]
  (let [acct       (session-account request)
        project-id (parse-long (:id path-params))]
    (if-not acct
      {:status 401
       :body   {:error "Not authenticated"}}
      (if-not (admin-or-manager? acct)
        {:status 403
         :body   {:error "Forbidden"}}
        (let [result (wf/archive-project!
                       ds (:id acct) project-id)]
          (if (:workflow/error result)
            (error-response 400 result)
            {:status 200
             :body   {:project (:project result)}}))))))

(defn add-member-handler
  "POST /api/projects/:id/members — add a member."
  [{:keys [ds body-params path-params] :as request}]
  (let [acct       (session-account request)
        project-id (parse-long (:id path-params))
        account-id (:account-id body-params)]
    (if-not acct
      {:status 401
       :body   {:error "Not authenticated"}}
      (if-not (admin-or-manager? acct)
        {:status 403
         :body   {:error "Forbidden"}}
        (let [result (wf/add-member!
                       ds (:id acct) project-id account-id)]
          (if (:workflow/error result)
            (error-response 400 result)
            {:status 201
             :body   {:membership
                      (:membership result)}}))))))

(defn remove-member-handler
  "DELETE /api/projects/:id/members/:mid"
  [{:keys [ds path-params] :as request}]
  (let [acct          (session-account request)
        project-id    (parse-long (:id path-params))
        membership-id (parse-long (:mid path-params))]
    (if-not acct
      {:status 401
       :body   {:error "Not authenticated"}}
      (if-not (admin-or-manager? acct)
        {:status 403
         :body   {:error "Forbidden"}}
        (let [result (wf/remove-member!
                       ds (:id acct) project-id membership-id)]
          (if (:workflow/error result)
            (error-response 400 result)
            {:status 200
             :body   {:membership
                      (:membership result)}}))))))

(defn list-members-handler
  "GET /api/projects/:id/members (admin/manager)."
  [{:keys [ds path-params] :as request}]
  (let [acct       (session-account request)
        project-id (parse-long (:id path-params))]
    (if-not acct
      {:status 401
       :body   {:error "Not authenticated"}}
      (if-not (admin-or-manager? acct)
        {:status 403
         :body   {:error "Forbidden"}}
        {:status 200
         :body   {:memberships
                  (wf/list-project-memberships
                    ds project-id)}}))))
