# Claude Guidelines for this Project

## Clojure MCP

If the `clojure-mcp` server is available (configured at user or project level), use its tools when working with Clojure code:

- Use `clojure_eval` to run expressions in the live REPL to verify behavior, test functions, and explore namespaces
- Use `clojure_edit` as a fallback when the standard Edit tool fails on Clojure files
- Use `paren_repair` to fix unbalanced delimiters after edits
- Use `deps_list`, `deps_grep`, `deps_read` to explore dependencies
- Prefer verifying code changes by evaluating them in the REPL rather than just reading the source

## Clojure Coding Guidelines

### Naming
- Use `kebab-case` for functions, vars, and namespaces
- Use `PascalCase` for protocols and records
- Predicates end with `?` (e.g. `valid?`, `empty?`)
- Unsafe or mutating functions end with `!` (e.g. `reset!`, `swap!`)
- Private vars use `defn-` or `^:private` metadata

### Functions
- Prefer small, pure functions with a single responsibility
- Use destructuring in function arguments rather than repeated `get` calls
- Avoid deeply nested expressions; use `let` to name intermediate values
- Prefer `->` and `->>` threading macros over deeply nested calls
- Use `juxt`, `comp`, `partial` for functional composition

### Data
- Prefer plain maps and vectors over custom types unless protocols are needed
- Use keywords as map keys
- Use `defrecord` or `deftype` only when you need polymorphism via protocols
- Avoid mutable state; use atoms only at the boundaries of your system

### Namespaces
- One namespace per file; file path must match namespace name
- Require namespaces with meaningful aliases (e.g. `[clojure.string :as str]`)
- Avoid `:use` and `(use ...)` — always use `:require` with aliases
- Keep the `ns` form tidy; sort requires alphabetically

### Error Handling
- Use `ex-info` with a descriptive message and a data map for exceptions
- Prefer returning error values (e.g. `{:error ...}`) over throwing at internal boundaries
- Only catch exceptions at system boundaries (HTTP handlers, main entry points)

### Testing
- Tests live in `test/` mirroring the `src/` structure
- Use `clojure.test` with `deftest` and `is`
- Test pure functions directly; use fixtures sparingly
- Run tests via the `:test` alias: `clojure -M:test`
- Tests must work while the dev server is running — never require stopping the server to run tests
- Test handlers by calling them directly with request maps, not by binding to a port

### Development — Single Command

**The default way to run the project in dev mode:**

```bash
clojure -M:dev
```

This single command starts everything:
1. Backend server on http://localhost:3000 with hot reload (`wrap-reload`)
2. shadow-cljs watch for ClojureScript hot reload
3. Test watcher that auto-runs tests on file changes in `src/` and `test/`

**Agents and tooling must use `clojure -M:dev` as the default dev command.**

From the REPL (if already connected via nREPL):
- `(user/start)` — start all dev services
- `(user/stop)` — stop all dev services
- `(user/restart)` — restart all dev services
- `(pos1.dev/run-tests)` — manually trigger a test run

Do not stop the server to run tests, add deps, or reload code

### E2E Testing (Playwright)

Browser tests live in `e2e/` and run against an isolated server (port 3001, `pos1-e2e.db`). The database is wiped automatically on each run. The dev server and its data are never touched.

```bash
npm run e2e          # headless
npm run e2e:headed   # visible browser
```

The `:e2e` alias in `deps.edn` starts a lightweight backend via `e2e-server/pos1/e2e_server.clj` — no shadow-cljs or test watcher, just the HTTP server. Playwright's `webServer` config handles starting and stopping it.

### Dependencies
- Add new dependencies to `deps.edn` under `:deps` (runtime) or the appropriate alias (`:dev`, `:test`)
- Load new deps into a running REPL with `clojure.repl.deps/add-libs` (Clojure 1.12+)
- Do not use third-party dep loaders — use only standard Clojure tooling (`deps.edn`, `clojure.repl.deps`)

### Style
- Limit line length to ~80 characters
- Two-space indentation (no tabs)
- One blank line between top-level forms
- No trailing whitespace
- Use `comment` blocks for exploratory REPL expressions, not `#_`
