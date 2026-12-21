# UET Library Management System

Full-stack library application for UET. Members browse, reserve, and track loans. Staff issue and return books, collect fines, and manage the catalog. Admin manages users, purchase orders, activity logs, and backups.

The UI is a React SPA. The API is Spring Boot. Data is stored in MongoDB. Authentication uses a JWT in an HTTP-only cookie named `token`.

This file is the only project guide. It covers setup, roles, business rules, the API, seed data, tests, and design notes.

## Contents

- [Architecture](#architecture)
- [Tech stack](#tech-stack)
- [Repository layout](#repository-layout)
- [Prerequisites](#prerequisites)
- [Environment](#environment)
- [Run locally](#run-locally)
- [Docker Compose](#docker-compose)
- [Default accounts](#default-accounts)
- [Roles](#roles)
- [How the system works](#how-the-system-works)
- [Business rules](#business-rules)
- [Frontend pages](#frontend-pages)
- [API](#api)
- [Seed data](#seed-data)
- [Security](#security)
- [Email](#email)
- [Tests](#tests)
- [Troubleshooting](#troubleshooting)
- [Assumptions](#assumptions)
- [Requirement coverage](#requirement-coverage)

## Architecture

```
Browser (React + Vite, :5173)
        |  cookie JWT (`token`), credentialed requests
        |  Vite proxies /api to :8080 in local development
        v
Spring Boot API (:8080)  /api/v1
  Controller -> Service -> Repository -> MongoDB
  JWT cookie filter + authEpoch + RBAC
  Scheduler every 60s
    reservations, lost books, due-soon reminders,
    subscription expiry, expired tokens
        |
        +--> Gmail SMTP  (falls back to console logging)
        +--> backups/*.json
```

Request flow:

1. The browser calls `/api/v1/...` with credentials.
2. `JwtAuthFilter` reads the `token` cookie, checks the signature, `authEpoch`, and that the account is active and verified.
3. Controllers validate input and call services.
4. Services apply business rules, write MongoDB documents, and record activity logs.
5. Every API response uses `{ "success", "message", "data" }`.

## Tech stack

| Layer | Choice |
|---|---|
| Language | Java 21 bytecode; runs on JDK 21+ including JDK 25 |
| API | Spring Boot 3.5.16, Spring Security, Spring Data MongoDB, Spring Mail |
| Auth | JWT (`jjwt` 0.12.6), BCrypt cost 12, HTTP-only SameSite=Lax cookie |
| Database | MongoDB 7 |
| API docs | springdoc OpenAPI 2.8.9 |
| UI | React 18, Vite 5, React Router 6, Redux Toolkit, Axios, Tailwind CSS 3, Framer Motion, Recharts, Lucide |
| Build | Maven 3.9+, Node 18+ |
| Containers | Docker Compose, or Podman for MongoDB |

## Repository layout

```
Library_Management_System/
  README.md                 This file
  .env.example              Copy to .env
  .env                      Local secrets (gitignored)
  docker-compose.yml        MongoDB, API, and client
  LICENSE
  server/                   Spring Boot API
    pom.xml
    mvnw
    Dockerfile
    src/main/java/com/uet/lms/
      config/               Security, Mongo indexes, seed data
      controller/           REST endpoints
      service/              Business rules
      repository/           MongoDB access
      model/                Documents and enums
      security/             JWT, cookie, auth filter
      scheduler/            60-second maintenance job
      util/                 Validation, logging, snapshots
    src/test/java/com/uet/lms/
    backups/                JSON snapshots
  client/                   React SPA
    package.json
    vite.config.js
    Dockerfile
    nginx.conf
    src/
      pages/                Role screens
      layouts/              Auth shell and app shell
      components/ui.jsx     Shared UI, including password See/Hide
      store/                Auth state
      api/client.js         Axios client with cookies
```

## Prerequisites

- Java 21 or newer
- Maven 3.9 or newer
- Node.js 18 or newer and npm
- MongoDB 7, locally or in Docker/Podman
- Optional: Docker Compose

On Fedora, `java-21-openjdk-devel` may be unavailable. JDK 25 works because the project compiles to Java 21 bytecode.

```bash
java -version
mvn -version
node -v
```

## Environment

From the project root:

```bash
cp .env.example .env
```

| Variable | Purpose | Default |
|---|---|---|
| `MONGO_URI` | MongoDB connection string | `mongodb://localhost:27017/lms` |
| `JWT_SECRET` | HMAC secret for the `token` cookie. Use at least 32 characters. | required in real use |
| `JWT_EXPIRY_MS` | Cookie and token lifetime | `86400000` (24 hours) |
| `FRONTEND_URL` | Allowed CORS origin. The matching `localhost` / `127.0.0.1` origin is also allowed. | `http://localhost:5173` |
| `PROD` | When `true`, the cookie is marked `Secure` | `false` |
| `SMTP_HOST` | Mail host | `smtp.gmail.com` |
| `SMTP_PORT` | Mail port | `587` |
| `SMTP_USER` / `SMTP_PASS` | SMTP login. Leave blank to log emails. | empty |
| `MAIL_FROM` | From address | `lms@localhost` |
| `FINE_OVERDUE_PER_DAY` | Overdue fine in PKR per day | `20` |
| `FINE_DAMAGE_PER_LEVEL` | Damage fine in PKR per condition drop | `100` |
| `AUTH_EPOCH` | Initial session epoch if `system_state` is empty | `1` |
| `TOKEN_AES_KEY` | Optional base64 AES-256 key for OTP/reset material. Blank stores SHA-256 hashes. | empty |
| `SERVER_PORT` | API port | `8080` |
| `BACKUP_DIR` | Directory for backup JSON files | `backups` |

Do not commit `.env`. Change `JWT_SECRET` before any shared or production run.

## Run locally

Use three terminals from `Library_Management_System`. MongoDB must be up before the API starts.

### 1. MongoDB

Docker:

```bash
docker compose up mongo
```

Podman, first time:

```bash
podman run -d --name lms-mongo -p 27017:27017 mongo:7
```

Podman, later:

```bash
podman start lms-mongo
```

### 2. API

```bash
cd server
set -a && source ../.env && set +a
mvn spring-boot:run
```

Wait for `Started LmsApplication`. The first start inserts seed data. Later starts log `Seed data already present`.

The Maven wrapper also works:

```bash
./mvnw spring-boot:run
```

### 3. UI

```bash
cd client
npm install
npm run dev -- --host 127.0.0.1 --port 5173
```

Open:

- UI: http://127.0.0.1:5173 or http://localhost:5173
- API: http://localhost:8080/api/v1
- Swagger UI: http://localhost:8080/swagger-ui.html
- OpenAPI JSON: http://localhost:8080/v3/api-docs

Keep the three terminals open while using the app.

Production UI build:

```bash
cd client
npm run build
npm run preview
```

In development, Vite proxies `/api` to `http://localhost:8080`. The API must be running before login or other authenticated pages will work.

## Docker Compose

```bash
cp .env.example .env
docker compose up --build
```

| Service | Container | Host port |
|---|---|---|
| MongoDB 7 | `lms-mongo` | 27017 |
| API | `lms-server` | 8080 |
| UI (nginx) | `lms-client` | 5173 |

Inside Compose, the API talks to MongoDB at `mongodb://mongo:27017/lms`. Backup files are stored in the `lms-backups` volume.

## Default accounts

Seed data creates these accounts. Passwords are stored with BCrypt.

| Role | Name | Email | Password |
|---|---|---|---|
| Admin | Library Admin | `admin@lms.com` | `Admin@1234` |
| Librarian | Ayesha Librarian | `librarian@lms.com` | `Pass@1234` |
| Assistant | Hamza Assistant | `assistant@lms.com` | `Pass@1234` |
| Supplier | Noor Supplies | `supplier@lms.com` | `Pass@1234` |
| Member | Ali Member | `user1@lms.com` | `Pass@1234` |
| Member | Sara Member | `user2@lms.com` | `Pass@1234` |

After login, each role is sent to its home page:

| Role | Home page |
|---|---|
| `USER` | `/app/dashboard` |
| `LIBRARIAN` | `/app/books` |
| `LIBRARIAN_ASSISTANT` | `/app/books` |
| `ADMIN` | `/app/admin` |
| `SUPPLIER` | `/app/orders` |

Password fields on login, signup, reset, credentials, and admin account creation have a **See / Hide** button.

## Roles

### USER (member)

Self-registration creates this role. A member can:

- View the catalog and book details
- Reserve a book only when every copy is unavailable
- See own borrows, reservations, fines, and subscription
- Cancel own pending or reserved holds
- Update name, email, and password

A member cannot issue or return books. Staff do that at the desk.

### LIBRARIAN

Full circulation control:

- Add, edit, and delete books
- Add, update, and delete copies
- Issue and return books, including marking a book lost
- Collect fines
- Cancel reservations and mark them fulfilled
- Change member plans (`BASIC`, `STANDARD`, `PREMIUM`)
- View activity logs for `BOOK` and `SUBSCRIPTION`

### LIBRARIAN_ASSISTANT

Front-desk subset of librarian work:

- Add books and copies, update copy location
- Issue and return books
- Collect fines
- Cancel reservations
- View activity logs for `BOOK`

An assistant cannot edit book title/author/price, delete a book, fulfill a reservation, or change subscriptions.

### SUPPLIER

Sees only orders assigned to that supplier:

- Save draft available quantity and unit price while the order is `PENDING`
- Submit the order: `PENDING` → `PROCESSED`
- Mark delivered: `PROCESSED` → `DELIVERED`

### ADMIN

System owner:

- Dashboard counts and recent activity
- Create librarian, assistant, and supplier accounts
- Change roles, activate or deactivate accounts, delete non-admin users
- Create purchase orders and confirm delivered orders into inventory
- View all activity logs
- Create, restore, and delete backups

Admin accounts are protected. They cannot be deactivated or deleted from the users screen.

## How the system works

### Account lifecycle

1. A visitor signs up with name, email, and a password of 8 to 16 characters. The account is created as `USER`, unverified.
2. The API emails a 6-digit OTP valid for 15 minutes. If SMTP is not configured, the OTP is printed in the API terminal.
3. After OTP verification, the API sets the `token` cookie and signs the member in. A default `BASIC` subscription is created.
4. Login requires a verified, active account and the correct password.
5. Forgot password sends a reset link valid for 30 minutes, again printed in the API terminal when mail is disabled.
6. Any signed-in role can update credentials. Changing the password requires the current password.
7. Logout clears the cookie.

Staff accounts created by admin are verified immediately and do not go through OTP.

### Membership

Every member has one subscription for 365 days:

| Plan | Borrow limit | Reservation quota |
|---|---|---|
| `BASIC` | 3 | 2 |
| `STANDARD` | 6 | 4 |
| `PREMIUM` | 12 | 8 |

Only a librarian can change a plan. Changing a plan sets the subscription `ACTIVE` and extends expiry by 365 days. An expired plan blocks borrowing and reserving.

### Catalog

A book has title, author, optional ISBN, and price. If ISBN is omitted, the API generates a unique 13-digit value. Each physical copy has a copy code, section, shelf, condition `1`–`4`, and status `AVAILABLE`, `UNAVAILABLE`, or `LOST`. New copies default to condition `4`.

Members search the catalog. Staff also filter by availability, issue books, and process returns.

### Borrowing

Staff issue a book with the member email and Mongo book id. Issue succeeds only when:

- The account is a `USER`
- The subscription is active
- The member has no unpaid fines
- The member is under the plan borrow limit
- The member is not already borrowing that book
- A copy is available, or a copy is held for that member's reservation

The loan lasts 14 days. The chosen copy becomes `UNAVAILABLE`.

Staff return a book with member email, book id, and return condition. A normal return:

- Marks the borrow `RETURNED`
- Updates copy condition
- Makes the copy available, unless the reservation queue immediately holds it
- Creates overdue and/or damage fines when applicable

A lost return marks the borrow and copy `LOST` and charges the book price.

### Reservations

A member can reserve only when no copy is available, the subscription is active, there are no unpaid fines, and the plan quota is not reached. The reservation starts as `PENDING` and expires after 14 days.

When a copy becomes free, the scheduler or return flow holds that copy for the oldest pending reservation (`FIFO`), marks it `RESERVED`, and emails the member. The held copy stays `UNAVAILABLE` with `reservedForUserId` set.

- The member can cancel their own reservation.
- Staff can cancel a reservation.
- Only a librarian can mark a reservation `FULFILLED`.
- `RESERVED` cannot be set by hand. The system sets it when a copy is held.
- Issuing the held book to that member fulfills the reservation.

If a reserved hold expires, the copy is released and offered to the next pending member.

### Fines

Currency is PKR.

| Type | When | Amount |
|---|---|---|
| `OVERDUE` | Returned after the due date | `FINE_OVERDUE_PER_DAY` × overdue days (default 20) |
| `DAMAGE` | Return condition is lower than issue condition | `FINE_DAMAGE_PER_LEVEL` × levels dropped (default 100) |
| `LOST` | Staff mark the book lost, a loan is 30+ days overdue, or a user with active loans is deleted | Book price |

Members see their own fines. Staff collect every unpaid fine on a borrow in one action.

### Orders and inventory

1. Admin creates an order for a supplier with title, author, and requested quantity.
2. The supplier saves available quantity and price, then submits. Status becomes `PROCESSED`.
3. The supplier marks the order `DELIVERED`.
4. Admin confirms. Status becomes `CONFIRMED`. Inventory is updated by normalized title + author. If no book matches, a new book is created. New copies use condition `4`, section `General`, shelf `A1`.

Order status always moves forward: `PENDING` → `PROCESSED` → `DELIVERED` → `CONFIRMED`.

### Maintenance job

A scheduler runs at startup and every 60 seconds. Overlapping runs are skipped. Each run:

- Expires pending and reserved reservations past `expiresAt`, then reassigns holds
- Marks active loans lost when they are more than 30 days overdue, and creates lost fines
- Sends a due-soon email once, when a loan is due within 2 days
- Expires subscriptions whose end date has passed
- Deletes expired OTP and reset tokens

### Backups

Admin can create a JSON snapshot of operational collections. Restore modes:

- `REPLACE`: wipe operational collections, then load the snapshot
- `MERGE`: insert documents whose `_id` is not already present; leave existing documents unchanged

Either restore increments `authEpoch`, which invalidates every existing login cookie. Users must sign in again.

Deleting a user converts that member's active borrows to lost, creates lost fines, then removes the account.

## Business rules

- Passwords must be 8 to 16 characters. Confirmation fields must match.
- One active loan per copy, and one active loan per member + book. These are also MongoDB unique partial indexes.
- Condition is an integer from 1 to 4.
- Reservations are allowed only when available copies are 0.
- Staff identify members by email and books by Mongo book id.
- Unpaid fines block new borrows and reservations.
- Inactive or unverified accounts cannot use protected APIs.
- Activity log `limit` defaults to 100 and is capped at 1000.
- List endpoints accept 0-based `page` and `size`.

## Frontend pages

| Path | Access | Purpose |
|---|---|---|
| `/login` | public | Sign in |
| `/signup` | public | Member registration |
| `/verify-otp` | public | Enter the 6-digit OTP |
| `/forgot-password` | public | Request a reset link |
| `/reset-password` | public | Set a new password from the emailed token |
| `/app/dashboard` | USER | Borrow, overdue, reservation, fine, and plan summary |
| `/app/books` | USER, LIBRARIAN, LIBRARIAN_ASSISTANT | Catalog or inventory, issue, return |
| `/app/borrowed` | USER | Active, overdue, and returned loans |
| `/app/reservations` | USER, LIBRARIAN, LIBRARIAN_ASSISTANT | Reservation list and actions |
| `/app/fines` | USER, LIBRARIAN, LIBRARIAN_ASSISTANT | Own fines or fine collection |
| `/app/subscriptions` | LIBRARIAN | Search and change member plans |
| `/app/orders` | ADMIN, SUPPLIER | Purchase orders |
| `/app/users` | ADMIN | Account management |
| `/app/admin` | ADMIN | Admin dashboard |
| `/app/logs` | ADMIN, LIBRARIAN, LIBRARIAN_ASSISTANT | Activity logs, filtered by role |
| `/app/backups` | ADMIN | Create, restore, delete backups |
| `/app/credentials` | any signed-in role | Update name, email, password |

The app shell has a role-based sidebar, dark mode, and a live clock. Route guards send unauthorized roles back to their home page.

Local development proxies `/api` to `http://localhost:8080`, so the cookie stays first-party. In the Docker client image, the built SPA calls `http://localhost:8080`.

## API

Base path: `/api/v1`  
Envelope: `{ "success": boolean, "message": string, "data": any }`  
Auth: HTTP-only cookie `token`  
Errors: 400 validation, 401 unauthenticated, 403 forbidden, 404 missing, 409 conflict.

List endpoints accept `page` (0-based) and `size`. Interactive docs are at `/swagger-ui.html` while the API is running.

### Auth `/auth`

| Method | Path | Access | Body |
|---|---|---|---|
| POST | `/register` | public | name, email, password |
| POST | `/verify-otp` | public | email, otp — sets cookie |
| POST | `/resend-otp` | public | email |
| POST | `/login` | public | email, password |
| POST | `/logout` | authenticated | |
| GET | `/me` | authenticated | |
| POST | `/forgot-password` | public | email |
| POST | `/reset-password` | public | token, password, confirmPassword |
| PUT | `/password` | authenticated | currentPassword, newPassword, confirmPassword |
| PUT | `/credentials` | authenticated | name, email, optional password fields |

### Users `/user`

| Method | Path | Access |
|---|---|---|
| GET | `/user?search&role&status&page&size` | ADMIN, LIBRARIAN |
| POST | `/user` | ADMIN — create LIBRARIAN, LIBRARIAN_ASSISTANT, SUPPLIER |
| GET | `/user/{id}` | ADMIN, LIBRARIAN |
| PUT | `/user/{id}/role` | ADMIN |
| PUT | `/user/{id}/status` | ADMIN `{active}` |
| DELETE | `/user/{id}` | ADMIN |

### Memberships `/memberships`

| Method | Path | Access |
|---|---|---|
| GET | `/memberships?search&status&page&size` | LIBRARIAN, LIBRARIAN_ASSISTANT, ADMIN |

### Books `/book`

| Method | Path | Access |
|---|---|---|
| GET | `/book?search&availability&page&size` | USER, LIBRARIAN, LIBRARIAN_ASSISTANT |
| GET | `/book/{id}` | USER, LIBRARIAN, LIBRARIAN_ASSISTANT |
| POST | `/book` | LIBRARIAN, LIBRARIAN_ASSISTANT |
| PUT | `/book/{id}` | LIBRARIAN |
| DELETE | `/book/{id}` | LIBRARIAN |
| POST | `/book/{id}/copies` | LIBRARIAN, LIBRARIAN_ASSISTANT |
| PUT | `/book/copies/{copyId}` | LIBRARIAN, LIBRARIAN_ASSISTANT |
| DELETE | `/book/copies/{copyId}` | LIBRARIAN, LIBRARIAN_ASSISTANT |

### Borrow `/borrow`

| Method | Path | Access |
|---|---|---|
| GET | `/borrow?search&tab&page&size` | USER (own), staff (all). `tab=active\|overdue\|returned` |
| GET | `/borrow/dashboard` | USER |
| GET | `/borrow/{id}` | USER (own), staff |
| POST | `/borrow/issue` | staff `{email, bookId}` |
| POST | `/borrow/return` | staff `{email, bookId, returnCondition, lost?}` — returns Fine Summary |

### Fines `/fines`

| Method | Path | Access |
|---|---|---|
| GET | `/fines?search&type&paid&page&size` | USER, staff |
| GET | `/fines/{id}` | USER (own), staff |
| GET | `/fines/by-borrow/{borrowId}` | USER, staff |
| POST | `/fines/collect/{borrowId}` | staff — marks all unpaid fines of the borrow paid |

### Reservations `/reservations`

| Method | Path | Access |
|---|---|---|
| GET | `/reservations?search&status&page&size` | USER (own), staff |
| POST | `/reservations` | USER `{bookId}` |
| PUT | `/reservations/{id}/cancel` | USER (own) |
| PUT | `/reservations/{id}/status` | staff `{status}` — librarian FULFILLED or CANCELLED; assistant CANCELLED only. RESERVED cannot be set manually. |

### Subscriptions `/subscriptions`

| Method | Path | Access |
|---|---|---|
| GET | `/subscriptions/me` | USER |
| GET | `/subscriptions?search&plan&status&page&size` | LIBRARIAN |
| PUT | `/subscriptions/{userId}` | LIBRARIAN `{plan}` — resets expiry +365 days and ACTIVE |

### Orders `/order`

| Method | Path | Access |
|---|---|---|
| GET | `/order?search&status&page&size` | ADMIN (all), SUPPLIER (own) |
| POST | `/order` | ADMIN `{supplierId, items[]}` |
| GET | `/order/{id}` | ADMIN, assigned SUPPLIER |
| PUT | `/order/{id}/save` | SUPPLIER — draft qty/price while PENDING |
| PUT | `/order/{id}/process` | SUPPLIER — PENDING → PROCESSED |
| PUT | `/order/{id}/deliver` | SUPPLIER — PROCESSED → DELIVERED |
| PUT | `/order/{id}/confirm` | ADMIN — DELIVERED → CONFIRMED and inventory update |

### Activity logs `/activity-logs`

| Method | Path | Access |
|---|---|---|
| GET | `/activity-logs?module&action&status&from&to&q&limit&page&size` | ADMIN all; LIBRARIAN BOOK+SUBSCRIPTION; ASSISTANT BOOK |
| GET | `/activity-logs/{id}` | same visibility rules |

### Backups `/backups`

| Method | Path | Access |
|---|---|---|
| GET | `/backups?search&status&sort&page&size` | ADMIN |
| POST | `/backups` | ADMIN |
| POST | `/backups/{id}/restore` | ADMIN `{mode: REPLACE\|MERGE}` |
| DELETE | `/backups/{id}` | ADMIN |

### Dashboard

| Method | Path | Access |
|---|---|---|
| GET | `/dashboard/admin` | ADMIN |

## Seed data

On first startup, if `admin@lms.com` does not exist, the seeder creates:

- The six default accounts above
- `BASIC` subscriptions for both members
- 25 catalog books, including The Alchemist, 1984, Clean Code, and Introduction to Algorithms
- 1 to 5 copies per book
- An active loan of The Alchemist to `user1`
- An overdue loan of 1984 to `user2`, with an unpaid overdue fine of PKR 40
- A reserved hold of To Kill a Mockingbird for `user1`
- One order in each status: `PENDING`, `PROCESSED`, `DELIVERED`, `CONFIRMED`
- Seed activity log entries

Seeding is idempotent. Restarting the API does not duplicate this data.

## Security

- Passwords are hashed with BCrypt cost 12.
- The JWT is stored only in the `token` cookie: HTTP-only, `SameSite=Lax`, path `/`. `PROD=true` also sets `Secure`.
- Sessions are stateless. CSRF protection is off because auth is a SameSite cookie on a credentialed SPA.
- Each token carries the current `authEpoch`. A backup restore increments the epoch and signs everyone out.
- OTP and reset tokens are stored hashed with SHA-256, or encrypted with AES-256-GCM when `TOKEN_AES_KEY` is set.
- CORS allows `FRONTEND_URL` and its `localhost` / `127.0.0.1` counterpart, with credentials.
- Method-level role checks run in services. The UI also hides pages a role cannot open.
- `.env` is gitignored. Do not commit real SMTP passwords or JWT secrets.

The startup warning about a generated Spring Security password is unused. This API authenticates with its own JWT cookie flow.

## Email

When `SMTP_USER` and `SMTP_PASS` are set, the API sends:

- Registration OTP
- Password reset link
- Reservation-ready notice
- Due-soon reminder

When those values are blank, the same message bodies are written to the API console. For local demos, watch the `mvn spring-boot:run` terminal after signup or forgot-password.

Gmail typically needs an app password.

## Tests

```bash
cd server
mvn test
```

The suite includes validation tests, auth tests, circulation and admin rule tests, and an integration test. Integration tests use embedded MongoDB (Flapdoodle) and do not need a running `lms-mongo` container.

## Troubleshooting

**`Port 8080 was already in use`**  
Another API process is already running. Either use the existing API, or stop it and start again.

```bash
ss -ltnp | grep 8080
```

**API fails with a MongoDB connection error**  
Start MongoDB first and confirm port 27017 is listening.

```bash
ss -ltnp | grep 27017
podman start lms-mongo
```

**UI loads but login fails**  
Confirm the API is up on 8080, then open the UI at `http://127.0.0.1:5173` or `http://localhost:5173`. Both origins are allowed.

**Signup or reset appears to do nothing**  
With empty SMTP settings, the OTP or reset link is printed in the API terminal.

**`java-21-openjdk-devel` is not found**  
Install any JDK 21+ package available on the machine, including JDK 25, and make sure `java` and `javac` are on `PATH`.

**Maven or npm cannot download packages**  
The first `mvn spring-boot:run` and `npm install` need network access.

**Docker Compose does not start**  
If the Docker daemon is down, run MongoDB with Podman and start the API and UI locally.

## Assumptions

1. The source document mixes C#/WPF/WCF language. The implementation follows the master prompt: Java 21 + Spring Boot REST + React.
2. Spring Boot 3.5.16 is used because it satisfies "3.3+" and runs on the available JDK. Language level remains Java 21.
3. Condition levels are integers 1–4. New copies default to 4.
4. ISBN is optional and auto-generated as a unique 13-digit value when omitted.
5. Passwords are BCrypt cost 12. OTP and reset tokens are SHA-256 hashed at rest, or AES-256-GCM encrypted when `TOKEN_AES_KEY` is set.
6. Subscription plans are BASIC / STANDARD / PREMIUM as specified in the master prompt.
7. Fine currency label is PKR. Rates come from environment variables.
8. CSRF is disabled because authentication is a SameSite=Lax HTTP-only cookie on a credentialed SPA; `PROD=true` also sets Secure.
9. Staff identify members by email and books by Mongo book id.
10. A held reservation copy is marked `UNAVAILABLE` with `reservedForUserId`. Librarian FULFILLED keeps that hold until the book is issued.
11. Returning a book as lost is supported with `lost: true` on the return payload; otherwise a normal return is processed.
12. `/memberships` lists member accounts for staff. `/subscriptions` manages plans.
13. Backup MERGE inserts documents whose `_id` is not already present and leaves existing documents unchanged. REPLACE wipes operational collections then loads the snapshot. Either restore increments `authEpoch`.
14. Activity log `limit` defaults to 100 and is capped at 1000. Librarian sees BOOK and SUBSCRIPTION; assistant sees BOOK.
15. When SMTP credentials are missing, email bodies (OTP, reset links, reservation-ready, due-soon) are written to the server console.
16. Docker Compose is the documented multi-container path. Local development can use Podman/Mongo plus `mvn spring-boot:run` and `npm run dev`.
17. Partial unique indexes on active borrows are created at startup: one active loan per copy, and one active loan per user+book.
18. Deleting a user converts active borrows to LOST and creates LOST fines before the account is removed.
19. Confirming a delivered order matches inventory by normalized title+author; otherwise a new book is created. New copies default to condition 4, section General, shelf A1.
20. The Vite dev server proxies `/api` to `http://localhost:8080` so the cookie stays first-party during local development.

## Requirement coverage

| Requirement group | Implementation |
|---|---|
| Stack, layering, env, CORS | `server/pom.xml`, `application.yml`, `config/SecurityConfig.java`, `.env.example` |
| Models, enums, indexes | `server/src/main/java/com/uet/lms/model/*`, `config/MongoIndexConfig.java` |
| Response envelope and errors | `dto/ApiResponse.java`, `exception/GlobalExceptionHandler.java` |
| ActivityLogger | `util/ActivityLogger.java` |
| JWT cookie, epoch, active/verified, RBAC | `security/*`, `config/SecurityConfig.java`, `service/SystemStateService.java` |
| Auth, OTP, reset, credentials | `service/AuthService.java`, `controller/AuthController.java`, `service/EmailService.java` |
| Catalog and copies | `service/BookService.java`, `controller/BookController.java` |
| Subscriptions | `service/SubscriptionService.java`, `model/PlanType.java` |
| Borrow / return / fine summary | `service/BorrowService.java`, `service/FineService.java` |
| Reservations + FIFO | `service/ReservationService.java` |
| Scheduler | `scheduler/MaintenanceScheduler.java`, `service/MaintenanceService.java` |
| Orders and inventory confirm | `service/OrderService.java` |
| Users admin | `service/UserService.java` |
| Activity log query/RBAC | `service/ActivityLogService.java` |
| Backups / restore / epoch | `service/BackupService.java` |
| Seed data | `config/DataSeeder.java` |
| Frontend shell, theme, guards | `client/src/App.jsx`, `layouts/*`, `components/ui.jsx` |
| Role pages | `client/src/pages/**` |
| Unit tests for business rules | `server/src/test/java/com/uet/lms/*RulesTest.java`, `AuthServiceTest.java`, `ValidationHelperTest.java` |
| Integration tests | `server/src/test/java/com/uet/lms/LmsIntegrationTest.java` |
| Docker / docs | `docker-compose.yml`, `README.md` |
