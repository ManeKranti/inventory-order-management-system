# REST API Documentation

Inventory & Order Management System. 41 endpoints.

Base address on your computer: `http://localhost:8080`

All requests and answers use JSON.

## 1. Basics

### Login: HTTP Basic

Every request sends a username and password in the `Authorization` header. There is no token and no
session. Spring Security checks the password against the BCrypt hash in the database. A disabled user
cannot log in.

| Role | Username | Password (demo data) |
|---|---|---|
| ADMIN | admin | Admin@123 |
| STAFF | staff1 | Staff@123 |
| STAFF | staff2 | Staff@123 |

HTTP Basic sends the password with every call. Use HTTPS in production.

### Headers

| Name | Used for | Value |
|---|---|---|
| H1 | Every request | `Authorization: Basic <base64 of username:password>` (Postman builds it from the Authorization tab) |
| H2 | Requests with a JSON body (POST, PUT, PATCH) | H1 plus `Content-Type: application/json` (Postman adds it when you choose Body > raw > JSON) |

No CSRF token is needed for the API.

### Postman setup

1. Create a collection. Open its **Authorization** tab, choose **Basic Auth**, and enter `admin` and `Admin@123`.
2. In each request, keep **Authorization > Inherit auth from parent**.
3. For POST, PUT and PATCH: open **Body**, choose **raw**, change **Text** to **JSON**, and paste the JSON.
4. Click **Send**.
5. For STAFF tests, put the requests in a folder whose Authorization is Basic Auth `staff1` / `Staff@123`.

### Who may call what

| Area | ADMIN | STAFF |
|---|---|---|
| Products | read, create, change, delete | read |
| Categories | read, create, change, delete | read |
| Suppliers | everything | no access |
| Customers | read, register, update | read, register |
| Orders | everything | create, read, move forward, cancel PENDING orders |
| Stock | everything | low-stock list only |
| Reports | everything | no access |

An ADMIN can also cancel CONFIRMED orders.

## 2. Status codes and errors

| Status | Meaning |
|---|---|
| 200 OK | The request worked |
| 201 Created | Something new was created. The `Location` header holds its address. |
| 204 No Content | Deleted, nothing to return |
| 400 Bad Request | Validation failed, bad JSON, or a wrong parameter type (for example `/api/products/abc`) |
| 401 Unauthorized | No login, wrong password, unknown user or disabled user |
| 403 Forbidden | Logged in, but the role may not do this |
| 404 Not Found | The item does not exist |
| 409 Conflict | A value that must be unique already exists (SKU, category name, supplier email, customer phone or email) |
| 422 Unprocessable Entity | A business rule forbids it (not enough stock, wrong order step, category or supplier in use, wrong date range) |
| 500 Internal Server Error | Unexpected error. The details are only written to the server log. |

Errors have the shape of a "problem detail". The fields `title`, `status` and `detail` are always there.
`fieldErrors` appears when the problem belongs to certain fields. Answers from the security layer (401 and
403 for a missing login or role) also contain `type` and `instance`.

400 validation:

```json
{
    "title": "Bad Request",
    "status": 400,
    "detail": "Validation failed. See fieldErrors.",
    "fieldErrors": {
        "name": "Category name is required"
    }
}
```

401:

```json
{
    "type": "about:blank",
    "title": "Unauthorized",
    "status": 401,
    "detail": "Authentication is required. Send a valid username and password (HTTP Basic).",
    "instance": "/api/auth/me"
}
```

403 (the header `WWW-Authenticate` is only sent with 401):

```json
{
    "type": "about:blank",
    "title": "Forbidden",
    "status": 403,
    "detail": "You do not have permission to perform this action.",
    "instance": "/api/categories"
}
```

404:

```json
{
    "title": "Not Found",
    "status": 404,
    "detail": "Category not found with id 999999"
}
```

409 (customer and supplier duplicates also have `fieldErrors`, for example `{"phone": "..."}`):

```json
{
    "title": "Conflict",
    "status": 409,
    "detail": "Category \"Toys\" already exists"
}
```

422 (the title can read `Unprocessable Entity` or `Unprocessable Content`):

```json
{
    "title": "Unprocessable Entity",
    "status": 422,
    "detail": "Insufficient stock for \"LED Monitor 22 inch\": available 38, requested 999",
    "fieldErrors": {
        "quantity": "Insufficient stock for \"LED Monitor 22 inch\": available 38, requested 999"
    }
}
```

