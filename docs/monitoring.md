# Monitoring and alerting

The backend publishes metrics; **Prometheus** collects them every 10 seconds and checks the alert
rules; **Alertmanager** sends firing alerts to **Telegram**; **Grafana** shows everything on one
dashboard. All of it starts with the rest of the app:

```bash
docker compose up -d --build
```

| Tool | URL | What it is for |
|---|---|---|
| Grafana | http://localhost:3001 | Dashboard "Retail POS - Overview" (opens without login, read-only) |
| Prometheus | http://localhost:9090/alerts | Alert rules and their current state |
| Alertmanager | http://localhost:9093 | Alerts sent or waiting to be sent |
| Raw metrics | http://localhost:8081/actuator/prometheus | What the backend publishes |

The monitoring ports and the backend's actuator port (8081) are bound to `127.0.0.1`, so they are
reachable only from the computer running Docker. Nginx does not proxy them.

## Metrics, thresholds and why

| Category | Metric | Threshold | Why this threshold |
|---|---|---|---|
| System | Backend up (`up{job="retail-backend"}`) | = 0 for 1 minute | Every page needs the backend, so one minute down already stops sales. |
| System | API error rate: share of `/api` requests with HTTP 5xx, over 5 minutes | > 5% for 2 minutes | A healthy POS has almost no 5xx errors; 1 in 20 failing means sales or payments are being lost. |
| System | API response time, p95 of `/api` requests over 5 minutes (AI endpoint excluded) | > 1 s for 5 minutes | A cashier scanning items needs answers in under a second; slower than that queues customers at the till. |
| Business | Products at or below minimum stock, per branch (`retail_stock_below_min_products`) | > 5 products | With more than 5 products under their minimum, the branch starts turning customers away; it is time to reorder. |
| Business | Sales today, count and amount per branch (`retail_sales_today_count`, `retail_sales_today_amount_azn`), returns today (`retail_returns_today_count`) | Shown on the dashboard, no alert | Sales follow the day and the season, so a fixed limit would give false alarms; the team reads them next to the stock numbers. |
| AI | AI fallback rate: share of AI reorder requests that used the rule-based plan, over 30 minutes (`retail_ai_reorder_requests_total`) | > 50%, at least 2 requests | Occasional fallbacks are expected, but more than half means the AI provider, key or credits are broken. |
| AI | AI response time, p95 over 30 minutes (`retail_ai_reorder_latency_seconds`) | > 15 s | The request gives up at 20 s; above 15 s many answers will soon time out and fall back. |

The rules are in [`monitoring/prometheus/alert-rules.yml`](../monitoring/prometheus/alert-rules.yml).
Every alert message names the metric, its current value and the threshold:

```
🔴 ALERT LowStockProducts (warning, business)
Branch Baş Ofis / Anbar has 6 products at or below minimum stock.

Metric: retail_stock_below_min_products (per branch)
Value: 6 products
Threshold: > 5 products
Why this threshold: With more than 5 products under their minimum, the branch starts turning customers away; it is time to reorder.
Response steps: docs/monitoring.md → lowstockproducts
```

When the problem is gone, Telegram gets a second message:

```
✅ RESOLVED LowStockProducts (business)
Branch: Baş Ofis / Anbar
Metric: retail_stock_below_min_products (per branch) no longer meets the alert condition (> 5 products).
Last value while firing: 6 products
```

## Telegram setup

1. In Telegram, open **@BotFather**, send `/newbot` and follow the steps. It answers with the bot
   token (`123456789:AA...`). Treat it like a password.
2. Send any message to your new bot. For the whole team, add the bot to a group and send a message
   there.
3. Open `https://api.telegram.org/bot<TOKEN>/getUpdates` in a browser and copy `"chat":{"id": ...}`.
   A group id is negative, for example `-1001234567890`.
4. Put both in `.env` (never commit it):
   ```
   TELEGRAM_BOT_TOKEN=123456789:AA...
   TELEGRAM_CHAT_ID=-1001234567890
   ```
5. Restart Alertmanager: `docker compose up -d alertmanager`. Its log says
   `Telegram notifications on` when both are set.
