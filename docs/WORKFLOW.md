# Workflow Documentation

How the Inventory & Order Management System is built and how its main processes work.

## 1. Architecture

```
  Browser (Thymeleaf pages)             Postman or other programs
           |                                       |
   Web controllers                         REST controllers
   (controller package)                    (controller.api package)
            \                                     /
             +--------------- Services ----------+
               (business rules, transactions, @PreAuthorize)
                               |
                  Repositories (Spring Data JPA, Hibernate)
                               |
                         MySQL database
```

| Layer | Package | Job |
|---|---|---|
| Controller | `controller`, `controller.api` | Receives the request, checks the input, calls a service, chooses the page or the JSON answer. No business logic. |
| Service | `service` | Business rules, transactions, calculations, role checks (`@PreAuthorize`) |
| Repository | `repository` | Database access: derived queries and JPQL queries |
| Entity | `entity` | Classes that map to tables (`@Entity`), plus the enums `OrderStatus` and `TransactionType` |
| DTO | `dto` | Request and response objects. Entities never reach the pages or the API. |
| Security | `security` | Two security filter chains, the login user classes, JSON 401 and 403 handlers |
| Exception | `exception` | Own exceptions and the error handlers |

The web pages and the REST API call the **same services**, so the rules are identical in both.

### Technology

Java 21, Spring Boot 4.2.0 (Spring MVC, Spring Data JPA, Spring Security, Bean Validation), Hibernate, MySQL 8,
Thymeleaf, Bootstrap 5, Chart.js, Maven.

### One request, step by step (create an order from the web)

1. The browser sends `POST /orders` with the form and the CSRF token.
2. Spring Security checks the login and the role. CSRF protection checks the token.
3. `OrderController.create` binds the form to `OrderRequest` and runs `@Valid`.
4. If the input is valid, it calls `OrderService.create` (one database transaction).
5. The service locks the products, checks the stock, calculates the totals, saves the order and updates the stock.
6. The controller redirects to the order page with a success message (Post/Redirect/Get).

## 2. Roles

| Role | Can do |
|---|---|
| ADMIN | Everything: dashboard with sales data, users, products, categories, suppliers, customers (including edit), stock operations and history, orders (including cancelling confirmed orders), reports |
| STAFF | Staff dashboard (no sales totals or charts), view and search products, see low stock, register customers and view them, create orders, view order history, move orders forward, cancel PENDING orders |

The rules exist in two places: URL rules in `SecurityConfig`, and `@PreAuthorize` on the service methods
(a second lock). The sidebar only hides links for looks. The server enforces the real rules.

## 3. Login and authentication

**Web pages**

1. `/login` shows the login form. The form posts to `/login` with a CSRF token.
2. Spring Security calls `CustomUserDetailsService`, which loads the user by username.
3. The typed password is compared with the BCrypt hash. A disabled user is refused.
4. A new session is created (session fixation protection). The cookie is `HttpOnly` and `SameSite=Lax`. The session ends after 30 minutes without activity.
5. After login, `/dashboard` sends ADMIN to `/admin/dashboard` and STAFF to `/staff/dashboard`.
6. Logout is a POST request that ends the session and deletes the cookie.
7. A user without the right role sees the "Access Denied" page.

**REST API** (`/api/**`, a separate security chain)

1. The client sends `Authorization: Basic ...` with every request.
2. The same `CustomUserDetailsService` and BCrypt check are used. There is no session and no CSRF token.
3. A missing or wrong login gives a JSON 401. A wrong role gives a JSON 403.

## 4. Product and category management

- **Categories** (ADMIN): add, edit, delete. The name is unique (ignoring upper and lower case). A category that any product still uses (even a hidden one) cannot be deleted.
  "Category-wise products" is the category filter on the product list.