500:

```json
{
    "title": "Internal Server Error",
    "status": 500,
    "detail": "An unexpected error occurred."
}
```

### Paging

List endpoints that return a page accept `page` (starts at 0) and `size` (kept between 1 and 100, default 10).
They answer with this wrapper. `content` holds the items described for each endpoint.

```json
{
    "content": [],
    "page": 0,
    "size": 10,
    "totalElements": 15,
    "totalPages": 2,
    "first": true,
    "last": false
}
```

Dates in the query (`from`, `to`) use the format `yyyy-MM-dd`.

## 3. Response objects (examples use the demo data)

**CurrentUser**

```json
{ "id": 1, "username": "admin", "fullName": "System Administrator", "role": "ADMIN" }
```

**Category**

```json
{
    "id": 1,
    "name": "Electronics",
    "description": "Monitors, speakers, webcams and other electronic devices",
    "productCount": 3,
    "createdAt": "2026-12-09T11:06:42"
}
```

**Product**

```json
{
    "id": 1,
    "sku": "ELC-001",
    "name": "LED Monitor 22 inch",
    "description": "Full HD IPS LED monitor with HDMI port",
    "categoryId": 1,
    "categoryName": "Electronics",
    "supplierId": 1,
    "supplierName": "TechSource Distributors",
    "purchasePrice": 6800.00,
    "sellingPrice": 8499.00,
    "quantity": 38,
    "minStockLevel": 10,
    "lowStock": false,
    "active": true,
    "createdAt": "2026-12-09T11:06:42",
    "updatedAt": "2026-12-09T11:06:42"
}
```

**ProductHistoryRow** (one stock change of a product)

```json
{
    "id": 34,
    "transactionType": "ORDER_CANCEL",
    "quantityChange": 3,
    "quantityBefore": 16,
    "quantityAfter": 19,
    "reason": "Stock restored: ORD-20261201-002 cancelled",
    "performedByName": "Rahul Sharma",
    "orderNumber": "ORD-20261201-002",
    "createdAt": "2026-12-01T16:00:00"
}
```

**DeleteResult**

```json
{ "permanentlyDeleted": false, "message": "The product has stock or order history, so it was hidden and kept in the records." }
```

**Supplier**

```json
{
    "id": 1,
    "name": "TechSource Distributors",
    "contactPerson": "Suresh Iyer",
    "email": "sales@techsource.example.com",
    "phone": "9822000001",
    "address": "Plot 14, Hinjewadi Phase 1",
    "city": "Pune",
    "productCount": 4,
    "createdAt": "2026-12-09T11:06:42"
}
```

**SupplierProduct**

```json
{ "id": 1, "sku": "ELC-001", "name": "LED Monitor 22 inch", "quantity": 38, "minStockLevel": 10, "lowStock": false }
```

**Customer**

```json
{
    "id": 1,
    "name": "Amit Verma",
    "email": "amit.verma@example.com",
    "phone": "9876500011",
    "address": "12 MG Road",
    "city": "Pune",
    "createdAt": "2026-12-09T11:06:42"
}
```

**CustomerOrderHistory**

```json
{
    "orders": [
        {
            "id": 1,
            "orderNumber": "ORD-20261118-001",
            "orderDate": "2026-11-18T11:20:00",
            "status": "DELIVERED",
            "totalAmount": 18195.00,
            "createdByName": "Rahul Sharma"
        }
    ],
    "totalOrders": 1,
    "totalSpent": 18195.00
}
```

`totalSpent` does not count cancelled orders.

**StockSummary**

```json
{ "activeProducts": 15, "lowStockProducts": 2, "outOfStockProducts": 0, "totalUnits": 1228 }
```

**LowStockProduct**

```json
{
    "id": 12,
    "sku": "OFF-003",
    "name": "Stapler Heavy Duty",
    "categoryName": "Office Stationery",
    "supplierName": "Office Mart Suppliers",
    "quantity": 5,
    "minStockLevel": 10,
    "shortfall": 5
}
```

**StockTransaction**

