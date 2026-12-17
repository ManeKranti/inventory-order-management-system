# Inventory & Order Management System

A complete Java Full Stack web application that helps a business manage products, categories,
suppliers, customers, stock, orders and reports. It has a server-rendered web interface for
administrators and staff, and a REST API for other programs.

## Main features

- Login and logout with BCrypt password hashing, two roles (ADMIN and STAFF), and role-based
  access that is enforced on the server, not only in the pages
- Dashboards with summary cards, a sales chart, an orders-by-status chart, recent orders and
  low-stock products (ADMIN and STAFF see different data)
- Products, categories, suppliers and customers: add, edit, search, filter and safe delete
- Stock management: stock in, stock out, adjustment, low-stock alerts and a full inventory
  history. Stock can never become negative.
- Orders: several products per order, discount, stock check, status steps, and cancel with
  stock restoration. Everything runs in database transactions with row locks.
- Reports: daily and monthly sales, product-wise sales, available stock, low stock, order
  history and inventory transactions, with date filters, charts, CSV download and print
- User management for administrators: add, edit, enable, disable and reset password
- REST API with 41 endpoints, HTTP Basic login, validation and structured JSON errors
- About 250 automated tests (service tests, web tests with MockMvc and REST API tests)

## Technology

| Area | Technology |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 4.2.0 (Spring MVC, Spring Data JPA, Spring Security, Bean Validation) |
| Database | MySQL 8 (Hibernate as the JPA provider) |
| Web pages | Thymeleaf, Bootstrap 5, Bootstrap Icons, JavaScript, Chart.js |
| Build | Maven (with the Maven wrapper) |
| Tests | JUnit Jupiter, Spring Test (MockMvc), Spring Security Test |
| IDE | Eclipse IDE (Windows) |

## Roles

| Role | What the role can do |
|---|---|
| ADMIN | Everything: users, products, categories, suppliers, customers, stock, orders, reports |
| STAFF | View and search products and stock, see low stock, register customers, create orders, view order history, move orders forward, cancel pending orders |

## Quick start

1. Install JDK 21, MySQL 8.0.16 or newer, and Eclipse IDE for Enterprise Java.
2. Create the database: run `database/00_create_database_and_user.sql`, then
   `database/01_schema.sql`, then `database/02_sample_data.sql` in MySQL Workbench
   (use the MySQL `root` user).
   Set the environment variable DB_PASSWORD to the password of the MySQL user ims_user (see docs/SETUP_GUIDE.md).
3. Import the project: **File > Import > Maven > Existing Maven Projects**.
4. Run `InventoryOrderManagementApplication` (**Run As > Java Application**), or double-click
   `run-app.bat`.
5. Open http://localhost:8080 and log in.

The full guide is in `docs/SETUP_GUIDE.md`.

## Demo logins

| Role | Username | Password |
|---|---|---|
| ADMIN | admin | Admin@123 |
| STAFF | staff1 | Staff@123 |
| STAFF | staff2 | Staff@123 |

These are demo application login credentials. Change them before using the application in a real environment.

The application connects to MySQL using the `ims_user` account. Its password is not supplied by the application. Set the `DB_PASSWORD` environment variable to the actual password configured for `ims_user`. See `docs/SETUP_GUIDE.md` for database configuration instructions. Never commit real database credentials to the repository.

## Project structure

```
inventory-order-management
|-- database                 SQL scripts (database, tables, sample data, integrity checks)
|-- docs                     Documentation (setup, API, workflow, resume, interview questions)
|-- src/main/java/com/inventory/management
|   |-- controller           Web controllers (Thymeleaf pages)
|   |   `-- api              REST controllers
|   |-- dto                  Request and response objects
|   |-- entity               JPA entities and enums
|   |-- exception            Custom exceptions and error handlers
|   |-- repository           Spring Data JPA repositories
|   |-- security             Security configuration and login classes
|   `-- service              Business logic
|-- src/main/resources
|   |-- static               CSS and JavaScript
|   |-- templates            Thymeleaf pages
|   `-- application.properties
|-- src/test                 Automated tests
|-- run-app.bat              Starts the application
|-- run-tests.bat            Runs all tests
`-- pom.xml
```

## Documentation

- `docs/SETUP_GUIDE.md`: installation, database setup, Eclipse import, running, troubleshooting
- `docs/API_DOCUMENTATION.md`: every REST endpoint with examples
- `docs/WORKFLOW.md`: architecture, database design and the business workflows
- `docs/RESUME_DESCRIPTION.md`: a resume-ready project description
- `docs/INTERVIEW_QUESTIONS.md`: interview questions and answers based on this project

## Running the tests

The tests use the real MySQL database and expect the original sample data. Reset the database
(`01_schema.sql`, then `02_sample_data.sql`) and then run:

    mvnw.cmd clean test

or double-click `run-tests.bat`. After the tests, run `database/99_integrity_checks.sql`. Every
query in it must return no rows.

## Known limitations

- Charts and styles load Bootstrap and Chart.js from a CDN, so the pages need internet access.
- The REST API uses HTTP Basic login (send the password with every request). Use HTTPS in
  production. A token login (JWT) would be a possible upgrade.
- Order numbers count up to 999 per day in the format ORD-yyyyMMdd-NNN.
- There is no tax or GST calculation, and no email sending.
- Reports can be printed to PDF with the browser (Print > Save as PDF). There is no separate
  PDF export.
