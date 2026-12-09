# InventoryOps Enterprise SaaS

### Multi-Tenant Inventory, Warehouse, Procurement, Order & INR Payment Management Platform

An enterprise Multi-Tenant SaaS platform built with **React**, **Spring Boot**, and **PostgreSQL** for multi-warehouse inventory tracking, procurement approval workflows, tax-aware order management, **INR (`₹`) financial standardization**, **Razorpay Payment Links with direct API verification (no webhooks)**, and a tenant-grounded AI inventory assistant.

---

## Core Architecture & Features

### 1. Multi-Tenant Isolation & Simplified 2-Role Access Control (`ADMIN` & `EMPLOYEE`)
- Complete logical tenant isolation enforced strictly by verified JWT claims (`TenantContext`). Cross-tenant `companyId` overrides from client payloads or parameters are never trusted.
- Authentication uses clean **Email + Password** login (no Organization Slug required on login, no 1-Click Demo Login buttons).
- Password & role changes atomically increment `tokenVersion` and revoke refresh tokens, immediately invalidating stale JWT sessions.
- **Two Application Roles**:
  - **`ADMIN`**: Full workspace access across Dashboard Analytics, CSV Reports, Products & Categories, Inventory Adjustments & Warehouse Transfers, Warehouses, Suppliers, Purchase Orders (Create, Submit, Approve, Reject, Cancel, Receive), Sales Orders, Razorpay Payment Link Generation & Audited Payment Adjustments, Team & Role Assignment, Audit Trail, Settings, and AI Copilot.
  - **`EMPLOYEE`**: Restricted operational access including Dashboard (view-only), Products (view-only), Inventory & Ledger Balances (view-only), Warehouses/Categories/Suppliers/Customers (view-only), Sales Orders (create, view, update fulfillment status, verify payment status), receiving approved Purchase Orders, and AI Copilot on permitted tenant data. Blocked (`403 Forbidden`) from Team & Access, Role Assignment, Tenant Settings, CSV Reports, Audit Logs, Catalog/Master-Data CRUD, PO Creation/Approval, Stock Adjustments/Transfers, and Payment Link/Adjustment mutations.
- **Role Migration Safety**: Database migration `V5` maps legacy roles safely (`SUPER_ADMIN` / `COMPANY_ADMIN` &rarr; `ADMIN`; `MANAGER` / `INVENTORY_MANAGER` / `EMPLOYEE` &rarr; `EMPLOYEE`). Public signup (`ADMIN` / `EMPLOYEE`) protects privileged escalation.

### 2. Standardized Indian Rupee (`INR` / `₹`) Currency System
- **Application Default Currency**: `INR` (`₹`) across `Company`, `Order`, `PurchaseOrder`, `PaymentTransaction`, `RazorpayPaymentLink`, analytics, CSV reports, Gmail emails, and AI Copilot summaries.
- **Indian Locale Formatting**: Standardized via `Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' })` (`₹1,000.00`, `₹25,500.00`, `₹1,00,000.00`, `₹10,00,000.00`).
- **Precision Monetary Calculations**: All prices, tax percentages, line subtotals, discounts, additional freight charges, paid amounts, and remaining balances are computed server-side using Java `BigDecimal` (`RoundingMode.HALF_UP`).
- **Razorpay Paise Conversion**: Rupees (`BigDecimal`) are multiplied by `100` (`longValueExact()`) for Razorpay paise payloads and converted back safely (`divide(100, 2, RoundingMode.HALF_UP)`) during verification.
- **Audited Legacy Migration (`V6`)**: Preserves any historical `'USD'` tenant financial rows safely using an audited FX conversion (`currency_migration_audit`) rather than blindly relabeling currency codes.

