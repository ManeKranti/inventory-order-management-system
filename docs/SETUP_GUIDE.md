# Setup Guide

This guide takes you from a new Windows computer to a running Inventory & Order Management System.

## 1. What you need

| Software | Version | Check with |
|---|---|---|
| JDK (Java Development Kit) | 21 | `java -version` in Command Prompt shows 21 |
| MySQL Server and MySQL Workbench | MySQL 8.0.16 or newer | Workbench connects to `localhost:3306` |
| Eclipse IDE for Enterprise Java and Web Developers | A recent version that supports Java 21 | Help > About Eclipse IDE |
| Internet connection | | The first Maven build downloads libraries. The pages load Bootstrap and Chart.js from a CDN. |

Maven does not need to be installed. The project contains the Maven wrapper (`mvnw.cmd`).

## 2. Database setup

Use MySQL Workbench with a connection that logs in as `root`.

1. **File > Open SQL Script**, choose `database/00_create_database_and_user.sql`, and click the lightning-bolt button (Execute). This creates the database `inventory_management_db` and the user `ims_user` with the development password configured in the SQL script. Run it once.
**Important:** The SQL script's configured password must match the value you set in the `DB_PASSWORD` environment variable. Change the development password before using the project outside your local environment.
**Important:** The SQL script configures a development password for `ims_user` when creating the account. The application does not automatically use this password. Set `DB_PASSWORD` to the password currently configured for `ims_user`. If you change the MySQL account password, update the environment variable accordingly. Do not share or commit real database credentials.
2. Open and run `database/01_schema.sql`. This creates the 9 tables with keys, constraints and
   indexes. It drops the tables first, so running it again deletes all data.
3. Open and run `database/02_sample_data.sql`. This loads 2 roles, 3 users, 6 categories,
   5 suppliers, 8 customers, 15 products, 6 orders and the stock history.
4. Check the result:

        USE inventory_management_db;
        SELECT COUNT(*) FROM products;   -- 15
        SELECT COUNT(*) FROM orders;     -- 6

Command Prompt alternative (from the project folder):

    mysql -u root -p < database\00_create_database_and_user.sql
    mysql -u root -p < database\01_schema.sql
    mysql -u root -p < database\02_sample_data.sql

Reset to the original demo data at any time by running `01_schema.sql` and `02_sample_data.sql`
again.

## 3. Import the project into Eclipse

1. Extract the project ZIP into a folder with no spaces in the path, for example
   `C:\projects\inventory-order-management`. The file `pom.xml` must be directly inside it.
2. Start Eclipse. Set the text encoding: **Window > Preferences > General > Workspace**, and
   set **Text file encoding** to **UTF-8**.
3. Check the Java version: **Window > Preferences > Java > Installed JREs**. A JDK 21 must be in
   the list and ticked.
4. **File > Import > Maven > Existing Maven Projects > Next**.
5. **Browse** to the folder that contains `pom.xml`. The `pom.xml` is ticked. Click **Finish**.
6. Wait until the progress bar at the bottom right finishes (Maven downloads libraries).
7. Right-click the project and choose **Maven > Update Project** (`Alt + F5`). Tick
   **Force Update of Snapshots/Releases** and click **OK**.
8. Right-click the project, choose **Properties > Java Compiler**, and check that the
   compliance level is **21**.

## 4. Check the settings

Open `src/main/resources/application.properties`. The defaults match the database scripts:

| Setting | Default | Environment variable that overrides it |
|---|---|---|
| Database address | jdbc:mysql://localhost:3306/inventory_management_db?useSSL=false&allowPublicKeyRetrieval=true | DB_URL |
| Database user | ims_user | DB_USERNAME |
| Database password | no default, you must set it | DB_PASSWORD |
| Web port | 8080 | SERVER_PORT |

Set DB_PASSWORD before you start the application or the tests (see "Set the database environment variables" in this guide's section 4 or in the final verification notes). Use the password you gave ims_user in database/00_create_database_and_user.sql.

If your MySQL is on another port or has other user names, change the values or set the
environment variables.

## 5. Run the application

**In Eclipse:** open `InventoryOrderManagementApplication.java`, right-click in the editor and
choose **Run As > Java Application**. Wait for `Started InventoryOrderManagementApplication` in
the Console.

**Without Eclipse:** double-click `run-app.bat`, or in Command Prompt in the project folder:

    mvnw.cmd spring-boot:run

**As a JAR file:**

    mvnw.cmd clean package -DskipTests
    java -jar target\<name-of-the-jar-file>.jar

(The exact JAR name is in the `target` folder.)

Open http://localhost:8080 in a browser.

## 6. Log in

| Role | Username | Password |
|---|---|---|
| ADMIN | admin | Admin@123 |
| STAFF | staff1 | Staff@123 |
| STAFF | staff2 | Staff@123 |

ADMIN lands on the admin dashboard, STAFF on the staff dashboard.

## 7. Run the automated tests

The tests use the real database and expect the original sample data.

1. Reset the database (`01_schema.sql`, then `02_sample_data.sql`).
2. Run all tests:
   - Eclipse: right-click the project, **Run As > Maven build...**, goals `clean test`, **Run**.
   - Or double-click `run-tests.bat`, or run `mvnw.cmd clean test`.
3. Expected result: `BUILD SUCCESS` and `Failures: 0, Errors: 0`.
4. Run `database/99_integrity_checks.sql`. Every query must return no rows.

## 8. Try the REST API

Use Postman or curl. The login is HTTP Basic.

    curl -u admin:Admin@123 http://localhost:8080/api/auth/me

See `docs/API_DOCUMENTATION.md` for every endpoint.

## 9. Troubleshooting

| Problem | Solution |
|---|---|
| `Communications link failure` or the application does not start | MySQL is not running. Press Win+R, type `services.msc`, and start **MySQL80**. |
| `Access denied for user 'ims_user'` | Run `00_create_database_and_user.sql` as `root`, or check the user name and password in `application.properties`. |
| `Unknown database 'inventory_management_db'` | Run `00_create_database_and_user.sql`. |
| `Port 8080 was already in use` | Stop the other program, or change `server.port`. |
| Red errors on `pom.xml` or `Unsupported class file major version` | Eclipse uses an older JDK. Fix the Installed JREs (step 3.3), then **Maven > Update Project**. |
| Libraries do not download | Check the internet connection, and run **Maven > Update Project** with Force Update ticked. |
| `Error resolving template [...]` | A template file is misnamed or in the wrong folder under `src/main/resources/templates`. Fix it and choose **Project > Clean**. |
| Pages have no styling and charts are empty | The computer is offline. Bootstrap and Chart.js load from a CDN. |
| Tests fail on counts (for example 15 products) | The database no longer has the original sample data. Reset it. |
| `401 Unauthorized` in Postman | Check the Authorization tab: Basic Auth with a valid user. |
