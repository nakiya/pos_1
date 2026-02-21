# pos1

A fullstack Clojure/ClojureScript quickstart template for experiments.

**Stack:** Ring + Jetty backend, Reitit routing, Muuntaja content negotiation, Reagent/re-frame frontend via shadow-cljs.

## Prerequisites

- Java 11+ (JDK)
- [Clojure CLI](https://clojure.org/guides/install_clojure) (`clojure` / `clj`)
- Node.js + npm (for ClojureScript / shadow-cljs)

## Quick start

```bash
# 1. Install JS deps (React, shadow-cljs)
npm install

# 2. Start everything (backend + CLJS hot reload + test watcher)
clojure -M:dev
```

This single command starts:
- Backend server at **http://localhost:3000** with hot reload
- shadow-cljs watch for ClojureScript hot reload
- Test watcher that auto-runs tests on file changes

## Project structure

```
src/
  pos1/
    core.clj            # -main entry point (prod)
    server.clj           # Jetty server start/stop
    router.clj           # Reitit routes & Ring handler
    handler/
      health.clj         # GET /api/health
    ui/
      app.cljs           # ClojureScript entry point (Reagent)
dev/
  user.clj               # REPL convenience (start/stop/restart)
  pos1/
    dev.clj              # Dev lifecycle (server + shadow + test watcher)
test/
  pos1/
    core_test.clj        # Placeholder test
    router_test.clj      # Route & handler tests
resources/
  public/
    index.html           # SPA shell
deps.edn                 # Clojure deps & aliases
shadow-cljs.edn          # ClojureScript build config
package.json             # JS dependencies (React)
```

## Available aliases

| Alias | Command | Purpose |
|-------|---------|---------|
| `:dev` | `clojure -M:dev` | Start all dev services |
| `:test` | `clojure -M:test` | Run tests once (CI) |
| `:nrepl` | `clojure -M:nrepl` | Start an nREPL server |

## REPL usage

If you connect via nREPL (`:nrepl` alias or editor integration), you land in the `user` namespace with these helpers:

```clojure
(start)                             ;; start all dev services
(start 4000)                        ;; start on a custom port
(stop)                              ;; stop everything
(restart)                           ;; restart everything
(pos1.dev/run-tests)       ;; manually trigger tests
```

## API endpoints

| Method | Path | Description |
|--------|------|-------------|
| GET | `/` | Serves `index.html` (SPA shell) |
| GET | `/api/health` | `{"status": "ok"}` |

## Adding a new API route

1. Create a handler namespace under `src/pos1/handler/`:

```clojure
(ns pos1.handler.greeting)

(defn hello [_request]
  {:status 200
   :body   {:message "hello world"}})
```

2. Register it in [router.clj](src/pos1/router.clj) inside the `routes` function:

```clojure
["/api"
 ["/health"   {:get {:handler health/status}}]
 ["/greeting" {:get {:handler greeting/hello}}]]
```

3. Add a test in `test/pos1/` calling the handler directly with a request map.

## Running tests

Tests auto-run when files change in dev mode. To run once:

```bash
clojure -M:test
```

## Creating a new project from this template

```bash
# 1. Copy the template to a new directory
cp -r /Users/dumrat/projects/quickstart ~/projects/my-new-project
cd ~/projects/my-new-project

# 2. Clean build artifacts
rm -rf .cpcache .shadow-cljs .lsp .clj-kondo .portal node_modules \
       resources/public/js .nrepl-port

# 3. Rename the namespace (replace "myproject" with your name)
#    Rename directories
mv src/pos1 src/myproject
mv dev/pos1 dev/myproject
mv test/pos1 test/myproject

# 4. Find-and-replace the namespace prefix in all source files
#    On macOS:
grep -rl 'pos1' src/ dev/ test/ shadow-cljs.edn | \
  xargs sed -i '' 's/pos1/myproject/g'
#    On Linux (drop the ''):
#    grep -rl 'pos1' src/ dev/ test/ shadow-cljs.edn | \
#      xargs sed -i 's/pos1/myproject/g'

# 5. Initialize a fresh git repo
rm -rf .git
git init && git add -A && git commit -m "Initial commit from pos1"

# 6. Install JS deps and start
npm install
clojure -M:dev
```

### Namespace rename checklist

After the find-and-replace, verify these files reference your new namespace:

- `src/myproject/core.clj` -- `(ns myproject.core ...)`
- `src/myproject/server.clj` -- requires `myproject.router`
- `src/myproject/router.clj` -- requires `myproject.handler.health`
- `src/myproject/ui/app.cljs` -- `(ns myproject.ui.app)`
- `dev/user.clj` -- requires `myproject.dev`
- `dev/myproject/dev.clj` -- requires `myproject.server`
- `test/myproject/router_test.clj` -- requires `myproject.router`
- `shadow-cljs.edn` -- `:init-fn myproject.ui.app/init`