- **Products:** ADMIN adds, edits and deletes. ADMIN and STAFF view and search (name or SKU, category filter, pages).
  - The SKU is unique and saved in capital letters.
  - **Add:** the quantity is the opening stock, and the service writes a `STOCK_IN` history row "Opening stock".
  - **Edit:** the quantity cannot be changed here.
  - **Delete (safe):** a product with stock history or order history is only hidden (`active = 0`), so old orders and reports stay correct. A product without history is erased.
  - A product has a minimum stock level. At or below it, the product is "low stock".

## 5. Supplier and customer management

- **Suppliers** (ADMIN): add, edit, search, view details with the products they supply. A supplier with active products cannot be deleted. Hidden products only lose the link.
- **Customers:** ADMIN and STAFF register and view. Only ADMIN edits. Customers are never deleted.
  The details page shows the order history, the number of orders and the total spent (cancelled orders not counted).
- **Phone and email:** spaces, hyphens and brackets are removed from phones; they must have 10 to 13 digits. A blank email is saved as `null`.
  Customer phone and email, and supplier email, must be unique.

## 6. Stock management (ADMIN)

Every stock change goes through one method, `StockService.applyChange`:

1. The product row is locked (`SELECT ... FOR UPDATE`).
2. `before` is the current quantity. `after = before + change`.
3. If `after` is below 0, the action is refused (`InsufficientStockException`). Stock never becomes negative.
4. The new quantity is saved.
5. A row is written to `inventory_transactions` with the type, change, before, after, reason, user and (for orders) the order.

| Action | Rule |
|---|---|
| Stock in | Adds units. The reason is optional. |
| Stock out | Removes units for damage, loss or internal use. A reason is required. Not for sales. |
| Adjustment | You enter the counted quantity. The system works out the difference. A reason is required. The same quantity is refused. |

The database also has `CHECK (quantity >= 0)` as a last line of defence.

**Low-stock alerts:** the Low Stock page (ADMIN and STAFF) lists active products at or below their minimum level, with the shortfall.

## 7. Order creation and cancellation

### Create (`OrderService.create`, one transaction)

1. Lines of the same product are merged. Products are sorted by id so they are always locked in the same order (this prevents deadlocks).
2. Every product is locked, and the stock of **all** products is checked **before** anything changes. If one product is short, nothing is saved.
3. The order is built. Each line copies the product's selling price now, so later price changes do not change old orders.
4. The discount (a fixed amount) must be between 0 and the subtotal. `total = subtotal - discount`.
5. The order number is `ORD-yyyyMMdd-NNN`, counting up each day. The status is `PENDING`.
6. The order is saved, then the stock of each product is reduced and an `ORDER_SALE` history row is written.

### Status steps

`PENDING` to `CONFIRMED` to `SHIPPED` to `DELIVERED`, one step at a time. ADMIN and STAFF can both move an order forward.
`DELIVERED` and `CANCELLED` are final.

### Cancel (`OrderService.cancel`, one transaction)

1. The order row is locked, so two people cannot cancel the same order twice.
2. STAFF may cancel `PENDING` orders. ADMIN may cancel `PENDING` and `CONFIRMED` orders. Shipped and delivered orders cannot be cancelled.
3. Every product is locked (hidden products included) and its stock is restored, with an `ORDER_CANCEL` history row.
4. The status becomes `CANCELLED`.

## 8. Inventory transaction flow

| Type | Written when | Sign of `quantity_change` |
|---|---|---|
| `STOCK_IN` | A product is created with stock (opening stock), or stock in | + |
| `STOCK_OUT` | Stock out | - |
| `ADJUSTMENT` | Adjustment to a counted quantity | + or - |
| `ORDER_SALE` | An order is created | - |
| `ORDER_CANCEL` | An order is cancelled | + |

For each product the history is a chain: each row starts with the quantity where the row before ended, the first row starts at 0,
and the last `quantity_after` equals the product's quantity. The sum of all changes also equals the quantity. The file
`database/99_integrity_checks.sql` checks this.

## 9. Reports and dashboard

