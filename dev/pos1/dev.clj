(ns pos1.dev
  (:require [pos1.server :as server]
            [shadow.cljs.devtools.server :as shadow-server]
            [shadow.cljs.devtools.api :as shadow]
            [clojure.java.io :as io]
            [clojure.test :as test]))

(defonce ^:private state (atom {}))

;; -----------------------------------------------------------
;; Test runner
;; -----------------------------------------------------------

(defn- find-test-nses []
  (let [test-dir (io/file "test")]
    (when (.isDirectory test-dir)
      (->> (file-seq test-dir)
           (filter #(and (.isFile %)
                         (.endsWith (.getName %) ".clj")))
           (map (fn [f]
                  (-> (.getPath f)
                      (.replace "test/" "")
                      (.replace "/" ".")
                      (.replace "_" "-")
                      (.replace ".clj" "")
                      symbol)))))))

(defn run-tests []
  (let [nses (find-test-nses)]
    (doseq [ns nses]
      (require ns :reload))
    (apply test/run-tests nses)))

;; -----------------------------------------------------------
;; File watcher (simple polling-based)
;; -----------------------------------------------------------

(defn- file-mtimes [dirs]
  (into {}
    (for [dir  dirs
          file (file-seq (io/file dir))
          :when (and (.isFile file)
                     (.endsWith (.getName file) ".clj"))]
      [(.getPath file) (.lastModified file)])))

(defn- start-test-watcher! []
  (let [running (atom true)
        dirs    ["src" "test"]
        thread  (Thread.
                  (fn []
                    (let [prev (atom (file-mtimes dirs))]
                      (while @running
                        (Thread/sleep 2000)
                        (try
                          (let [curr (file-mtimes dirs)]
                            (when (not= curr @prev)
                              (println "\n--- file change detected, running tests ---")
                              (run-tests)
                              (reset! prev curr)))
                          (catch Exception e
                            (println "Test watcher error:" (.getMessage e))))))))]
    (.setDaemon thread true)
    (.setName thread "pos1-test-watcher")
    (.start thread)
    {:thread thread :running running}))

(defn- stop-test-watcher! [{:keys [running]}]
  (when running
    (reset! running false)))

;; -----------------------------------------------------------
;; CSS watcher (Tailwind CLI)
;; -----------------------------------------------------------

(defn- start-css-watcher! []
  (let [out-dir (io/file "resources/public/css")]
    (.mkdirs out-dir)
    (let [proc (-> (ProcessBuilder.
                     ["npx" "@tailwindcss/cli"
                      "-i" "src/app.css"
                      "-o" "resources/public/css/app.css"
                      "--watch"])
                   (.inheritIO)
                   (.start))]
      proc)))

(defn- stop-css-watcher! [^Process proc]
  (when (and proc (.isAlive proc))
    (.destroyForcibly proc)))

;; -----------------------------------------------------------
;; Lifecycle
;; -----------------------------------------------------------

(defn start!
  "Start backend server, CSS watcher, shadow-cljs watch, and
   test watcher."
  ([] (start! {}))
  ([{:keys [port] :or {port 3000}}]
   (println "=== pos1 dev ===")
   (println)

   ;; 1. Backend server (fast)
   (println "[1/4] Starting backend server...")
   (server/start! {:port port :dev? true})
   (println (str "      http://localhost:" port))
   (println)

   ;; 2. Tailwind CSS watcher (background process)
   (println "[2/4] Starting Tailwind CSS watcher...")
   (let [proc (start-css-watcher!)]
     (swap! state assoc :css-watcher proc))
   (println "      Watching src/app.css → resources/public/css/app.css")
   (println)

   ;; 3. Test watcher (fast)
   (println "[3/4] Starting test watcher...")
   (let [watcher (start-test-watcher!)]
     (swap! state assoc :test-watcher watcher))
   (run-tests)
   (println "      Watching src/ and test/ for changes")
   (println)

   ;; 4. Shadow-cljs (slow — runs in background)
   (println "[4/4] Starting shadow-cljs watch (background)...")
   (future
     (try
       (shadow-server/start!)
       (shadow/watch :app)
       (println)
       (println "      shadow-cljs ready — CLJS hot reload active")
       (catch Exception e
         (println "      shadow-cljs failed:" (.getMessage e)))))
   (println)

   (println "=== ready ===")
   (println (str "  Backend:  http://localhost:" port))
   (println "  CSS:      Tailwind watcher running")
   (println "  Frontend: shadow-cljs starting in background...")
   (println "  Tests:    auto-run on file change")
   (println)
   (println "  (pos1.dev/stop!)    - shut down everything")
   (println "  (pos1.dev/restart!) - restart everything")
   :started))

(defn stop!
  "Stop all dev services."
  []
  (println "\nShutting down...")

  ;; CSS watcher
  (when-let [proc (:css-watcher @state)]
    (stop-css-watcher! proc)
    (println "  CSS watcher stopped"))

  ;; Test watcher
  (when-let [w (:test-watcher @state)]
    (stop-test-watcher! w)
    (println "  Test watcher stopped"))

  ;; Shadow-cljs
  (try
    (shadow/stop-worker :app)
    (shadow-server/stop!)
    (println "  shadow-cljs stopped")
    (catch Exception _
      (println "  shadow-cljs was not running")))

  ;; Backend
  (try
    (server/stop!)
    (println "  Backend stopped")
    (catch Exception _
      (println "  Backend was not running")))

  (reset! state {})
  (println "All stopped.")
  :stopped)

(defn restart!
  "Restart all dev services."
  ([] (restart! {}))
  ([opts]
   (stop!)
   (start! opts)))

;; -----------------------------------------------------------
;; -main entry point for `clojure -M:dev`
;; -----------------------------------------------------------

(defn -main [& args]
  (let [port (or (some-> (first args) parse-long) 3000)]
    (start! {:port port})
    ;; Block the main thread so the process stays alive
    (.addShutdownHook (Runtime/getRuntime)
      (Thread. ^Runnable stop!))
    @(promise)))