```json
{
    "id": 36,
    "productId": 1,
    "productSku": "ELC-001",
    "productName": "LED Monitor 22 inch",
    "productActive": true,
    "transactionType": "STOCK_IN",
    "quantityChange": 12,
    "quantityBefore": 38,
    "quantityAfter": 50,
    "reason": "Purchase",
    "performedByName": "System Administrator",
    "orderNumber": null,
    "createdAt": "2026-12-09T22:00:00"
}
```

`transactionType` is one of `STOCK_IN`, `STOCK_OUT`, `ADJUSTMENT`, `ORDER_SALE`, `ORDER_CANCEL`.

**OrderSummary**

```json
{
    "id": 6,
    "orderNumber": "ORD-20261201-002",
    "orderDate": "2026-12-01T14:45:00",
    "customerId": 6,
    "customerName": "Neha Joshi",
    "status": "CANCELLED",
    "totalAmount": 5244.00,
    "createdByName": "Rahul Sharma"
}
```

`status` is one of `PENDING`, `CONFIRMED`, `SHIPPED`, `DELIVERED`, `CANCELLED`.

**OrderDetail**

```json
{
    "id": 1,
    "orderNumber": "ORD-20261118-001",
    "orderDate": "2026-11-18T11:20:00",
    "status": "DELIVERED",
    "customerId": 1,
    "customerName": "Amit Verma",
    "customerPhone": "9876500011",
    "createdByName": "Rahul Sharma",
    "subtotal": 18195.00,
    "discountAmount": 0.00,
    "totalAmount": 18195.00,
    "notes": null,
    "items": [
        {
            "id": 1,
            "productId": 1,
            "productSku": "ELC-001",
            "productName": "LED Monitor 22 inch",
            "productActive": true,
            "quantity": 2,
            "unitPrice": 8499.00,
            "lineTotal": 16998.00
        }
    ],
    "nextStatuses": [],
    "canCancel": false,
    "updatedAt": "2026-12-09T11:06:42"
}
```

`nextStatuses` holds the one status the order may move to next (empty when it is final). `canCancel` tells
whether the logged-in user may cancel the order.

## 4. Authentication

### 4.1 Who am I

- **Method and URL:** `GET /api/auth/me`
- **Who:** any logged-in user. **Headers:** H1. **Body:** none.
- **Success:** 200 with a CurrentUser object (never a password).
- **Errors:** 401.
- **Postman:** GET the URL, Basic Auth `admin` / `Admin@123`, click Send.

## 5. Categories

### 5.1 List categories

- `GET /api/categories`. **Who:** ADMIN, STAFF. **Headers:** H1.
- **Success:** 200 with an array of Category objects sorted by name.
- **Errors:** 401.
- **Postman:** GET, Send.

### 5.2 Get one category

- `GET /api/categories/{id}`. **Who:** ADMIN, STAFF. **Headers:** H1.
- **Success:** 200 with a Category object. **Errors:** 400 (id not a number), 401, 404.

### 5.3 Create category

- `POST /api/categories`. **Who:** ADMIN. **Headers:** H2.
- **Request:**

```json
{ "name": "Toys", "description": "Toys and games" }
```

  `name` is required (at most 100 characters). `description` is optional (at most 255).
- **Success:** 201 with a Category object and a `Location` header.
- **Errors:** 400 (`fieldErrors.name`), 401, 403, 409 (`Category "Toys" already exists`; the check ignores upper and lower case).

### 5.4 Update category

- `PUT /api/categories/{id}`. **Who:** ADMIN. **Headers:** H2. **Request:** same fields as 5.3.
- **Success:** 200 with the changed Category. **Errors:** 400, 401, 403, 404, 409.

### 5.5 Delete category

- `DELETE /api/categories/{id}`. **Who:** ADMIN. **Headers:** H1. **Body:** none.
- **Success:** 204 with an empty body.
- **Errors:** 401, 403, 404, 422 (`Category "Electronics" cannot be deleted because products still use it.`).

## 6. Products

### 6.1 List and search products

- `GET /api/products?keyword=&categoryId=&page=&size=`. **Who:** ADMIN, STAFF. **Headers:** H1.
- `keyword` matches the name or the SKU. Only active products are returned, sorted by name.
- **Success:** 200 with the paging wrapper. `content` holds Product objects.
- **Postman example:** `GET http://localhost:8080/api/products?keyword=mouse` gives 1 product (`CMP-001`).

### 6.2 Get one product

