(ns pos1.core
  (:require [pos1.server :as server]))

(defn -main [& args]
  (let [port (or (some-> (first args) parse-long) 3000)
        dev? (= "dev" (System/getProperty "pos1.env"))]
    (server/start! {:port port :dev? dev?})
    (println (str "pos1 running "
                  (when dev? "(dev mode) ")
                  "at http://localhost:" port))))
