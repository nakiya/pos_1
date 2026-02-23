(ns pos1.handler.health
  (:require [pos1.db :as db]))

(defn status [{:keys [ds]}]
  {:status 200
   :body   {:status      "ok"
            :initialized (if ds
                           (db/system-initialized? ds)
                           false)}})