- `GET /api/products/{id}`. **Who:** ADMIN, STAFF. **Headers:** H1.
- **Success:** 200 with a Product. **Errors:** 400, 401, 404 (`Product not found with id 999999`). A deleted (hidden) product also gives 404.

### 6.3 Product stock history

- `GET /api/products/{id}/history?limit=10`. **Who:** ADMIN, STAFF. **Headers:** H1.
- **Success:** 200 with an array of ProductHistoryRow objects, newest first (`limit` is kept between 1 and 100).
- **Errors:** 401, 404.

### 6.4 Create product

- `POST /api/products`. **Who:** ADMIN. **Headers:** H2.
- **Request:**

```json
{
    "sku": "api-001",
    "name": "Postman Test Product",
    "description": "Created from Postman",
    "categoryId": 1,
    "supplierId": 1,
    "purchasePrice": 100.00,
    "sellingPrice": 150.00,
    "quantity": 5,
    "minStockLevel": 2
}
```

  Required: `sku` (at most 50 characters: letters, digits, dot, hyphen, underscore), `name` (at most 150),
  `categoryId`, `purchasePrice`, `sellingPrice` (not negative, 2 decimals), `quantity` (0 to 1,000,000, the opening
  stock), `minStockLevel` (0 to 1,000,000). Optional: `description` (at most 500), `supplierId`.
- **Result:** the SKU is saved in capital letters. If `quantity` is above 0, a `STOCK_IN` history row "Opening stock" is written.
- **Success:** 201 with a Product and a `Location` header.
- **Errors:** 400 (`fieldErrors`), 401, 403, 404 (category or supplier not found), 409 (`SKU "API-001" already exists`).

### 6.5 Update product

- `PUT /api/products/{id}`. **Who:** ADMIN. **Headers:** H2. **Request:** same fields as 6.4.
- The `quantity` in the body is **ignored**. Stock only changes through the stock endpoints.
- **Success:** 200 with the changed Product. **Errors:** 400, 401, 403, 404, 409.

### 6.6 Delete product

- `DELETE /api/products/{id}`. **Who:** ADMIN. **Headers:** H1.
- A product with stock history or order history is only hidden. Otherwise it is erased.
- **Success:** 200 with a DeleteResult (`permanentlyDeleted` is `true` or `false`).
- **Errors:** 401, 403, 404.

## 7. Suppliers (ADMIN only)

### 7.1 List and search suppliers

- `GET /api/suppliers?keyword=&page=&size=`. **Headers:** H1. `keyword` matches name, contact person, email, phone or city.
- **Success:** 200, paging wrapper with Supplier objects sorted by name. **Errors:** 401, 403.

### 7.2 Get one supplier

- `GET /api/suppliers/{id}`. **Headers:** H1. **Success:** 200 with a Supplier. **Errors:** 401, 403, 404.

### 7.3 Products of a supplier

- `GET /api/suppliers/{id}/products`. **Headers:** H1.
- **Success:** 200 with an array of SupplierProduct objects (active products, sorted by name). **Errors:** 401, 403, 404.

### 7.4 Create supplier

- `POST /api/suppliers`. **Headers:** H2.
- **Request:**

```json
{
    "name": "Postman Supplier",
    "contactPerson": "Ravi Kumar",
    "phone": "98220 00090",
    "email": "postman@supplier.example.com",
    "address": "Main Road",
    "city": "Pune"
}
```

  Required: `name` (at most 150), `phone`. Optional: `contactPerson` (at most 100), `email` (valid address, at most 100),
  `address` (at most 255), `city` (at most 80). Spaces, hyphens and brackets are removed from the phone; then it must have 10
  to 13 digits with an optional `+` at the start.
- **Success:** 201 with a Supplier (`"phone": "9822000090"`) and a `Location` header.
- **Errors:** 400 (`fieldErrors`), 401, 403, 409 (`fieldErrors.email`).

### 7.5 Update supplier

- `PUT /api/suppliers/{id}`. **Headers:** H2. **Request:** same fields as 7.4.
- **Success:** 200. **Errors:** 400, 401, 403, 404, 409.

### 7.6 Delete supplier

- `DELETE /api/suppliers/{id}`. **Headers:** H1.
- **Success:** 204. **Errors:** 401, 403, 404, 422 (active products still use the supplier). Hidden products only lose the link.

## 8. Customers

### 8.1 List and search customers