**Dashboard** (`DashboardService`)

- ADMIN: counts of products, categories, suppliers, customers and orders; total sales; pending orders; low-stock and out-of-stock counts;
  a sales chart for the last 30 days; an orders-by-status chart; the 5 newest orders; the low-stock products.
- STAFF: products, customers, orders, pending orders, low-stock count, recent orders and low-stock products. No sales totals and no charts.
  The service for ADMIN data is locked to ADMIN, so a STAFF user cannot get it even through code.

**Reports** (`ReportService`, ADMIN only; pages, CSV downloads and REST endpoints)

| Report | Content |
|---|---|
| Daily sales | One row per day (zeros included), a chart |
| Monthly sales | The 12 months of a year, a chart |
| Product-wise sales | Quantity and revenue per product, a top-10 chart |
| Available stock | Every active product with stock value at cost and at selling price, a category chart |
| Low stock | Products to reorder, shortfall and estimated reorder cost |
| Order history | Filters by date and status, totals, a count per status |
| Inventory transactions | Filters, a summary per type |

"Sales" means every order except `CANCELLED`. Wrong date ranges show a message (pages) or answer 422 (API).
CSV files start with a byte-order mark for Excel, and text cells that start with `=`, `+`, `-` or `@` get an apostrophe to prevent formula injection.
The Print button hides the menu and buttons, so a report prints cleanly (or saves as PDF).

## 10. Database relationships

Nine tables in the database `inventory_management_db`:

| Table | Main columns | Links |
|---|---|---|
| `roles` | name (ADMIN, STAFF) | |
| `users` | username, email, BCrypt password, enabled | `role_id` to `roles` (RESTRICT) |
| `categories` | name (unique) | |
| `suppliers` | name, phone, email (unique) | |
| `customers` | name, phone (unique), email (unique) | |
| `products` | sku (unique), prices, quantity, min_stock_level, active | `category_id` to `categories` (RESTRICT), `supplier_id` to `suppliers` (optional, RESTRICT) |
| `orders` | order_number (unique), status, subtotal, discount_amount, total_amount | `customer_id` to `customers` (RESTRICT), `created_by` to `users` (RESTRICT) |
| `order_items` | quantity, unit_price, line_total, unique (order_id, product_id) | `order_id` to `orders` (CASCADE), `product_id` to `products` (RESTRICT) |
| `inventory_transactions` | transaction_type, quantity_change, quantity_before, quantity_after, reason | `product_id` to `products` (RESTRICT), `order_id` to `orders` (SET NULL), `performed_by` to `users` (RESTRICT) |

- One role has many users. One category and one supplier have many products.
- One customer has many orders. One order has many lines (`order_items`). One product appears in many lines.
- One product has many inventory transactions. Transactions for sales and cancellations point to their order.
- Money uses `DECIMAL(12,2)`. `CHECK` constraints keep prices and quantities from being negative and limit the status and transaction type values.
- The tables are created by SQL scripts (`database/01_schema.sql`). Hibernate does not change the schema (`ddl-auto=none`).

## 11. Error handling and validation

- Input is checked with Bean Validation annotations on the request DTOs (required fields, lengths, email and phone formats, positive quantities).
- Own exceptions: `ResourceNotFoundException`, `DuplicateResourceException`, `BusinessRuleException`, `InsufficientStockException`.
- **Web pages:** the controller shows messages next to the form fields, or flash messages after a redirect. A missing item shows the "Not Found" page.
- **REST API:** `ApiExceptionHandler` answers with JSON: 400, 404, 409, 422 and 500 (see `API_DOCUMENTATION.md`).

## 12. Testing

About 250 automated tests: service tests (business rules against the sample data), web tests with MockMvc (pages, roles, CSRF, validation),
and REST API tests (status codes and JSON). Every test runs in a transaction that is rolled back, so the sample data stays the same.
After manual testing, reset the database with `01_schema.sql` and `02_sample_data.sql`.