### 3. Product & SKU Catalog (Available Stock & Tax %)
- Create and edit products with SKU, Barcode/UPC, Cost Price (`₹`), Selling Price (`₹`), editable **Tax Percentage (`taxPercent`, `0%–100%`)**, **Available Stock** (`availableStock`, numeric quantity `>= 0` persisted in `products.available_stock` via `V7` and synced to primary warehouse inventory), Category, and Supplier.
- No Initial Stock Ingestion section or Min Stock Buffer inputs appear in the catalog modal; saving **Available Stock** immediately persists and reflects the exact entered quantity.

### 4. Procurement & Approval Workflow (`PO`)
- Multi-section Purchase Order creation (**Supplier Details**, **Delivery & Warehouse**, **PO Details & Terms**, **Product Line Items with per-item Tax %**, and **Freight/Summary**).
- Enforced server-side state machine:
  `DRAFT` &rarr; `PENDING_APPROVAL` &rarr; `APPROVED` &rarr; `PARTIALLY_RECEIVED` / `RECEIVED` (plus `REJECTED` and `CANCELLED`).
- Goods can only be received when a PO is `APPROVED` or `PARTIALLY_RECEIVED`, atomically updating warehouse inventory and writing immutable `PURCHASE_RECEIPT` movement ledger entries.

### 5. Razorpay INR Payment Links & Gmail SMTP (Without Webhooks)
This platform confirms payments directly via Razorpay's authenticated REST API — **no webhook URL or `RAZORPAY_WEBHOOK_SECRET` is required**:
1. Authorized **`ADMIN`** clicks **Generate & Email Link** inside Order Details (disabled once order is `PAID` or `CANCELLED`).
2. Spring Boot creates a Razorpay **INR Payment Link** (converting INR to paise and attaching `callback_url` pointing to `/payment-return?orderId=<id>`).
3. Spring Boot sends a formatted HTML invoice/payment email in **INR (`₹`)** via **Gmail SMTP** (`smtp.gmail.com:587`) and records an entry in `email_delivery_logs`.
4. Customer clicks the link and pays on Razorpay's hosted checkout page.
5. On return redirect (`/payment-return`) OR when clicking **Verify Payment Status** / refreshing **Order Details** (plus background polling via `PaymentSyncScheduler`):
   - Backend calls Razorpay's authenticated API (`paymentLink.fetch` + `payments.fetch`) using `RAZORPAY_KEY_ID` and `RAZORPAY_KEY_SECRET`.
   - Verifies captured payment status, **`INR` currency**, and paise amount before idempotently recording `PaymentTransaction` (`provider=RAZORPAY`).
   - Recalculates `UNPAID`, `PARTIALLY_PAID`, `PAID`, or `REFUNDED` status and logs notifications & audit entries.
6. Frontend return parameters are never trusted on their own.

### 6. Dashboard Revenue Trends (`6M`, `1Y`, `5Y`) & CSV Exports
- **Revenue & Sales Trends** card includes a responsive range selector: **Last 6 Months (`6M`)**, **Last 1 Year (`1Y`)**, and **Last 5 Years (`5Y`)**, backed by real PostgreSQL JPQL date-bucket aggregation queries (`GET /api/analytics/dashboard?range=6M|1Y|5Y`).
- **`ADMIN`**-only UTF-8 CSV exports for **Inventory Valuation (`INR`)** and **Sales Orders (`INR`)**.

---

## Technology Stack

| Layer | Technologies |
|---|---|
| **Frontend** | React 19, Vite, Tailwind CSS, React Router DOM v7, Axios, React Icons, Recharts, `Intl.NumberFormat('en-IN')` |
| **Backend** | Java 21 LTS, Spring Boot 3.3.4, Spring Security, Spring Data JPA, Hibernate, JJWT, Flyway, Spring Mail, Razorpay Java SDK (`1.4.8`), SpringDoc OpenAPI |
| **Database** | PostgreSQL 16 (Flyway migrations `V1`–`V7`) |
| **DevOps** | Docker, Docker Compose, Nginx, Railway (`Dockerfile` + `railway.json`) |

---

## Deploying to Railway

