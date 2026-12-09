# Enterprise Procurement System

A web application for managing purchase orders and suppliers. Users can create orders, approve and fulfill them, and view spending reports. Built with Spring Boot, MySQL and a simple HTML/JavaScript frontend.

## Features

- **Dashboard:** Total orders, pending orders and supplier count.
- **Orders:** Create, view, approve and fulfill purchase orders.
- **Suppliers:** View the list of registered suppliers.
- **Reports:** Total, fulfilled and pending amounts (₹).

**Order Status Flow:**

`PENDING` → `APPROVED` → `FULFILLED`

## Tech Stack

- Java 17
- Spring Boot 3.3.5 (Web, Data JPA)
- MySQL
- HTML, CSS, JavaScript
- Maven

## How It Works

```text
Browser → Controller → Repository → MySQL
```

The browser sends requests to the REST API. The controller passes them to the repository, which reads and writes data in MySQL. Tables are created automatically when the application starts.

## Project Structure

```text
demo/
├── pom.xml
└── src/main/
    ├── java/com/example/demo/
    │   ├── DemoApplication.java
    │   ├── controller/OrderController.java
    │   ├── model/              # Supplier, ProcurementOrder
    │   └── repository/         # SupplierRepository, OrderRepository
    └── resources/
        ├── application.properties
        └── static/             # HTML pages, app.js, style.css
```

## Getting Started

### Requirements

- JDK 17 or later
- MySQL (running locally)

### Setup

**1. Clone the repository**

```bash
git clone https://github.com/venkata-kalavathi-kilari/demo.git
cd demo
```

If `pom.xml` is not in this folder, run `cd demo` once more.

**2. Create the database**

```sql
CREATE DATABASE procure_sys_db;
```

**3. Configure MySQL credentials**

Set your MySQL username and password in `src/main/resources/application.properties`.

```properties
spring.datasource.username=<your_username>
spring.datasource.password=<your_password>
```

**4. Start the application**

Windows (PowerShell):

```powershell
$env:JAVA_HOME="C:\Program Files\Java\jdk-17"
.\mvnw.cmd spring-boot:run
```

macOS / Linux:

```bash
./mvnw spring-boot:run
```

**5. Open the application**

Visit:

http://localhost:8081

**6. Add a supplier**

The application currently has no supplier creation screen, so add a supplier using SQL.

```sql
USE procure_sys_db;

INSERT INTO suppliers
(company_name, contact_person, category, status, created_at)
VALUES
('Acme Supplies', 'Ravi Kumar', 'Hardware', 'ACTIVE', NOW());
```

## Database

**suppliers**

- `id`
- `company_name`
- `contact_person`
- `category`
- `status`
- `created_at`

**procurement_orders**

- `id`
- `supplier_id`
- `item_description`
- `quantity`
- `total_cost`
- `status`

## API

**Base URL:** `http://localhost:8081`

| Method | Endpoint | Description |
|---|---|---|
| GET | `/api/suppliers` | List all suppliers |
| GET | `/api/orders` | List all orders |
| POST | `/api/orders` | Create an order |
| PUT | `/api/orders/{id}/status?status=APPROVED` | Update order status |

### Example Request

For `POST /api/orders`:

```json
{
  "supplierId": 1,
  "itemDescription": "Cloud Servers",
  "quantity": 5,
  "totalCost": 50000,
  "status": "PENDING"
}
```

## Useful SQL Queries

```sql
USE procure_sys_db;

-- View all data
SELECT * FROM suppliers;
SELECT * FROM procurement_orders;

-- Orders by status
SELECT * FROM procurement_orders WHERE status = 'PENDING';
SELECT * FROM procurement_orders WHERE status = 'APPROVED';
SELECT * FROM procurement_orders WHERE status = 'FULFILLED';
SELECT * FROM procurement_orders WHERE status = 'REJECTED';

-- Orders with supplier names
SELECT po.id AS order_id,
       s.company_name AS supplier_name,
       po.item_description,
       po.quantity,
       po.total_cost,
       po.status
FROM procurement_orders po
JOIN suppliers s ON po.supplier_id = s.id;

-- Counts
SELECT COUNT(*) AS total_orders
FROM procurement_orders;

SELECT COUNT(*) AS pending_orders
FROM procurement_orders
WHERE status = 'PENDING';

SELECT COUNT(*) AS active_suppliers
FROM suppliers
WHERE status = 'ACTIVE';
```

## Troubleshooting

| Problem | Solution |
|---|---|
| `Access denied for user` | Check your MySQL username and password. |
| `Unknown database` | Create `procure_sys_db` (Step 2). |
| `Communications link failure` | Make sure MySQL is running on port 3306. |
| `Port 8081 was already in use` | Stop the other program using that port. |
| `JAVA_HOME` error | Set it to your JDK 17 folder. |
| Supplier list is empty | Add a supplier (Step 6). |

## Known Limitations

- No login or user roles.
- No server-side input validation.
- The API address is fixed to `http://localhost:8081`.
- The dashboard "Active Suppliers" card counts all suppliers, not only active ones.
- `REJECTED` status exists but has no button in the interface.

## Future Improvements

- User authentication and approval roles.
- Add, edit and delete suppliers from the interface.
- Input validation and better error messages.
- A Reject option for orders.

---

**Developed using Java, Spring Boot, MySQL, HTML, CSS and JavaScript.**