- `GET /api/customers?keyword=&page=&size=`. **Who:** ADMIN, STAFF. **Headers:** H1.
- `keyword` matches name, phone, email or city.
- **Success:** 200, paging wrapper with Customer objects sorted by name.

### 8.2 Get one customer

- `GET /api/customers/{id}`. **Who:** ADMIN, STAFF. **Headers:** H1. **Success:** 200 with a Customer. **Errors:** 401, 404.

### 8.3 Customer order history

- `GET /api/customers/{id}/orders`. **Who:** ADMIN, STAFF. **Headers:** H1.
- **Success:** 200 with a CustomerOrderHistory object. **Errors:** 401, 404.

### 8.4 Register customer

- `POST /api/customers`. **Who:** ADMIN, STAFF. **Headers:** H2.
- **Request:**

```json
{
    "name": "Postman Customer",
    "phone": "98765 43288",
    "email": "",
    "address": "Park Road",
    "city": "Pune"
}
```

  Required: `name` (at most 100), `phone`. Optional: `email`, `address` (at most 255), `city` (at most 80). A blank email is saved as `null`.
- **Success:** 201 with a Customer (`"phone": "9876543288"`, `"email": null`) and a `Location` header.
- **Errors:** 400 (`fieldErrors`), 401, 409 (`fieldErrors.phone` or `fieldErrors.email`).

### 8.5 Update customer

- `PUT /api/customers/{id}`. **Who:** ADMIN only. **Headers:** H2. **Request:** same fields as 8.4.
- **Success:** 200. **Errors:** 400, 401, 403 (STAFF), 404, 409.

## 9. Stock

### 9.1 Stock summary

- `GET /api/stock/summary`. **Who:** ADMIN. **Headers:** H1. **Success:** 200 with a StockSummary. **Errors:** 401, 403.

### 9.2 Low-stock list

- `GET /api/stock/low`. **Who:** ADMIN, STAFF. **Headers:** H1.
- **Success:** 200 with an array of LowStockProduct objects, lowest stock first.

### 9.3 Stock history

- `GET /api/stock/history?keyword=&type=&from=&to=&page=&size=`. **Who:** ADMIN. **Headers:** H1.
- `keyword` matches the product name or SKU. `type` is one of the five transaction types. The last day (`to`) is included.
- **Success:** 200, paging wrapper with StockTransaction objects, newest first.
- **Errors:** 400 (unknown `type` or bad date), 401, 403.

### 9.4 Stock in

- `POST /api/stock/in`. **Who:** ADMIN. **Headers:** H2.
- **Request:**

```json
{ "productId": 1, "quantity": 12, "reason": "Purchase" }
```

  Required: `productId`, `quantity` (1 to 1,000,000). Optional: `reason` (at most 255).
- **Success:** 201 with a StockTransaction.
- **Errors:** 400 (`fieldErrors.productId`, `fieldErrors.quantity`), 401, 403, 404 (product not found or hidden), 422 (a product cannot hold more than 10,000,000 units).

### 9.5 Stock out

- `POST /api/stock/out`. **Who:** ADMIN. **Headers:** H2. **Request:** same fields as 9.4, but `reason` is **required**.
- **Success:** 201 with a StockTransaction (`quantityChange` is negative).
- **Errors:** 400, 401, 403, 404, 422 (`fieldErrors.reason`: `Please enter a reason for removing stock`; `fieldErrors.quantity`: insufficient stock). Stock never becomes negative.

### 9.6 Stock adjustment

- `POST /api/stock/adjust`. **Who:** ADMIN. **Headers:** H2.
- **Request:**

```json
{ "productId": 1, "newQuantity": 30, "reason": "Physical count" }
```

  Required: `productId`, `newQuantity` (0 to 10,000,000), `reason` (at most 255). `newQuantity` is the counted quantity.
- **Success:** 201 with a StockTransaction (type `ADJUSTMENT`). The change is the new quantity minus the current quantity.
- **Errors:** 400, 401, 403, 404, 422 (`fieldErrors.newQuantity`: the new quantity equals the current quantity).

## 10. Orders (ADMIN and STAFF)

### 10.1 List and search orders

- `GET /api/orders?keyword=&status=&from=&to=&page=&size=`. **Headers:** H1.
- `keyword` matches the order number, the customer name or the customer phone.
- **Success:** 200, paging wrapper with OrderSummary objects, newest first. **Errors:** 400 (unknown status or bad date), 401.

