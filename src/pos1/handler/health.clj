(ns pos1.handler.health)

(defn status [_request]
  {:status 200
   :body   {:status "ok"}})
