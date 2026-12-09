# Enterprise Procurement System

A Java and Spring Boot procurement application with a browser-based frontend. It supports supplier records, purchase requisitions, approval workflows, purchase orders, user roles, audit history, notifications, and procurement reports.

## Technology

- Java 17
- Spring Boot 3
- Spring Data JPA / Hibernate
- MySQL 8+
- HTML, CSS, and JavaScript

## Project layout

```text
demo/
├── src/
│   ├── main/
│   │   ├── java/com/example/demo/
│   │   │   ├── config/          # Security and account bootstrap
│   │   │   ├── controller/      # REST API endpoints
│   │   │   ├── model/           # JPA entities
│   │   │   ├── repository/      # Spring Data repositories
│   │   │   └── service/         # Procurement workflow logic
│   │   └── resources/
│   │       ├── static/          # Frontend pages, styles, and scripts
│   │       └── application.properties
│   └── test/                    # API and workflow tests
├── HELP.md                      # Additional setup and API notes
├── mvnw
└── pom.xml
```

The frontend is currently served by Spring Boot. Open it through the application URL rather than opening an HTML file directly.

## Prerequisites

- JDK 17 or newer
- MySQL 8 or newer
- PowerShell on Windows

Create the application database once:

```sql
CREATE DATABASE procure_sys_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
```

## Run locally

Open PowerShell and run the following. Replace the example values with your own MySQL password and three different application passwords. Use unique application passwords of at least 12 characters.

```powershell
cd C:\Users\DELL\Downloads\infosys\demo

$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
$env:DATABASE_URL = 'jdbc:mysql://localhost:3306/procure_sys_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC'
$env:DATABASE_USERNAME = 'root'
$env:DATABASE_PASSWORD = 'your-mysql-password'

$env:PROCUREMENT_ADMIN_PASSWORD = 'your-unique-admin-password'
$env:PROCUREMENT_APPROVER_PASSWORD = 'your-unique-approver-password'
$env:PROCUREMENT_REQUESTER_PASSWORD = 'your-unique-requester-password'

.\mvnw.cmd spring-boot:run
```

Keep that terminal open while you use the app. Visit [http://localhost:8081/](http://localhost:8081/) and sign in with one of these usernames and its matching application password:

| Username | Role |
| --- | --- |
| `admin` | Manage suppliers, users, and procurement workflows |
| `approver` | Review and approve or reject requisitions |
| `requester` | Submit requisitions and view procurement activity |

These accounts are created on the first successful startup and stored in MySQL with BCrypt-hashed passwords. Set your passwords before the first run. Changing the environment variables later does not change passwords for accounts that already exist.

## Procurement workflow

1. An administrator registers an active supplier.
2. A requester submits a requisition.
3. An approver approves or rejects it. A rejection requires a comment.
4. An approved requisition can be ordered, which creates a purchase order.
5. The requisition can then be marked fulfilled.

Purchase orders are generated from approved requisitions; they are not entered through a separate manual form.

## Main API routes

All endpoints are served from `http://localhost:8081/api` and require authentication unless otherwise noted.

| Method | Route | Purpose |
| --- | --- | --- |
| `GET`, `POST` | `/suppliers` | List or register suppliers |
| `PUT`, `DELETE` | `/suppliers/{id}` | Update or remove an eligible supplier |
| `GET`, `POST` | `/orders` | List or submit requisitions |
| `PUT` | `/orders/{id}/status` | Advance a requisition through its workflow |
| `GET` | `/purchase-orders` | List generated purchase orders |
| `GET` | `/reports/summary` | Read procurement totals and counts |
| `GET` | `/reports/orders.csv` | Download requisition data as CSV |
| `GET` | `/audit` | View the activity audit log |

See [HELP.md](HELP.md) for additional endpoint details and setup notes.

## Run tests

Use a separate test database because tests clear their test data:

```sql
CREATE DATABASE procure_sys_test
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
```

Set `DATABASE_USERNAME` and `DATABASE_PASSWORD` as above, then run:

```powershell
.\mvnw.cmd test
```

## Configuration and deployment

Database connection settings are supplied through `DATABASE_URL`, `DATABASE_USERNAME`, and `DATABASE_PASSWORD`. Hibernate schema updates are enabled for this starter project. For production, use managed schema migrations, a dedicated least-privilege database account, TLS, backups, and an organization identity provider.