### 10.2 Get one order

- `GET /api/orders/{id}`. **Headers:** H1. **Success:** 200 with an OrderDetail. **Errors:** 401, 404 (`Order not found with id 999999`).

### 10.3 Create order

- `POST /api/orders`. **Headers:** H2.
- **Request:**

```json
{
    "customerId": 1,
    "discountAmount": 195,
    "notes": "Created from Postman",
    "items": [
        { "productId": 1, "quantity": 2 },
        { "productId": 4, "quantity": 3 }
    ]
}
```

  Required: `customerId`, `items` (1 to 50 lines; each line needs `productId` and `quantity` from 1 to 10,000).
  Optional: `discountAmount` (not negative, default 0), `notes` (at most 255).
- **Result:** the status is `PENDING`. The unit price is the product's selling price now. Lines with the same product are merged. The stock is reduced and an `ORDER_SALE` history row is written for each product.
  `subtotal` is the sum of the line totals, and `totalAmount` is `subtotal - discountAmount`.
- **Success:** 201 with an OrderDetail and a `Location` header.
- **Errors:** 400 (`fieldErrors`, for example `customerId`, `items`, `items[0].productId`), 401, 404 (customer or product not found, or product hidden),
  422 (not enough stock; or `fieldErrors.discountAmount`: `The discount must be between 0 and the order subtotal (N)`). Nothing is saved when an error happens.

### 10.4 Move an order one step forward

- `PATCH /api/orders/{id}/status`. **Headers:** H2.
- **Request:**

```json
{ "status": "CONFIRMED" }
```

  The steps are `PENDING` to `CONFIRMED` to `SHIPPED` to `DELIVERED`, one step at a time.
- **Success:** 200 with an OrderDetail.
- **Errors:** 400 (`fieldErrors.status` when missing, or an unknown status value), 401, 404,
  422 (`An order that is CONFIRMED cannot be changed to DELIVERED`, or `Use the Cancel action to cancel an order` when you send `CANCELLED`).

### 10.5 Cancel order

- `POST /api/orders/{id}/cancel`. **Headers:** H1. **Body:** none.
- STAFF can cancel `PENDING` orders. ADMIN can cancel `PENDING` and `CONFIRMED` orders.
- **Result:** every product is put back into stock and an `ORDER_CANCEL` history row is written. Hidden products also get their stock back.
- **Success:** 200 with an OrderDetail (`"status": "CANCELLED"`).
- **Errors:** 401, 404,
  422 (`Only an administrator can cancel a confirmed order`, or `An order that is DELIVERED cannot be cancelled`).

## 11. Reports (ADMIN only)

A wrong date range gives 422 with `fieldErrors.from` or `fieldErrors.to`. A wrong year gives 422 with `fieldErrors.year`.
Cancelled orders are not counted as sales.

### 11.1 Daily sales

- `GET /api/reports/sales/daily?from=&to=`. **Headers:** H1.
- Default: the 30 days up to today. At most 366 days. Days without sales are included with zeros.
- **Success:** 200

```json
{
    "periodType": "DAILY",
    "from": "2026-11-01",
    "to": "2026-12-31",
    "rows": [
        { "label": "18 Nov 2026", "orderCount": 1, "subtotal": 18195.00, "discount": 0.00, "total": 18195.00 }
    ],
    "totalOrders": 5,
    "totalSubtotal": 71196.00,
    "totalDiscount": 1800.00,
    "totalSales": 69396.00
}
```

  (`rows` has one entry for every day; one is shown.)
- **Postman example:** `GET http://localhost:8080/api/reports/sales/daily?from=2026-11-01&to=2026-12-31` gives 61 rows.

### 11.2 Monthly sales

- `GET /api/reports/sales/monthly?year=2026`. **Headers:** H1. Default: the current year (2000 to 2100 is accepted).
- **Success:** 200, the same shape as 11.1 with `"periodType": "MONTHLY"` and exactly 12 rows labelled `January 2026` to `December 2026`.

### 11.3 Product-wise sales

- `GET /api/reports/sales/products?from=&to=`. **Headers:** H1. Default: the 30 days up to today. At most 1,096 days.
- **Success:** 200

