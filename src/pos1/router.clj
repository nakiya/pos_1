(ns pos1.router
  (:require [clojure.java.io :as io]
            [pos1.handler.account :as account]
            [pos1.handler.health :as health]
            [pos1.handler.project :as project]
            [muuntaja.core :as m]
            [reitit.ring :as ring]
            [reitit.ring.middleware.exception :as exception]
            [reitit.ring.middleware.muuntaja :as muuntaja]
            [reitit.ring.middleware.parameters
             :as parameters]))

(defn index-html [_request]
  (if-let [res (io/resource "public/index.html")]
    {:status  200
     :headers {"content-type" "text/html; charset=utf-8"}
     :body    (slurp res)}
    {:status 404
     :body   {:error "index.html not found"}}))

(defn- wrap-ds
  "Middleware that assocs the datasource onto the request."
  [handler ds]
  (fn [request]
    (handler (assoc request :ds ds))))

(defn routes []
  [["/" {:get {:handler index-html
               :no-doc  true}}]
   ["/index" {:get {:handler index-html
                    :no-doc  true}}]
   ["/api"
    ["/health" {:get {:handler health/status}}]
    ["/setup" {:post {:handler account/setup-handler}}]
    ["/accounts"
     {:get  {:handler account/list-accounts-handler}
      :post {:handler account/create-account-handler}}]
    ["/accounts/:id/disable"
     {:put {:handler account/disable-account-handler}}]
    ["/accounts/:id/enable"
     {:put {:handler account/enable-account-handler}}]
    ["/projects"
     {:get  {:handler project/list-projects-handler}
      :post {:handler project/create-project-handler}}]
    ["/projects/:id/archive"
     {:put {:handler project/archive-project-handler}}]
    ["/projects/:id/members"
     {:get    {:handler project/list-members-handler}
      :post   {:handler project/add-member-handler}}]
    ["/projects/:id/members/:mid"
     {:delete {:handler
               project/remove-member-handler}}]]])

(defn app
  ([] (app nil))
  ([ds]
   (ring/ring-handler
     (ring/router
       (routes)
       {:data {:muuntaja   m/instance
               :middleware
               [parameters/parameters-middleware
                muuntaja/format-middleware
                exception/exception-middleware]}})
     (ring/routes
       (ring/create-resource-handler {:path "/"})
       (ring/create-default-handler
         {:not-found
          (constantly {:status 404
                       :body   {:error "not found"}})}))
     {:middleware [[wrap-ds ds]]})))
