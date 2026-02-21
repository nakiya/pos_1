(ns pos1.ui.app)

(defn init []
  (let [app-el (js/document.getElementById "app")]
    (set! (.-innerHTML app-el) "<h1>pos1</h1>")))