This repository supports **both** single-service root deployment (recommended for quick setup) and separate multi-service monorepo deployment:

### Option A: Single-Service Root Deploy (Zero Root Directory Config Required)
1. Create a new Railway project and add a **PostgreSQL** database service.
2. Add your service from this GitHub repository (leave **Root Directory** empty / `.`).
3. Railway automatically detects the root `railway.json` + `Dockerfile` (builds React `frontend` + bundles it into the Spring Boot JAR, listening on Railway's `$PORT`).
4. Link PostgreSQL variables (`DATABASE_URL` / `PGHOST`, `PGPORT`, `PGDATABASE`, `PGUSER`, `PGPASSWORD` are automatically converted to JDBC at startup by `DatabaseEnvironmentPostProcessor`) and set your environment variables:
   - `APP_JWT_SECRET` (64+ hex characters)
   - `RAZORPAY_KEY_ID` / `RAZORPAY_KEY_SECRET` (Test Mode INR keys)
   - `GMAIL_USERNAME` / `GMAIL_APP_PASSWORD` + `MAIL_HOST=smtp.gmail.com`, `MAIL_PORT=587` *(Note: Railway Free/Hobby plans block outbound SMTP ports `25/465/587`. Payment link generation still succeeds and displays **Copy Link**; for automated emails on Railway Free/Hobby without upgrading to Pro, optionally set `BREVO_API_KEY` + `BREVO_SENDER_EMAIL` or `RESEND_API_KEY` to send over HTTPS port `443`.)*

### Option B: Separate Multi-Service Monorepo Deploy
1. **Backend Service**: Set **Root Directory** to `backend` (`backend/railway.json` + `backend/Dockerfile`), link PostgreSQL, and configure the env vars above.
2. **Frontend Service**: Set **Root Directory** to `frontend` (`frontend/railway.json` + `frontend/Dockerfile`) and set `VITE_API_BASE_URL=https://<your-backend-service>.up.railway.app/api`.

---

## Environment Configuration (`.env` for Local / Docker Compose)

Configure your root `.env` file with your own values (never commit `.env` to Git):

```env
POSTGRES_DB=inventory_saas
POSTGRES_USER=postgres
POSTGRES_PASSWORD=<your-db-password>
POSTGRES_PORT=5432

SPRING_PROFILES_ACTIVE=prod
SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/inventory_saas
SPRING_DATASOURCE_USERNAME=postgres
SPRING_DATASOURCE_PASSWORD=<your-db-password>

APP_JWT_SECRET=<64-char-hex-secret>
APP_JWT_EXPIRATION_MS=86400000
APP_JWT_REFRESH_EXPIRATION_MS=604800000
ALLOW_ADMIN_SELF_BOOTSTRAP=true

BACKEND_PORT=8080
FRONTEND_PORT=3000

RAZORPAY_KEY_ID=<your-razorpay-test-key-id>
RAZORPAY_KEY_SECRET=<your-razorpay-test-key-secret>

MAIL_HOST=smtp.gmail.com
MAIL_PORT=587
MAIL_PROPERTIES_MAIL_SMTP_AUTH=true
MAIL_PROPERTIES_MAIL_SMTP_STARTTLS_ENABLE=true
GMAIL_USERNAME=<your-gmail-address>
GMAIL_APP_PASSWORD=<your-16-char-gmail-app-password>
```

---

## Quick Start with Docker Compose

```bash
docker compose up --build
```

- **Frontend Application**: `http://localhost:3000`
- **Backend API**: `http://localhost:8080/api`
- **Swagger / OpenAPI**: `http://localhost:8080/swagger-ui.html`
- **Health Check**: `http://localhost:8080/api/health`

---

## Local Development Commands

```bash
# Backend tests
mvn -f backend/pom.xml test

# Backend run
cd backend
mvn spring-boot:run

# Frontend dev & build
npm --prefix frontend install
npm --prefix frontend run dev
npm --prefix frontend run build
```