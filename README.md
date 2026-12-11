# NotkaTea

**NotkaTea** (https://notka-teas.store) is the online shop for handmade teas, herbs, jams and pickled
mushrooms. Visitors browse the catalog, order with delivery across Ukraine and abroad, and read the blog;
the owner runs the shop from an admin panel.

The whole shop is one Spring Boot application (a modular monolith) with server-rendered pages.

## Features

### For visitors
- **Catalog** by category (teas, herbs, jams, mushrooms, other), sorting by name and price, and a
  search that tolerates typos in Ukrainian and English. "Show more" loads the next cards in place.
- **Two languages**: Ukrainian (default) and English. Prices are in hryvnias on Ukrainian pages and in
  euros on English ones.
- **Cart and checkout**: anyone can fill the cart; ordering needs an account. An e-mail with the order
  summary goes to the customer and the shop.
- **Account**: registration with e-mail confirmation, password reset, personal details, a saved delivery
  address and the order history.
- **Blog** with posts, an "About me" page and a contact form (rate limited).
- **Payment and delivery** information page.
- Works on phones from 320 px wide.

### For the admin
- Products: add, edit, hide and restore, with photos; search and sort the list.
- Orders: all orders and the ones in progress, with status changes.
- Users: edit account, personal and address details, change role or block an account
  (an admin cannot change their own role or status).
- Blog: write and edit posts and the "About me" page.
- **Google Sheet sync**: saving a product updates its row in the shop's Google Sheet (matched by name) and
  its photos in the Google Drive folder; the admin panel can also import all products from the sheet.

## Technology
- **Java 25**, **Spring Boot 4.2** (Spring MVC, Security, Data JPA, Validation, Mail, Actuator),
  virtual threads
- **Thymeleaf** pages with **htmx**, one hand-written stylesheet (`static/css/notka.css`) and
  self-hosted fonts (Manrope, Cormorant Garamond)
- **PostgreSQL 17** with `pg_trgm` search, **Flyway** migrations (`src/main/resources/db/migration`)
- **MapStruct**, **Lombok**
- Google Sheets and Drive APIs (service account)
- Tests: JUnit 5, Spring MockMvc, **Testcontainers** (a real PostgreSQL in Docker)
- Prometheus metrics; Docker image built from the `Dockerfile`

Photos are stored in the database. Pages ask for copies sized for where a photo is shown
(`/image/{id}?w=480`); each copy is made once and kept in the database. Static files are served with a
content hash in their names and cached for a year.

## Project structure
Packages under `src/main/java/com/leka/teashop`:

| Package        | What it does                                                        |
|----------------|---------------------------------------------------------------------|
| `catalog`      | products, catalog pages, admin product pages                        |
| `ordering`     | cart (kept in the session), checkout, orders                        |
| `account`      | users, registration, password reset, delivery addresses             |
| `admin`        | admin panel, user and order management                              |
| `blog`         | posts, "About me", contact form                                     |
| `content`      | payment and delivery page                                           |
| `media`        | stored photos and their resized copies                              |
| `notification` | e-mails, sent asynchronously after events                           |
| `integration`  | Google Sheet and Drive sync and import                              |
| `security`     | sign-in, access rules                                               |
| `config`       | language, web and layout settings                                   |
| `common`       | shared helpers (paging, Ukrainian/English texts, error pages)       |

Templates are in `src/main/resources/templates`, texts in `src/main/resources/language`
(`*_uk.properties` for Ukrainian, the base files for English).

## Running locally
Needs JDK 25 and Docker.

```bash
docker compose up -d                                        # PostgreSQL on localhost:5433
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev       # the shop on http://localhost:8080
```

Flyway creates the schema on the first start. The `dev` profile turns off template caching, shows SQL
and reads optional settings from a `.env` file in the project folder (see the table below).
Without Google settings the sync is switched off; without mail settings e-mails are not sent.

## Tests
```bash
./mvnw verify
```
Docker must be running: the integration tests start their own PostgreSQL with Testcontainers.

## Configuration
Settings come from environment variables; the defaults suit local development.

| Variable                                         | Purpose                                                   |
|--------------------------------------------------|-----------------------------------------------------------|
| `SPRING_PROFILES_ACTIVE`                         | `dev` locally, `prod` on the server                       |
| `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD` | PostgreSQL connection                                 |
| `APP_BASE_URL`                                   | the site's address, used in e-mail links                  |
| `EMAIL_USERNAME`, `EMAIL_PASSWORD`               | Gmail account and app password for sending e-mails        |
| `EMAIL_ADMIN`                                    | where new-order notifications go                          |
| `GOOGLE_CREDENTIALS_FILE`                        | service account key file; leave empty to turn the sync off |
| `GOOGLE_SHEET_ID`, `GOOGLE_FOLDER_ID`, `GOOGLE_SHEET_RANGE` | the product sheet, the photo folder and the sheet range |
| `CONTACT_TRIES_THRESHOLD`                        | blog contact form messages allowed per hour               |
| `MANAGEMENT_PORT`                                | actuator port (default 8081)                              |

## Deployment
The production stack is in `integration/uahosting`: the shop, PostgreSQL and nginx (HTTPS with
Let's Encrypt certificates) in Docker Compose. Only nginx is reachable from outside. Copy
`.env.example` to `.env` next to the compose file on the server and fill it in.

The shop listens on port 8080; health checks and Prometheus metrics are on port 8081, which nginx
does not expose. `prometheus/` has a Prometheus and Grafana setup with JVM and request dashboards.

CI runs on GitHub Actions (`.github/workflows/deploy.yml`) and builds and tests every change.
