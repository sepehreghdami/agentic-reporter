# Agentic Reporter

The owner of a café or a restaurant asks a question in their own words, for example *"How much did we sell yesterday?"* or *"Why were sales lower last week?"*. An AI model finds out which figures are needed, gets them through a small set of tools, and answers with text, tables and charts. It only ever sees the data of the business that asks.

Built with Java 21, Spring Boot 4, Spring AI 2 and PostgreSQL 17. The design with all its reasons is in [docs/DESIGN.md](docs/DESIGN.md).

## How it works in short

```
question ──► quick question or stored answer? ──► answer without the model
                      │ no
                      ▼
             one model in a loop ◄──────────────┐
                      │ chooses a tool          │ result or a clear error
                      ▼                         │
   ready-made reports · guarded SQL · calculate · chart · ask the owner · report missing data
                      │
                      ▼
   PostgreSQL behind a lock: row level security + a signed access card for every query
                      │
                      ▼
        every number of the answer is checked against the results ──► text, tables, charts
```

- **The model decides, the code protects.** The model never gets a database connection, a tenant number or a password. The application puts the business and the role into every call.
- **Ready-made reports** are the same Java use cases that the REST API calls. Their answers are labelled as checked reports.
- **Free questions** go through SQL that the model writes. It may read five views only, one SELECT at a time, with limits for time, rows and cost. A switch turns this off (`reporter.sql.enabled`, or per business in the table `tenant`). The model then says what is missing, and a ticket is opened.
- **Large results** stay on the server. The model sees the first 20 rows, the owner sees all of them page by page and as an Excel file.

**State.** Everything described here is built and tested with a scripted model. A small real model has answered ten questions with the right figures. There was no larger test of the answers and no load test. [Section 23 of the design](docs/DESIGN.md#23-what-has-been-tried) has the details.

## Start it

You need Java 21 and Docker. On Windows, write `.\mvnw` instead of `./mvnw`.

1. Start the database. It listens on port 5433 of this computer only.

   ```
   docker compose up -d
   ```

2. For questions that need the model, put a key into an environment variable. Without a key everything else works: the reports, the quick questions, the web page.

   | Key of | Variable | Profiles in step 3 | Model |
   |---|---|---|---|
   | Anthropic | `ANTHROPIC_API_KEY` | `dev` | Claude Sonnet 5.6 |
   | OpenRouter | `OPENROUTER_API_KEY` | `dev,openrouter` | GPT-6 Luna, about twenty times cheaper |

3. Start the application. The first start creates the tables and fills them with one year of mock data for five businesses.

   ```
   ./mvnw spring-boot:run "-Dspring-boot.run.profiles=dev"
   ```

4. Open <http://localhost:8080> and choose a user at the top of the page.

**In IntelliJ.** Run or debug the class `AgenticReporterApplication` with the VM option `-Dspring.profiles.active=dev` (or `dev,openrouter`) and the key as an environment variable of the run configuration. This is the same as step 3.

**Behind a proxy.** Java does not read the variable `HTTPS_PROXY`. Add the VM options `-Dhttps.proxyHost=... -Dhttps.proxyPort=...`. In step 3 they go into `"-Dspring-boot.run.jvmArguments=..."`.

**A look into the database.** Connect any PostgreSQL client to `localhost`, port 5433, database `reporter`, user `postgres`. The password for development stands in [compose.yaml](compose.yaml). The business tables are in the schema `public`. The views of the model in the schema `ai` are empty for every client: they show rows only to a connection with a signed access card.

In development the clock stands still at 22 December 2026, 9:30, so that "yesterday" always means the same day. The settings are in [application.yml](src/main/resources/application.yml), [application-dev.yml](src/main/resources/application-dev.yml) and [application-openrouter.yml](src/main/resources/application-openrouter.yml).

### The mock businesses

| Login | Business | What is special |
|---|---|---|
| `cafe-one-owner` | Café One | one branch, Persian calendar |
| `restaurant-two-owner` | Restaurant Two | two branches, and planted events that a good answer to "why" should find |
| `restaurant-two-central` | the same restaurant | a manager who sees one branch and no costs |
| `night-grill-owner` | Night Grill | open until two o'clock at night, so a business day ends after midnight |
| `green-bowl-owner` | Green Bowl | three quarters of the orders are delivered |
| `two-ovens-owner` | Two Ovens | English, euro, another time zone, a café and a bakery |
| `staff` | our own people | only `/api/v1/admin/**`, no business data |

The profile `dev` has a login without a password (`POST /api/v1/dev/token`). It does not exist in other profiles. There the application accepts only tokens of the ERP (`spring.security.oauth2.resourceserver.jwt.issuer-uri`).

## The API

```
POST /api/v1/questions                      ask, answers at once with a run id
GET  /api/v1/runs/{id}/events               the progress and the answer as server-sent events
GET  /api/v1/runs/{id}                      the same as one JSON document
GET  /api/v1/runs/{id}/steps                how the answer was calculated
GET  /api/v1/runs/{id}/results/{r}?page=0   the rows of a table, also as .xlsx
POST /api/v1/runs/{id}/cancel | feedback
GET  /api/v1/quick-questions | conversations | me
GET  /api/v1/reports/...                    the ready-made reports without AI
GET  /api/v1/admin/gaps | runs              for our own people: missing features, answers with a bad rating
```

## The code

| Package | Content |
|---|---|
| `agent` | the loop, the tools, the guide for the model, the budget of a question |
| `answer` | reading the model's answer, checking its numbers, building blocks |
| `questions` | asking, running, stored answers, quick questions, events |
| `conversation` | the tables of conversations, runs and steps |
| `limits` | who may ask how much |
| `reports`, `results` | running a report, storing and exporting rows |
| `sql` | the guard for queries of the model |
| `data` | the lock on the data: access cards and the only way to business data |
| `identity` | login, the user and what this user may see |
| `calendar` | Gregorian and Persian calendar |
| `gaps`, `admin` | tickets for missing features, the review by our own people |
| `pack.restaurant` | everything that knows about restaurants: reports, views, terms, mock data |

Only `pack.restaurant` knows the business. Another kind of business brings another package. A test ([ArchitectureTest](src/test/java/com/agenticreporter/architecture/ArchitectureTest.java)) keeps it that way.

## Tests

```
./mvnw verify
```

The integration tests start their own PostgreSQL with Testcontainers. A scripted model takes the place of the real one, so the tests need no key and cost nothing. They cover, among other things, attacks on the access lock, queries that the guard must refuse, wrong numbers in an answer, limits, and cancelling.
