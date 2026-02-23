(ns pos1.handler.balance-sheet
  (:require [clojure.string :as str]
            [pos1.workflow.balance-sheet :as wf]))

(defn- error-response
  "Builds an error HTTP response from a workflow result."
  [status result]
  {:status status
   :body   {:error (:error result)}})

(defn- user-id
  "Extracts the authenticated user id from the session."
  [request]
  (get-in request [:session-account :id]))

;; ----------------------------------------------------------
;; GET /api/projects/:id/balance-sheet
;; ----------------------------------------------------------

(defn get-balance-sheet-handler
  "Returns the balance sheet with entries and totals."
  [{:keys [ds path-params] :as request}]
  (let [uid (user-id request)]
    (if-not uid
      {:status 401
       :body   {:error "Not authenticated"}}
      (let [project-id (parse-long (:id path-params))
            sheet      (wf/get-balance-sheet ds project-id)]
        (if sheet
          {:status 200
           :body   {:balance-sheet sheet}}
          {:status 404
           :body   {:error "Balance sheet not found"}})))))

;; ----------------------------------------------------------
;; POST /api/projects/:id/balance-sheet/entries
;; ----------------------------------------------------------

(defn post-entry-handler
  "Posts a new entry to the project's balance sheet."
  [{:keys [ds body-params path-params] :as request}]
  (let [uid        (user-id request)
        project-id (parse-long (:id path-params))]
    (if-not uid
      {:status 401
       :body   {:error "Not authenticated"}}
      (let [{:keys [date description amount side]}
            body-params
            result (wf/post-entry!
                     ds uid project-id
                     {:date        date
                      :description description
                      :amount      (double amount)
                      :side        side})]
        (if (:workflow/error result)
          (error-response 400 result)
          {:status 201
           :body   {:entry (:entry result)}})))))

;; ----------------------------------------------------------
;; PUT /api/projects/:id/balance-sheet/entries/:eid
;; ----------------------------------------------------------

(defn edit-entry-handler
  "Edits an existing balance sheet entry."
  [{:keys [ds body-params path-params] :as request}]
  (let [uid        (user-id request)
        project-id (parse-long (:id path-params))
        entry-id   (parse-long (:eid path-params))]
    (if-not uid
      {:status 401
       :body   {:error "Not authenticated"}}
      (let [{:keys [date description amount side]}
            body-params
            result (wf/edit-entry!
                     ds uid project-id entry-id
                     {:date        date
                      :description description
                      :amount      (double amount)
                      :side        side})]
        (if (:workflow/error result)
          (error-response 400 result)
          {:status 200
           :body   {:entry (:entry result)}})))))

;; ----------------------------------------------------------
;; DELETE /api/projects/:id/balance-sheet/entries/:eid
;; ----------------------------------------------------------

(defn delete-entry-handler
  "Deletes a balance sheet entry."
  [{:keys [ds path-params] :as request}]
  (let [uid        (user-id request)
        project-id (parse-long (:id path-params))
        entry-id   (parse-long (:eid path-params))]
    (if-not uid
      {:status 401
       :body   {:error "Not authenticated"}}
      (let [result (wf/delete-entry!
                     ds uid project-id entry-id)]
        (if (:workflow/error result)
          (error-response 400 result)
          {:status 200
           :body   {:deleted true}})))))

;; ----------------------------------------------------------
;; GET /api/projects/:id/balance-sheet/csv
;; ----------------------------------------------------------

(defn- escape-csv-field
  "Escapes a CSV field per RFC 4180."
  [v]
  (let [s (str v)]
    (if (re-find #"[,\"\n\r]" s)
      (str \" (.replace s "\"" "\"\"") \")
      s)))

(defn- entries->csv
  "Converts entries and totals to a CSV string."
  [entries total-debits total-credits net-balance]
  (let [header "Date,Description,Amount,Side,Posted By,Posted At"
        rows   (mapv (fn [{:keys [date description amount
                                   side poster-name posted-at]}]
                       (str/join ","
                         [(escape-csv-field date)
                          (escape-csv-field description)
                          (escape-csv-field (format "%.2f" amount))
                          (escape-csv-field side)
                          (escape-csv-field poster-name)
                          (escape-csv-field posted-at)]))
                 entries)
        totals (str/join ","
                 ["Totals" ""
                  (escape-csv-field
                    (str "D:" (format "%.2f" total-debits)
                         " C:" (format "%.2f" total-credits)
                         " Net:" (format "%.2f" net-balance)))
                  "" "" ""])]
    (str/join "\n" (concat [header] rows [totals]))))

(defn export-csv-handler
  "Returns the balance sheet as a downloadable CSV file."
  [{:keys [ds path-params] :as request}]
  (let [uid (user-id request)]
    (if-not uid
      {:status 401
       :body   {:error "Not authenticated"}}
      (let [project-id (parse-long (:id path-params))
            sheet      (wf/get-balance-sheet-for-csv
                         ds project-id)]
        (if sheet
          {:status  200
           :headers {"Content-Type"
                     "text/csv; charset=utf-8"
                     "Content-Disposition"
                     (str "attachment; filename=\"balance-sheet-"
                          project-id ".csv\"")}
           :body    (entries->csv
                      (:entries sheet)
                      (:total-debits sheet)
                      (:total-credits sheet)
                      (:net-balance sheet))}
          {:status 404
           :body   {:error "Balance sheet not found"}})))))
