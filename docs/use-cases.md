# Use cases

Four use cases that the system supports from start to finish. Each one lists the actor, the goal,
the main steps, the error and alternative paths, and the result, and each one is shown in the live
demo (see [Demo order](#demo-order) at the end).

Screen labels are written as they appear in the app (Azerbaijani). Demo accounts are listed in the
[README](../README.md#demo-data-and-accounts).

| ID | Use case | Actor | Page |
|---|---|---|---|
| UC1 | Sell products at the till | Seller (Satıcı) | **Satış** (`/pos`) |
| UC2 | Return a sold product | Seller (Satıcı) | **Qaytarma** (`/return`) |
| UC3 | Reorder stock with AI suggestions | Manager / Müdür / Admin | **AI Sifariş** (`/ai-reorder`), **Mal Alışı** (`/purchase`) |
| UC4 | Respond to a low-stock alert | Admin (on duty) | Telegram, Grafana, then UC3 |

---

## UC1 — Sell products at the till

| | |
|---|---|
| **Actor** | Seller (role SELLER), assigned to a branch |
| **Goal** | Record a customer's purchase, take the payment and take the goods out of stock |
| **Preconditions** | The seller is logged in; the products exist in the seller's branch |
| **Trigger** | A customer brings goods to the till |

**Main steps**

1. The seller opens **Satış** and finds each product by name or barcode (**Barkod və ya Ad axtar...**),
   then sets the quantity and, if needed, the price.
2. The seller types the invoice number (**Qaimə Kodu**, digits only) and presses **Satışı Tamamla**.
3. In the payment window the seller chooses **💵 Nağd** (cash) and confirms.
4. The system checks on the server that the user is a seller, that every product belongs to this
   branch and that there is enough stock.
5. The system saves the sale with a receipt code (`S-XXXXXX`), lowers the stock, and adds the cash to
   the branch's cash register (**Kassa**).

**Error and alternative paths**

- **E1 – Not enough stock.** The quantity is more than the stock. The server refuses the whole sale
  and the page shows *"Anbarda kifayət qədər mal yoxdur! (Mövcud: 3)"*. Nothing is saved and the stock
  does not change.
- **E2 – Wrong role.** A manager or admin tries to sell. The server refuses: *"İcazə yoxdur: Satış
  əməliyyatını yalnız SATICI (SELLER) icra edə bilər!"*
- **E3 – Missing invoice number.** The page asks for it: *"Qaimə kodu məcburidir və yalnız rəqəmlərdən
  ibarət olmalıdır!"*
- **A1 – Sale on credit (Nisyə).** The seller picks **Nisyə** and a customer (required). The amount
  not paid now is added to the customer's debt.
- **A2 – Reservation (Beh).** The seller presses **Beh / Rezerv**, picks a customer (required) and
  takes a deposit. The goods are reserved, not sold; they are no longer available to other customers.

**Result.** The sale appears in **Satış Tarixçəsi**, the stock is lower, the cash register shows the
income, and the business metrics (sales today, products below minimum) update within 15 seconds.

---

## UC2 — Return a sold product

| | |
|---|---|
| **Actor** | Seller (role SELLER) of the branch where the sale was made |
| **Goal** | Take back goods from a customer and give the money back |
| **Preconditions** | The customer has the receipt code of a sale from this branch |
| **Trigger** | A customer brings goods back |

**Main steps**

1. The seller opens **Qaytarma** and types the receipt code (`S-8492` or just `8492`), then presses
   **Axtar**.
2. The system finds the sale and shows its products, quantities and prices.
3. The seller presses **Seç** next to each product being returned and sets **Qaytarılan Say**; the
   page does not allow more than was sold.
4. The seller presses **QAYTARMANI TƏSDİQLƏ** and confirms.
5. The system saves a return receipt (`R-XXXXXX`), puts the goods back in stock, and takes the refund
   out of the cash register.

**Error and alternative paths**

- **E1 – Receipt not found.** The code is wrong. The page shows *"Çek tapılmadı: S-NOPE99"*.
- **E2 – Receipt of another branch.** The server refuses: *"Bu çek sizin mağazaya aid deyil!"*
- **E3 – Sale already cancelled.** The receipt is marked **ARTIQ QAYTARILIB!** and its products cannot
  be selected.
- **E4 – Nothing selected.** The page shows *"Qaytarılacaq məhsul seçilməyib!"*
- **A1 – Partial return.** The customer returns only some of the products or fewer units; only those
  are refunded.

**Result.** A return receipt exists, the stock is higher again, the cash register shows the refund,
and the "Returns today" metric goes up.

---

## UC3 — Reorder stock with AI suggestions

| | |
|---|---|
| **Actor** | Manager (MANAGER), Müdür (MUDUR) or Admin. A seller is not allowed |
| **Goal** | Decide which products to order and how many, then record the purchase |
| **Preconditions** | Logged in; for the AI answer, an OpenAI or Claude API key is set on the server |
| **Trigger** | Planned weekly ordering, or a low-stock alert (UC4) |

**Main steps**

1. The actor opens **AI Sifariş**. An admin also picks the branch; managers and müdürs see their own.
2. The actor presses **Tövsiyə al**.
3. The server collects each product's stock, reserved units, minimum stock and net sales of the last
   7 and 30 days, and sends them to the AI model. The API key never leaves the server.
4. The AI returns a list: product, quantity, priority (**Yüksək / Orta / Aşağı**) and a short reason in
   Azerbaijani, for example *"Satıla bilən 3 əd., minimum 3, son 7 gündə 5 satış; 14 gün üçün 13 əd.
   lazımdır."*
5. The server checks the answer against business rules: known products only, no duplicates, quantity
   between 1 and a sensible maximum, priority and reason filled in, and every product below its
   minimum included.
6. The page shows the list, the source (**AI tövsiyəsi**), the response time and how many products were
   checked.
7. An admin or müdür presses **Mal alışına keç**, enters the supplier, the quantities and purchase
   prices, and presses **TƏSDİQLƏ (Stoka Vur)**. Stock goes up. The purchase is recorded for the
   user's own branch.

**Error and alternative paths**

- **E1 – AI unavailable or wrong.** No key, an API error (for example no credits), a timeout over
  20 seconds, a refusal, or an answer that fails a rule check. The page switches to the rule-based
  plan, labelled **Qayda üzrə (ehtiyat)**, and shows why, e.g. *"AI xidməti xəta qaytardı (HTTP 429,
  credit_balance_exhausted)."* The page keeps working.
- **E2 – Seller opens the page.** The link is hidden; the server also refuses: *"Səlahiyyətiniz yoxdur!
  AI sifariş tövsiyəsi Admin, Menecer və Müdür üçündür."*
- **E3 – Manager asks for another branch.** *"Yalnız öz filialınız üçün tövsiyə ala bilərsiniz!"*
- **E4 – Purchase without a price.** *"Xəta: '…' məhsulunun alış qiyməti boş ola bilməz!"*
- **A1 – Manager role.** A manager can read the suggestions but the purchase itself is entered by an
  admin or müdür.

**Result.** The branch knows what to order and why; after the purchase the stock is higher and the
supplier debt or cash register is updated. Every request is counted in the AI metrics (AI or fallback,
response time).

---

## UC4 — Respond to a low-stock alert

| | |
|---|---|
| **Actor** | Admin on duty; the monitoring system (Prometheus, Alertmanager) starts the use case |
| **Goal** | Notice quickly that a branch is running short of many products and fix it |
| **Preconditions** | The monitoring stack is running and Telegram is set up ([docs/monitoring.md](monitoring.md)) |
| **Trigger** | A branch has more than 5 products at or below their minimum stock |

**Main steps**

1. A sale (UC1) pushes one more product below its minimum; the branch now has 6.
2. Within about 20 seconds Prometheus sees the value over the threshold and Alertmanager sends a
   Telegram message: *🔴 ALERT LowStockProducts*, with the branch, the metric, the value (6 products),
   the threshold (> 5) and a link to the response steps.
3. The admin opens Grafana (http://localhost:3001) and sees the branch in red under **Products below
   minimum stock** and the alert under **Alerts firing now**.
4. The admin follows the response steps: runs UC3 for that branch and orders the missing products.
5. When the purchase brings the branch back to 5 or fewer, Telegram receives *✅ RESOLVED*.

**Error and alternative paths**

- **E1 – Telegram not set up.** No message is sent; the alert is still visible in Grafana and in
  Alertmanager (http://localhost:9093).
- **E2 – The backend itself is down.** The business numbers stop updating, and the **BackendDown**
  alert fires instead after one minute, with its own response steps.
- **A1 – Stock moved instead of bought.** Another branch sends stock with **Transfer**; once the
  receiving branch accepts it, the alert resolves the same way.

**Result.** The shortage is seen within a minute and fixed with a purchase or transfer; the alert and
its resolution are both recorded in Telegram.

---

## Demo order

One continuous story, about 5 minutes of the 10-minute presentation:

| Step | What we show | Use case |
|---|---|---|
| 1 | Seller (`satici1`) tries to sell 999 units: refused with the stock message | UC1 E1 |
| 2 | Seller sells 1 × **Hamam mebeli 80 sm, ağ** for cash in Baş Ofis | UC1 |
| 3 | Phone receives the Telegram alert; Grafana shows 6 products below minimum | UC4 |
| 4 | Manager (`menecer`) opens **AI Sifariş**, presses **Tövsiyə al**, reads the reasons | UC3 |
| 5 | Admin enters the purchase for a product on the list; Telegram shows ✅ RESOLVED | UC3, UC4 |
| 6 | Seller returns the Hamam mebeli from step 2 using its receipt code | UC2 |

To start the demo again with fresh data: `docker compose down -v && docker compose up -d --build`
(this deletes the local database; the demo data is created again).