```json
{
    "from": "2026-11-01",
    "to": "2026-12-31",
    "rows": [
        {
            "productId": 13,
            "sku": "FUR-001",
            "name": "Ergonomic Office Chair",
            "categoryName": "Furniture",
            "quantitySold": 4,
            "orderCount": 1,
            "revenue": 23996.00
        }
    ],
    "totalQuantity": 54,
    "totalRevenue": 71196.00
}
```

  (`rows` is sorted by revenue, best first.)

### 11.4 Available stock

- `GET /api/reports/stock?categoryId=`. **Headers:** H1. `categoryId` is optional.
- **Success:** 200

```json
{
    "rows": [
        {
            "productId": 1,
            "sku": "ELC-001",
            "name": "LED Monitor 22 inch",
            "categoryName": "Electronics",
            "supplierName": "TechSource Distributors",
            "quantity": 38,
            "minStockLevel": 10,
            "purchasePrice": 6800.00,
            "sellingPrice": 8499.00,
            "stockValue": 258400.00,
            "retailValue": 322962.00,
            "shortfall": 0,
            "reorderCost": 0.00,
            "status": "OK"
        }
    ],
    "totalProducts": 15,
    "totalUnits": 1228,
    "totalCostValue": 850280.00,
    "totalRetailValue": 1206472.00,
    "lowStockCount": 2,
    "outOfStockCount": 0,
    "totalReorderCost": 660.00,
    "categoryNames": ["Computer Accessories", "Electronics"],
    "categoryValues": [221190.00, 369900.00]
}
```

  (Shortened: the real answer has all rows and all categories.) `status` is `OK`, `LOW` or `OUT`.
  `stockValue` is the quantity times the purchase price, `retailValue` is the quantity times the selling price.

### 11.5 Low stock

- `GET /api/reports/stock/low`. **Headers:** H1.
- **Success:** 200, the same shape as 11.4, but `rows` only holds products at or below their minimum level (lowest stock first),
  and `categoryNames` and `categoryValues` are empty. `shortfall` and `reorderCost` show what is missing and what it costs.

### 11.6 Order history

- `GET /api/reports/orders?from=&to=&status=&page=&size=`. **Headers:** H1. All filters are optional.
- **Success:** 200

```json
{
    "from": null,
    "to": null,
    "status": null,
    "statusRows": [
        { "status": "PENDING", "count": 1, "total": 7871.00 }
    ],
    "totalOrders": 6,
    "countedOrders": 5,
    "cancelledOrders": 1,
    "subtotal": 71196.00,
    "discount": 1800.00,
    "netSales": 69396.00,
    "orders": {
        "content": [],
        "page": 0,
        "size": 10,
        "totalElements": 6,
        "totalPages": 1,
        "first": true,
        "last": true
    }
}
```

  (Shortened.) `orders.content` holds OrderSummary objects. `subtotal`, `discount` and `netSales` do not include cancelled orders.

### 11.7 Inventory transactions

- `GET /api/reports/inventory?keyword=&type=&from=&to=&page=&size=`. **Headers:** H1. All filters are optional.
- **Success:** 200

```json
{
    "keyword": null,
    "type": null,
    "from": null,
    "to": null,
    "typeRows": [
        { "type": "STOCK_IN", "count": 16, "units": 1290 }
    ],
    "totalRecords": 34,
    "transactions": {
        "content": [],
        "page": 0,
        "size": 10,
        "totalElements": 34,
        "totalPages": 4,
        "first": true,
        "last": false
    }
}
```

  (Shortened.) `typeRows` has one entry per type; `units` is positive when stock was added and negative when it was removed.
  `transactions.content` holds StockTransaction objects.

## 12. Suggested Postman testing order

1. `GET /api/auth/me` with admin, then with staff1.
2. Categories: list, get, create, update, delete.
3. Products: list, get, history, create, update, delete.
4. Suppliers: list, get, products, create, update, delete.
5. Customers: list, get, orders, register (as STAFF), update (as ADMIN).
6. Stock: summary, low, history, in, out, adjust (adjust back to 38 for `ELC-001`).
7. Orders: list, get, create (as STAFF), step the status, cancel.
8. Reports: all seven.
9. Permission checks: with `staff1`, call an ADMIN-only endpoint. Expect 403.
10. Call any endpoint without login. Expect 401.

After testing, reset the database with `database/01_schema.sql` and `database/02_sample_data.sql`.