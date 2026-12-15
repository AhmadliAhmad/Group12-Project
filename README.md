# Sanitar Texnika POS — Retail Management System

A multi-branch point-of-sale and retail management system for a sanitary ware (plumbing and bathroom
fixtures) business. It covers the whole daily workflow of a shop: stock, purchases from suppliers,
sales (cash, credit and deposits), returns, customers and their debts, transfers between branches,
the cash register, an admin safe and financial reports.

- **Backend:** Spring Boot 3 (Java 21) REST API with JWT authentication and role-based access
- **Frontend:** React 19 single-page app served by Nginx
- **Database:** PostgreSQL 16
- **Run it:** one command with Docker Compose, or one click in PyCharm

Video presentation: https://youtu.be/h_vYt9ejSrE

---

## Table of contents

1. [Features](#features)
2. [Tech stack](#tech-stack)
3. [Architecture](#architecture)
4. [Repository structure](#repository-structure)
5. [Quick start (Docker)](#quick-start-docker)
6. [Demo data and accounts](#demo-data-and-accounts)
7. [Configuration](#configuration)
8. [Local development without Docker](#local-development-without-docker)
9. [Roles and permissions](#roles-and-permissions)
10. [Business rules](#business-rules)
11. [AI reorder suggestions](#ai-reorder-suggestions)
12. [Monitoring and alerting](#monitoring-and-alerting)
13. [API reference](#api-reference)
14. [Testing](#testing)
15. [CI/CD](#cicd)
16. [Troubleshooting](#troubleshooting)
17. [Legacy SWRMS API v1 prototype](#legacy-swrms-api-v1-prototype)
18. [Team](#team)

---

## Features

The main user flows are written up as use cases in [docs/use-cases.md](docs/use-cases.md):
selling at the till, returning goods, reordering with AI suggestions, and responding to a
low-stock alert.

| Area | Page | What you can do |
| :--- | :--- | :--- |
| Stock | **Anbar** (`/products`) | Product list per branch with barcode, stock, reserved quantity, cost and sale price; low-stock badges; per-product history of sales and purchases; total stock value |
| Selling | **POS** (`/pos`) | Sellers ring up sales: cash, credit (with optional down payment) or reservation with a deposit (*beh*) |
| Sales history | **Satış Tarixçəsi** (`/sales-history`) | All receipts with customer, seller, branch, paid and remaining amounts; complete reservations; cancel sales |
| Returns | **Qaytarma** (`/return`) | Look up a receipt by code and return items as cash or credit; stock goes back up |
| Customers | **Müştərilər** (`/customers`) | Customers per branch, current debt, debt payments, full history of sales and payments; soft delete and restore |
| Suppliers | **Şirkətlər** (`/companies`) | Supplier companies, how much we owe them, payments and purchase history |
| Purchasing | **Mal Alışı** / **Alış Tarixçəsi** (`/purchase`, `/purchase-history`) | Receive goods from a supplier in cash or on credit; stock and average cost are updated |
| Branches | **Transfer** (`/transfers`) | Send goods to another branch, accept incoming transfers, track and pay debts between branches |
| Cash register | **Kassa** (`/finance`) | Every cash movement per branch; manual income and expenses (fixed / variable / credit); edit manual entries; move money to the admin safe |
| Admin safe | **Admin Kassası** (`/admin-safe`) | Safe balance per branch, pay suppliers from the safe, safe history |
| Reports | **Hesabatlar** (`/reports`) | Income, expenses by category, net cash, turnover, cost of goods, gross profit and per-seller performance for any date range |
| Administration | **İşçilər** / **Filiallar** (`/users`, `/stores`) | Manage employees, roles, passwords and branches |
| AI | **AI Sifariş** (`/ai-reorder`) | An AI model (OpenAI or Claude) suggests which products to reorder and how many, from stock and recent sales; checked against business rules, with a rule-based fallback |
| Monitoring | Grafana dashboard (http://localhost:3001) | System, business and AI metrics with thresholds; alerts sent to Telegram |

## Tech stack

| Layer | Technology |
| :--- | :--- |
| Backend | Java 21, Spring Boot 3.4.1 (Web, Data JPA, Security, Actuator), JJWT 0.11.5, Lombok |
| Database | PostgreSQL 16 (schema managed by Hibernate `ddl-auto=update`) |
| Frontend | React 19, React Router 7, React Bootstrap 2 / Bootstrap 5, Axios, React Icons, Create React App 5 |
| Serving | Nginx (serves the React build and proxies `/api` to the backend) |
| Containers | Docker, Docker Compose |
| CI/CD | GitHub Actions → Docker Hub → server via SSH |

## Architecture

```
Browser
   │  http://localhost:3000
   ▼
┌──────────────────────────┐        ┌──────────────────────────┐        ┌──────────────────────┐
│ frontend (Nginx)         │ /api/* │ backend (Spring Boot)    │  JDBC  │ database (Postgres)  │
│ React build              │ ─────► │ REST API, JWT, JPA       │ ─────► │ retail_db            │
│ container port 80 → 3000 │        │ port 8080                │        │ 5432 → host 5439     │
└──────────────────────────┘        └──────────────────────────┘        └──────────────────────┘
```

- The browser only talks to Nginx. Nginx serves the React files and forwards every `/api/...` request
  to the backend, so the frontend uses the relative base URL `/api` and there are no CORS issues.
- The backend is stateless: after login it returns a JWT (valid for 24 hours) that the frontend sends
  as `Authorization: Bearer <token>` on every request.
- Data is stored in the `retail_postgres_data` Docker volume and survives restarts.

Backend packages (`retail-backend/src/main/java/com/retail/app`):

| Package | Contents |
| :--- | :--- |
| `controller` | REST endpoints (`/api/...`) |
| `service` | Business logic (sales, purchases, stock, cash, transfers, admin safe, reports) |
| `model`, `model/enums` | JPA entities and enums (roles, payment types, statuses, transaction types) |
| `repository` | Spring Data repositories and report queries |
| `dto`, `mapper` | Request/response objects |
| `security` | JWT creation and the authentication filter |
| `config` | Security rules, beans and the demo data seeder |

## Repository structure

| Path | What it is |
| :--- | :--- |
| `retail-backend/` | Spring Boot backend (Maven wrapper, Dockerfile) |
| `retail-frontend/` | React frontend (Dockerfile, `nginx.conf`) |
| `docker-compose.yml` | Database, backend, frontend and monitoring services |
| `monitoring/` | Prometheus alert rules, Alertmanager (Telegram) and Grafana dashboard |
| `docs/use-cases.md` | The four main use cases, their error paths and the demo order |
| `docs/monitoring.md` | Metrics, thresholds, Telegram setup and alert response steps |
| `scripts/run-docker.sh` | Build, start, wait until ready, open the browser, follow logs |
| `.idea/runConfigurations/` | PyCharm run configuration **Retail (Docker)** |
| `.env.example` | Template for local environment variables |
| `.github/workflows/` | Backend and frontend CI/CD pipelines |
| `swrms-api-v1/` | Earlier SWRMS API prototype (v1) with its own docs |

## Quick start (Docker)

### Prerequisites

- [Docker Desktop](https://www.docker.com/products/docker-desktop/) running
- Free ports **3000**, **8080** and **5439**
- For the one-click option: PyCharm (or another JetBrains IDE) with the bundled **Shell Script** plugin

### Option A — one click in PyCharm

1. Open the repository root folder in PyCharm.
2. Choose **Retail (Docker)** in the run configuration list.
3. Press **Run**.

### Option B — terminal script

```bash
./scripts/run-docker.sh
```

Both options run the same script. It:

1. checks that Docker is running,
2. creates `.env` from `.env.example` with a random `JWT_SECRET` if it does not exist yet,
3. builds and starts all containers (`docker compose up --build`),
4. waits until the app answers, opens http://localhost:3000 and follows the logs.

Stopping the run (Stop in PyCharm, or `Ctrl+C`) also stops the containers. The first start takes a few
minutes because Docker images and Maven/npm packages are downloaded; later starts use the cache.

### Option C — Docker Compose directly

```bash
cp .env.example .env   # then set a real JWT_SECRET, see Configuration
docker compose up --build -d
```

```bash
docker compose down        # stop, keep data
```

```bash
docker compose down -v     # stop and DELETE all data (fresh database)
```

### Addresses

| Service | URL |
| :--- | :--- |
| Application | http://localhost:3000 |
| Backend API | http://localhost:8080/api |
| Backend health | http://localhost:8081/actuator/health (this computer only) |
| Grafana dashboard | http://localhost:3001 (this computer only) |
| Prometheus alerts | http://localhost:9090/alerts (this computer only) |
| Alertmanager | http://localhost:9093 (this computer only) |
| PostgreSQL | `localhost:5439`, database `retail_db` (user and password from `.env`) |

## Demo data and accounts

When the database is empty, the backend fills it with realistic demo data so every page has content:

- 3 branches: **Baş Ofis / Anbar**, **Yasamal Filialı**, **Nərimanov Filialı**
- 6 employees, 24 products, 5 suppliers, 11 customers (7 with debts)
- about 40 sales (cash, credit, reservations, returns), 8 purchases, 3 branch transfers (2 pending)
- cash entries (rent, utilities, salaries, payments) and admin safe activity
- dates spread over the last 30 days, so reports and histories look real

| Username | Password | Role | Branch |
| :--- | :--- | :--- | :--- |
| `admin` | `admin123` | ADMIN | Baş Ofis / Anbar |
| `menecer` | `demo123` | MANAGER | Baş Ofis / Anbar |
| `satici1`, `satici2` | `demo123` | SELLER | Baş Ofis / Anbar |
| `mudur` | `demo123` | MUDUR | Yasamal Filialı |
| `satici3` | `demo123` | SELLER | Yasamal Filialı |
| `satici4` | `demo123` | SELLER | Nərimanov Filialı |

- The `admin` account is always created on startup if it is missing (even without demo data).
- Demo data is created **only** when `DEMO_DATA=true` and the database has no products and no sales,
  so it never touches real data. All records are created through the real services, so stock, cash
  and debts are consistent.
- To turn it off, set `DEMO_DATA=false` in `.env`. To start over with fresh demo data, run
  `docker compose down -v` and start again.
- These are local test accounts only. Change the passwords in any shared or deployed environment.

## Configuration

### Root `.env` (used by Docker Compose)

Real values live in `.env`, which is git-ignored. `.env.example` is the committed template.

| Variable | Used by | Description |
| :--- | :--- | :--- |
| `POSTGRES_DB` | database, backend | Database name (default `retail_db`) |
| `POSTGRES_USER` | database, backend | Database user |
| `POSTGRES_PASSWORD` | database, backend | Database password |
| `JWT_SECRET` | backend | Base64 key (at least 32 bytes) used to sign login tokens. Generate one with `openssl rand -base64 32` |
| `DEMO_DATA` | backend | `true` fills an empty database with demo data (local only) |
| `OPENAI_API_KEY` | backend | OpenAI API key for AI reorder suggestions (used first when set; the account needs credits). Never sent to the browser |
| `OPENAI_MODEL` | backend | OpenAI model, default `gpt-5.4-mini` |
| `ANTHROPIC_API_KEY` | backend | Claude API key, used when no OpenAI key is set. With neither key, the page uses the rule-based suggestions only |
| `TELEGRAM_BOT_TOKEN` / `TELEGRAM_CHAT_ID` | alertmanager | Telegram bot and chat for alert notifications ([setup](docs/monitoring.md#telegram-setup)). Empty: alerts show only in Grafana and Alertmanager |
| `GRAFANA_ADMIN_PASSWORD` | grafana | Grafana admin password (the dashboard itself opens read-only without login) |

Changing `JWT_SECRET` logs everyone out (old tokens stop working). Changing the database password
after the volume was created has no effect on the existing database; run `docker compose down -v` to
recreate it.

### Backend settings (`retail-backend/src/main/resources/application.properties`)

| Environment variable | Default | Description |
| :--- | :--- | :--- |
| `DB_HOST` / `DB_PORT` / `DB_NAME` | `localhost` / `5439` / `retail_db` | Database location |
| `DB_USERNAME` / `DB_PASSWORD` | `postgres` / `postgres` | Database credentials |
| `JWT_SECRET` | development key | Token signing key; always set it outside local development |
| `DEMO_DATA` | `false` | Demo data seeder (`app.demo-data`) |
| `AI_PROVIDER` | `auto` | `auto` (OpenAI if its key is set, else Claude), `openai` or `anthropic` |
| `OPENAI_API_KEY` / `OPENAI_MODEL` / `OPENAI_REASONING_EFFORT` | empty / `gpt-5.4-mini` / `low` | OpenAI settings |
| `ANTHROPIC_API_KEY` / `ANTHROPIC_MODEL` / `ANTHROPIC_EFFORT` | empty / `claude-opus-5-5` / `low` | Claude settings |
| `AI_TIMEOUT_SECONDS` | `20` | Longest wait for the AI before falling back to the rules |
| `AI_ENABLED` | `true` | Set to `false` to switch the AI off and use the rules only |

Docker Compose sets these for the backend container automatically from `.env`.

### Frontend settings

| Variable | Where | Description |
| :--- | :--- | :--- |
| `REACT_APP_API_BASE_URL` | build argument (Docker) | `/api` — requests go through Nginx |
| `REACT_APP_API_BASE_URL` | `retail-frontend/.env` (npm start) | `http://localhost:8080/api` — direct to the backend in development |

## Local development without Docker

Use this when you change code often: the frontend reloads instantly and the backend can be debugged in
the IDE.

1. Start only the database (Docker):

   ```bash
   docker compose up -d database
   ```

2. Start the backend (Java 21, port 8080). With the default settings it connects to `localhost:5439`.
   Add `DEMO_DATA=true` in front of the command to load demo data into an empty database.

   ```bash
   cd retail-backend && ./mvnw spring-boot:run
   ```

3. Start the frontend in another terminal (Node 20, port 3000):

   ```bash
   cd retail-frontend && npm ci && npm start
   ```

## Roles and permissions

| Role | Meaning | Main abilities |
| :--- | :--- | :--- |
| **ADMIN** | Head office administrator | Sees and manages every branch; manages employees and branches; deletes records; all reports and the admin safe of every branch |
| **MANAGER** | Branch manager (*menecer*) | Manages their own branch: cash income and expenses, editing manual cash entries, customer and supplier payments, reports, admin safe of their branch |
| **MUDUR** | Branch director (*müdür*) | Purchases, cash income and expenses, customer and supplier payments, admin safe of their own branch |
| **SELLER** | Seller (*satıcı*) | The only role that can make sales and complete reservations (POS); purchases; returns; sees their own branch |

Rules enforced by the backend:

- Every endpoint except login and the health check requires a valid JWT.
- Users who are not ADMIN only see and change data of their own branch.
- All `DELETE` requests, creating employees and creating branches are ADMIN only.
- Sellers cannot pay supplier or customer debts.
- Only hand-entered cash income/expense rows can be edited (ADMIN, or MANAGER for their own branch).

## Business rules

**Stock and cost price**
- Purchases increase stock. The product's cost price becomes the weighted average of the existing
  stock and the new delivery.
- Each sale line stores the cost price at the moment of sale, so profit stays correct later.
- A reservation increases *reserved quantity* without reducing stock; stock is reduced when it is completed.

**Sales**
- **Cash sale:** paid in full, money goes into the branch cash register.
- **Credit sale:** an optional down payment goes into the cash register; the rest is added to the
  customer's debt.
- **Reservation (beh):** the deposit goes into the cash register; when completed, the remaining amount is
  paid in cash or added to the customer's debt.
- **Return:** creates a return receipt (`R-...`), puts stock back, and either pays cash back or reduces
  the customer's debt. **Cancel** reverses a whole sale.

**Customers and suppliers**
- A customer's debt goes up with credit sales and down with payments and credit returns.
- Buying from a supplier on credit increases what we owe them. Paying them (from the branch cash
  register or from the admin safe) reduces it.

**Branch transfers**
- Sending goods reduces the sender's stock immediately and creates a *pending* transfer.
- The receiving branch accepts it: stock is added to the product with the same name, or a new product
  is created.
- The receiving branch owes the sender the cost value of accepted goods; payments between branches
  reduce that debt.

**Cash register and admin safe**
- Every money movement is a cash transaction of a branch (sales, deposits, debt payments, refunds,
  purchases, expenses, income).
- **Kassa Transferi** moves money from a branch cash register into that branch's **admin safe**. The safe
  is a separate ledger, so the money is not counted twice in reports. Suppliers can then be paid
  from the safe.
- Rows created automatically by sales, purchases, returns, debt payments and transfers are locked,
  because other records depend on them.

**Reports**
- For a date range and branch: income (sales and other), expenses by category (fixed, variable,
  credit, supplier payments, refunds), net cash, sales turnover, cost of goods, gross profit, and
  sales/profit per seller.

## AI reorder suggestions

**Use case.** A branch manager (ADMIN, MANAGER or MUDUR) opens **AI Sifariş**, picks the branch (admin
only) and presses **Tövsiyə al**. The system returns the products to reorder, the quantity, a priority
and a one-sentence reason in Azerbaijani. Sellers cannot use it, and managers only see their own branch.

**How it works** (`retail-backend/src/main/java/com/retail/app/ai`):

1. `AiReorderService` builds a snapshot for every product of the branch: stock, reserved units,
   available (= stock − reserved), minimum stock, and net units sold in the last 7 and 30 days
   (returns subtracted, cancelled sales left out).
2. The snapshot goes to the configured model with the same instructions (`ReorderPrompt`) and
   **structured outputs**, so the answer always matches the `ReorderPlan` JSON schema:
   - `OpenAiReorderClient`: OpenAI Chat Completions (`gpt-5.4-mini`, reasoning effort `low`),
     `response_format` `json_schema` in strict mode;
   - `ClaudeReorderClient`: Claude (`claude-opus-5-5`, effort `low`); if the model declines, the API's
     server-side fallback retries on another model.
3. `ReorderRules.validate` checks the answer against the business rules:
   - every product id exists in the branch, and none appears twice;
   - quantity is at least 1 and at most 3× the expected monthly sales + 2× minimum stock;
   - priority and reason are present, and the reason is at most 300 characters;
   - every **critical** product (available ≤ minimum stock) is in the list.
4. If there is no API key, the call fails or takes longer than 20 seconds, the model declines, or
   any check fails, `ReorderAdvisor` uses the **rule-based plan** instead: cover 14 days of sales
   at the 30-day average, plus the minimum stock. The page shows which source was used and why.

**Why this approach.** Ordering from a simple 30-day average misses trends: a product whose sales
jumped this week runs out, and a product that stopped selling gets reordered anyway. The AI reads both
the 7-day and the 30-day pace and explains each decision in plain words. The structured schema and
the rule checks make sure a wrong answer can never reach the user, and the rules keep the page working
when the AI is unavailable.

**Metrics** (Micrometer, for monitoring): `retail.ai.reorder.requests` (tags `source` = `ai` or
`fallback`, `reason` = fallback reason) and `retail.ai.reorder.latency` (tag `source`).

**Evaluation.** `retail-backend/src/test/resources/ai-eval/reorder-cases.json` holds 12 branch
snapshots with 37 labelled reorder decisions, including demand spikes, products that stopped selling
and stock hidden by reservations. The rule-only baseline gets 32/37 (86.5%) right. To measure the AI on
the same set (12 API calls; needs `OPENAI_API_KEY` or `ANTHROPIC_API_KEY` in the environment):

```bash
cd retail-backend && AI_EVAL=true ./mvnw test -Dtest=ReorderEvaluationTest
```

The report (decision accuracy, check pass rate, fallback rate, response time p50/p95) is written to
`retail-backend/target/ai-eval/report.md`. Set `AI_EVAL_RUNS=3` to run every case three times.

## Monitoring and alerting

Prometheus collects the backend's metrics every 10 seconds, Alertmanager sends alerts to Telegram,
and Grafana (http://localhost:3001) shows them on the dashboard **Retail POS - Overview**.

| Category | Metric | Alert threshold |
| :--- | :--- | :--- |
| System | Backend up | down for 1 minute |
| System | API error rate (HTTP 5xx) | > 5% for 2 minutes |
| System | API p95 response time | > 1 s for 5 minutes |
| Business | Products at or below minimum stock, per branch | > 5 products |
| Business | Sales and returns today, per branch | dashboard only |
| AI | AI fallback rate | > 50% over 30 minutes |
| AI | AI p95 response time | > 15 s |

Every Telegram alert names the metric, its value and the threshold, and points to the response
steps. The reasons for each threshold, the Telegram setup, the live-demo steps and the response
steps are in [docs/monitoring.md](docs/monitoring.md).

The backend's actuator (health and Prometheus metrics) runs on its own port, 8081, which only the
Docker network and this computer can reach; Nginx does not expose it.

## API reference

All paths start with `/api`. Send `Authorization: Bearer <token>` except for `/api/auth/*`.

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin123"}'
```

The response contains `token`, `role`, `fullName`, `storeId` and `storeName`.

| Method | Path | Description |
| :--- | :--- | :--- |
| **Auth** | | |
| POST | `/auth/login` | Log in, returns a JWT |
| POST | `/auth/register` | Register a user |
| **Products** | | |
| GET | `/products?storeId=` | List products (filtered by branch for non-admins) |
| POST | `/products` | Create a product in the user's branch |
| PUT | `/products/{id}` | Update a product |
| PUT | `/products/{id}/stock` | Adjust stock |
| DELETE | `/products/{id}` | Delete a product |
| GET | `/products/{id}/history` | Sales and purchases of a product |
| **Sales** | | |
| GET | `/sales?storeId=` | List sales |
| POST | `/sales` | New sale (cash, credit or reservation) |
| POST | `/sales/complete-reservation` | Complete a reservation |
| POST | `/sales/return` | Return items from a receipt |
| POST | `/sales/{id}/cancel` | Cancel a sale |
| GET | `/sales/search`, `/sales/code/{code}` | Find a receipt by code |
| DELETE | `/sales/{id}` | Delete a sale |
| **Purchases** | | |
| GET | `/purchases` | Purchase history |
| POST | `/purchases` | Receive goods from a supplier |
| **Customers** | | |
| GET / POST | `/customers` | List / create customers |
| GET / PUT / DELETE | `/customers/{id}` | Get / update / soft-delete a customer |
| PUT | `/customers/{id}/restore` | Restore a deleted customer |
| POST | `/customers/{id}/pay` | Customer pays part of their debt |
| GET | `/customers/{id}/history` | Sales and payments of a customer |
| **Suppliers** | | |
| GET / POST | `/companies` | List / create suppliers |
| GET / PUT / DELETE | `/companies/{id}` | Get / update / delete a supplier |
| POST | `/companies/{id}/pay?amount=` | Pay a supplier from the branch cash register |
| POST | `/companies/{id}/pay-from-manager?amount=&storeId=` | Pay a supplier from the admin safe |
| POST | `/companies/{id}/debt?amount=` | Increase the debt to a supplier |
| GET | `/companies/{id}/payments` | Payments to a supplier |
| **Cash register and admin safe** | | |
| GET | `/finance?storeId=` | Cash transactions |
| GET | `/finance/balance` | Cash balance of the user's branch |
| POST | `/finance/transaction` | Manual income or expense |
| PUT | `/finance/{id}` | Edit a manual income or expense |
| DELETE | `/finance/{id}` | Delete a cash transaction |
| GET | `/finance/manager-balance?storeId=` | Admin safe balance of a branch |
| GET | `/finance/manager-safe?storeId=` | Admin safe history |
| POST | `/finance/transfer-to-manager?amount=&storeId=` | Move money from the cash register to the admin safe |
| **Branch transfers** | | |
| POST | `/transfers/create` | Send goods to another branch |
| GET | `/transfers/incoming` | Pending transfers for the user's branch |
| POST | `/transfers/accept/{id}` | Accept a transfer |
| POST | `/transfers/pay-debt` | Pay another branch |
| GET | `/transfers/debt/{targetStoreId}` | Debt between two branches |
| **Reports** | | |
| GET | `/reports?startDate=YYYY-MM-DD&endDate=YYYY-MM-DD&storeId=` | Financial report |
| **Users and branches** | | |
| GET / POST | `/users` | List / create employees |
| GET | `/users/store-users` | Employees of the user's branch |
| PUT | `/users/{id}/change-password` | Change an employee's password |
| DELETE | `/users/{id}` | Delete an employee |
| GET / POST | `/stores` | List / create branches |
| **AI** | | |
| GET | `/ai/reorder-suggestions?storeId=` | AI reorder suggestions for a branch (ADMIN any branch; MANAGER, MUDUR own branch) |
| GET | `/ai/status` | Whether the AI is configured (`aiEnabled`) |

A rejected request (a business rule, for example not enough stock) returns HTTP 400 with
`{"message": "..."}`, which the pages show to the user. Unexpected server errors return HTTP 500
with a general message; the details go only to the backend log. A missing or expired login
returns 403.

## Testing

Backend tests: unit tests for the AI rules, output checks and fallback, the AI test-set baseline, and
a Spring context test that needs the database from `docker compose up -d database`:

```bash
cd retail-backend && ./mvnw test
```

Frontend production build (also run inside the frontend Docker build):

```bash
cd retail-frontend && npm ci && npm run build
```

Manual smoke test: start the app, log in as each demo account and open every page in the menu.

## CI/CD

Two GitHub Actions workflows live in `.github/workflows/`:

| Workflow | Runs when | Steps |
| :--- | :--- | :--- |
| `backend-pipeline.yml` | push to `main` that changes `retail-backend/**`, or manually | Maven build → Docker image → push to Docker Hub → SSH to the server and restart the `backend` service |
| `frontend-pipeline.yml` | push to `main` that changes `retail-frontend/**`, or manually | Docker image → push to Docker Hub → SSH to the server and restart the `frontend` service |

Required repository secrets (**Settings → Secrets and variables → Actions**):

| Secret | Description |
| :--- | :--- |
| `DOCKER_USERNAME` | Docker Hub user name; images are pushed as `<DOCKER_USERNAME>/retail-backend:latest` and `<DOCKER_USERNAME>/retail-frontend:latest` |
| `DOCKER_PASSWORD` | Docker Hub access token |
| `HOST` | Server IP or host name |
| `USERNAME` | SSH user on the server |
| `PASSWORD` | SSH password |

The server must have a `docker-compose.yml` in `/root` that uses these image names. Without the
secrets the pipelines stop at the Docker Hub login step and nothing is deployed. Demo data is off by
default on servers (`DEMO_DATA` is not set there).

## Troubleshooting

| Problem | Fix |
| :--- | :--- |
| `Docker işləmir` / cannot connect to Docker | Start Docker Desktop and wait until it is running |
| `npm ci` fails: *package.json and package-lock.json are not in sync* | The lock file was created with a different npm version. Regenerate it with the same npm as the image: `docker run --rm -v "$PWD/retail-frontend":/app -w /app node:20-alpine npm install --package-lock-only` |
| Maven: *Could not resolve dependencies* during the build | Usually a temporary network problem. Run the build again |
| Port 3000, 8080 or 5439 already in use | Stop the other program, or change the left side of the port mapping in `docker-compose.yml` |
| Login suddenly fails with 401/403 | The token expired (24 h) or `JWT_SECRET` changed. Log out and log in again |
| Demo data does not appear | The database is not empty. Run `docker compose down -v` (deletes all data) and start again |
| `.env faylında ... yoxdur` when starting | `.env` is missing a variable. Copy the missing line from `.env.example` |

## Legacy SWRMS API v1 prototype

`swrms-api-v1/` contains the first prototype of the project: an in-memory REST API for products with
token-based access control, its API documentation and a Postman collection. It is kept for reference
and is not used by the current application. See [swrms-api-v1/README.md](swrms-api-v1/README.md).

## Team

Group 12 — see [swrms-api-v1/CONTRIBUTORS.md](swrms-api-v1/CONTRIBUTORS.md) for team members and
responsibilities.