6. Send a test notification:
   ```bash
   curl -s -XPOST localhost:9093/api/v2/alerts -H 'Content-Type: application/json' -d '[{"labels":{"alertname":"TestAlert","severity":"info","category":"system","runbook":"test"},"annotations":{"summary":"Telegram test from Retail POS.","metric":"test","value":"1","threshold":"> 0","reason":"Checking the notification channel."}}]'
   ```

Without a token, alerts still show in Grafana and Alertmanager; nothing is sent.

## Live demo: the low-stock alert

With the demo data, the branch **Baş Ofis / Anbar** has exactly 5 products at or below their minimum
stock, which is the threshold. One sale pushes it over:

1. Open Grafana (http://localhost:3001): "Products below minimum stock" shows 5 for Baş Ofis.
2. In the app, sell **1 × Hamam mebeli 80 sm, ağ** in Baş Ofis (available 3, minimum 2).
3. Within about 20 seconds the panel shows 6, the "Alerts firing now" table lists
   `LowStockProducts`, and Telegram receives the alert.
4. Follow the response steps below: open **AI Sifariş** and order the products.
5. After a purchase brings the stock back up (or the sale is returned), Telegram receives
   ✅ RESOLVED.

## Response steps

### BackendDown

1. Check the containers: `docker compose ps`. Is `backend` running, restarting or unhealthy?
2. Read the last errors: `docker compose logs backend --tail 100`.
3. If the database is the cause (connection refused, authentication failed), check
   `docker compose ps database` and the database settings in `.env`.
4. Restart the backend: `docker compose up -d backend`, wait for `healthy`, then open the app and log in.
5. Tell the branches when sales work again, and write down the cause and the fix.

### HighApiErrorRate

1. In Grafana, look at "API requests per second" to see which status codes rose and when.
2. Find the failing requests: `docker compose logs backend --since 10m | grep -E "ERROR|Exception"`.
3. If every request fails, check the database (`docker compose ps database`, disk space, connections).
4. If one endpoint fails after a deployment, roll back to the previous version and open a bug.
5. Watch the error rate drop below 5% and wait for the ✅ RESOLVED message.

### SlowApiResponses

1. In Grafana, check whether the slowdown matches a rise in requests per second.
2. Check the server: `docker stats` (CPU and memory of backend and database).
3. Look for slow database work in `docker compose logs backend --since 15m`, for example a large report.
4. If one action is slow, ask staff to avoid it until fixed; restart the backend if memory is full.
5. Record which request was slow so it can be optimised (index, pagination).

### LowStockProducts

1. Open **AI Sifariş** in the app for the branch named in the alert and press **Tövsiyə al**.
2. Check the suggested quantities with the branch manager (planned promotions, supplier delays).
3. Order through **Mal alışı**, or move stock from another branch with **Transfer**.
4. If minimum levels are set too high for a product, ask the admin to adjust them.
5. The alert resolves when the branch has 5 or fewer products under minimum.

### AiFallbackRateHigh

1. Open AI Sifariş once: the page shows why it used the rules (no key, API error, timeout, refusal,
   failed check).
2. API error `credit_balance_exhausted` or `insufficient_quota`: add credits on the provider's billing page.
   HTTP 401: the key is wrong or revoked; put a new one in `.env` and run `docker compose up -d backend`.
3. Timeouts: see AiSlowResponses below.
4. Failed checks: read the reason in `docker compose logs backend | grep "AI reorder"` and report the
   case; the rule-based plan keeps the page usable meanwhile.
5. Tell managers that suggestions are rule-based until the alert resolves.

### AiSlowResponses

1. Check the provider's status page for an incident.
2. Look at the token counts in `docker compose logs backend | grep "OpenAI usage"`; many reasoning
   tokens mean slow answers.
3. Lower the effort (`OPENAI_REASONING_EFFORT=low` or `minimal`) or pick a faster model
   (`OPENAI_MODEL`), then `docker compose up -d backend`.
4. If answers must wait longer, raise `AI_TIMEOUT_SECONDS`, knowing users wait longer too.
5. Confirm in Grafana that p95 falls below 15 s.
