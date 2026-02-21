(ns pos1.router
  (:require [clojure.java.io :as io]
            [pos1.handler.health :as health]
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

(defn routes []
  [["/" {:get {:handler index-html
               :no-doc  true}}]
   ["/index" {:get {:handler index-html
                    :no-doc  true}}]
   ["/api"
    ["/health" {:get {:handler health/status}}]]])

(defn app []
  (ring/ring-handler
    (ring/router
      (routes)
      {:data {:muuntaja   m/instance
              :middleware [parameters/parameters-middleware
                          muuntaja/format-middleware
                          exception/exception-middleware]}})
    (ring/routes
      (ring/create-resource-handler {:path "/"})
      (ring/create-default-handler
        {:not-found
         (constantly {:status 404
                      :body   {:error "not found"}})}))))
