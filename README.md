# Java Agentic Database Reporter

[🇮🇷 نسخه فارسی (Persian README)](README.fa.md)

**A worked example of how a business that already has a backend can add an AI reporter to it, and keep cost and effort low by reusing what is already there.**

Your system is running. It has a database, use cases and perhaps a REST API. Now people want to ask it *"How much did we sell yesterday?"* or *"Why were sales lower last week?"* and get an answer with text, tables and charts. This project shows one complete way to add that in Java, without writing your reports a second time.

Every question goes through these steps in order and stops at the first one that can answer it:

1. **A ready answer.** Frequent questions go straight to a ready-made report. No model is called, so there is no model to pay for.
2. **A use case that already exists.** For other questions, a model chooses among the use cases of the backend. They are its tools.
3. **A query on the views.** Only if there is no ready answer and no use case fits, the model writes a query. It reaches a few read-only views, never the tables.

**The project is not made for one kind of business.** We explain it with a café, and the sample data belongs to small shops. Only one package knows what is sold, and you replace it with your own.

Built with Java 21, Spring Boot 4, Spring AI 2 and PostgreSQL 17.

> **This is a learning project.** It shows one complete answer and the reason for each decision. Your business has its own needs, so use it to find your own approach, not as a recipe. [Finding your own approach](#finding-your-own-approach) names our assumptions and other ways to go.

<img src="docs/images/demo-en.gif" width="760" alt="Animation of the web page in five steps: the top 3 products of last month as a sentence and a table, the steps behind that answer, the daily sales as a line chart, both branches as a bar chart for the owner, and the same question asked by a branch manager, who sees only their own branch">

*The web page with a sample shop, half a minute without sound. The dark line at the bottom was added for the video. All of these questions end at step 1: a ready answer, without a model and without a key.*

| | |
|---|---|
| **Reuses your backend** | The REST API and the assistant call the same use cases. A report is written once and has one definition |
| **Ready answers first** | Frequent questions need no model. A repeated question gets its earlier answer again, if that came from reports and the data has not changed |
| **Queries last** | Free SQL is the last step, for questions that nobody has foreseen. One switch turns it off |
| **Safe by construction** | The model never gets a connection, a password or a tenant id. Row-level security, a signed access card per query, a read-only database user and an SQL parser stand between the model and the data |
| **Checked numbers** | Every amount in an answer must stand in a query result. If not, the answer is not shown |
| **Bounded** | Limits for time, tokens, tool calls and dollars per question, per user and per tenant |
| **Fits other domains** | The domain (here a shop) is one replaceable package. A test keeps the core free of it |
| **Runs without a key** | Reports, frequent questions, the web page and all tests work without a model |

## Contents

- [Where it saves money and time](#where-it-saves-money-and-time)
- [Architecture and data flow](#architecture-and-data-flow)
- [Finding your own approach](#finding-your-own-approach)
- [Quickstart](#quickstart)
- [Configuration](#configuration)
- [Development and maintenance](#development-and-maintenance)
  - [How to extend the schema](#how-to-extend-the-schema)
  - [How to add custom agent tools](#how-to-add-custom-agent-tools)
  - [Using another domain](#using-another-domain)
  - [Tests](#tests)
- [Production readiness](#production-readiness)
- [API](#api)
- [State of the project](#state-of-the-project)
- [License](#license)

## Where it saves money and time

Example: a café with two branches. Its ordering system already has a use case that reports sales per day, branch or channel.

| The owner asks | Who answers | What the model does | What you build |
|---|---|---|---|
| *How much did we sell yesterday?* | **1. A ready answer.** The question is on the list of frequent questions | Nothing, it is not called | One row for each language in the table `quick_question`: the wordings, the report and a sentence |
| *Compare our branches, last week with the week before* | **2. The use case for sales** | Chooses the use case, fills in the period and the grouping, writes the answer | A small tool class that calls the use case |
| *What do people often buy together with a coffee?* | **3. A query on the views.** There is no ready answer, and no use case knows this | Writes one `SELECT`, corrects it if it fails, writes the answer | The views and their description, once for all questions |

The steps are the same for a clinic, a hotel or a warehouse. Only the use cases and the views are different.

**What keeps this order.** Java looks for a ready answer before it calls a model. After that the model decides, and its [guide](src/main/resources/guide/guide.md) tells it to use the ready-made reports first. For a hard question such as "why", it can combine several reports and queries. You can see where the figures come from: figures from use cases are labelled *certified*, those from its own queries *computed*.

**Questions can move up.** If the model writes the same kind of query again and again, `GET /api/v1/admin/gaps` shows it. Then a use case is missing. Build it, and the next question of this kind ends at step 2. If everybody asks it, make it a ready answer.

**Your use cases take the place of ours.** The six in [pack.shop.report](src/main/java/com/agenticreporter/pack/shop/report) stand for those that your backend already has. A tool class connects one of them to the model: it passes on the user from the login and returns the result as rows and columns. [How to add custom agent tools](#how-to-add-custom-agent-tools) shows a complete one.

**We have not measured the saving.** It is certain that a ready answer needs no call to a model. How much you save in total depends on how many of your questions end at step 1 or 2. The table `run` holds the cost and the time of every question, so you can measure it for your business.

## Architecture and data flow

```mermaid
flowchart TD
    q(["User query"]) --> pre{"Quick question or<br/>stored answer?"}
    pre -->|yes| report["<b>Step 1: ready answer</b><br/>no model needed"]
    pre -->|no| context["<b>Schema context and prompt assembly</b><br/>guide, five views, definitions,<br/>names, table of dates"]
    context --> model["<b>LLM tool calling</b><br/>chooses the next step"]
    model -->|"tool call"| gate["Tool gate<br/>budget, strict input, step log"]
    gate -->|"first choice"| usecase["<b>Step 2: existing use case</b><br/>the same Java class as<br/>behind the REST API"]
    gate -->|"only if no use case fits"| guard["<b>Step 3: query on the views</b><br/>SQL parser with allow lists"]
    usecase --> db[("<b>SQL execution</b><br/>signed access card, read-only user,<br/>views, row-level security, 5 s")]
    guard --> db
    db -->|"first 20 rows and notes"| model
    guard -.->|"error that says what to change"| model
    db -.->|"SQL error, timeout"| model
    db --> store["Result store<br/>complete rows"]
    model -->|"text"| check["<b>Natural language synthesis</b><br/>number check, language check"]
    check -.->|"one second chance"| model
    check --> answer(["User response<br/>text, tables, charts, Excel"])
    store --> answer
    report --> answer
```

A ready answer goes straight from the question to the response. For everything else the bold steps are the pipeline: **User Query → Schema Context & Prompt Assembly → LLM Tool Calling → Existing Use Case, or else a Checked Query → SQL Execution → Natural Language Synthesis → User Response**. The middle of it is a loop. The model looks at each result and decides on the next step, until it can answer.

### Key decisions

**Use what is there, query last.** Reports are ordinary use cases that know nothing about AI. The REST API and the tools call the same Java classes, so a page and the assistant cannot disagree about what "sales" means. Free SQL is only the way out for questions that no use case covers.

**The model decides, the code protects.** A model can only write text. Java reads the text and decides what to run. So everything that code decides can be guaranteed, and nothing depends on the model obeying its prompt.

**Schema context: views instead of tables.** The model sees five views with speaking names, not the tables behind them. Joins, calendars and the handling of cancelled orders are already inside. The prompt holds columns and definitions, but no product names: the model looks those up. So the prompt does not grow with the data. Results are cut as well: the model gets the first 20 rows, and the complete result stays on the server for tables and Excel.

**SQL injection prevention: five independent layers.**

| Layer | What it does | Where |
|---|---|---|
| 1. Parser | Accepts one `SELECT` on listed views with listed functions, and writes it out again from the parsed form | [SqlGuard](src/main/java/com/agenticreporter/sql/SqlGuard.java) |
| 2. Entrance | The SQL is a *parameter* of a database function that accepts exactly one `SELECT` | [V3__views.sql](src/main/resources/db/migration/V3__views.sql) |
| 3. Rights | The database user can read views and nothing else, in a read-only transaction | [00_roles.sql](database/init/00_roles.sql) |
| 4. Row-level security | Without a signed card, valid for 60 seconds, every view is empty | [V2__lock.sql](src/main/resources/db/migration/V2__lock.sql) |
| 5. Limits | Time, rows, bytes, temporary files, memory | [application.yml](src/main/resources/application.yml), [compose.yaml](compose.yaml) |

**Failed SQL goes back into the loop.** A tool never throws an exception at the model. It returns an error such as `column "colour" does not exist` or `There is no product named Wireles mouse. Close: Wireless mouse`. The model corrects itself with its next step. There is no separate retry counter, because every new try uses the same budget.

**A wrong number is worse than a dry answer.** If a number in the text stands in no result, the model gets one more chance. After that the user sees the tables without the text.

[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) explains every part and its reasons.

## Finding your own approach

We assumed that the business is already there: its system runs, its data is in PostgreSQL, and many customers share that database. The question was how to add AI to it with the best quality and the least waste. This repository is the answer we came to **under these assumptions**. For your business there may well be a better one.

Every step in the diagram above is an abstraction: a job that has to be done, and one way of doing it. The job usually stays. The way can change.

### Questions to ask yourself first

| Question | What we assumed | If it is different for you |
|---|---|---|
| Which use cases does your system already have? | A few reports with good filters, which the REST API uses as well | If there are none, begin with the views, and build a use case for each kind of question that comes again and again |
| What do people really ask? | A few common questions and many unexpected ones | If twenty questions cover nearly everything, ready-made reports behind buttons may be enough, without a model |
| How much extra load can the main system take? | Small, limited queries are fine | Let the assistant read from a copy, see the example below |
| Who else needs the same figures? | Only this assistant and its REST API | If dashboards and spreadsheets need them too, define "sales" once in a semantic layer, and let the tools ask that layer |
| How strictly must customers be separated? | They share tables, and row-level security separates them | A database for each customer separates more strongly, but is more work to operate |
| May data leave your servers? | The provider of the model may see names of products, branches and employees, and up to 20 rows per result | Run an open model on your own servers, and test first whether it uses the tools well enough |
| Where do people want to ask? | On a page of its own | Build the REST API into the application they already use, or offer the tools over MCP to an assistant they already have |
| What does a wrong figure cost? | Much, so we show no text rather than a wrong number | If the figures go into the tax return, switch free SQL off with `reporter.sql.enabled` |

### Example: take the load off the main system

By default the assistant reads from the same PostgreSQL that the shop works with. The limits for time, rows and parallel questions keep that load small, but they do not remove it. If that is too much for your system, separate the two:

| Where the assistant reads | How fresh the data is | What changes in this project |
|---|---|---|
| The main database (as here) | Always current | Nothing |
| A read replica of it | Usually seconds behind | Set `REPORTS_DB_URL`. Views, users and row-level security come along with the replica |
| A second PostgreSQL only for reports, filled by logical replication or a scheduled job | Seconds to a day behind, depending on how you fill it | Set `REPORTS_DB_URL`, and create the views, users and row-level security there too. Copy `card.secret` as well: the main database signs the access card, the second one checks it. In return you can store the data in a form that suits reports, such as totals per day |
| A data warehouse or lakehouse | Often minutes to a day behind | More work. [LockedDatabase](src/main/java/com/agenticreporter/data/LockedDatabase.java) and the lock use features of PostgreSQL, so you need the row filters of the new system. The SQL of the reports and the list of functions in the guard must fit its dialect. The loop, the budget, the number check, the stored results and the page stay |

We have tested only the first row.

**Watch out for old data.** With a copy that is filled every night, "How much did we sell today?" gives a number that is far too small. The number check does not notice it, because the number does stand in a result. So the model and the user must know where the data ends. The place for this is `dataUntil` in [DataTime](src/main/java/com/agenticreporter/reports/DataTime.java). Here it returns the current time, because there is only one database. With a copy, return the time of the last update, and show the day as well: the texts that use it show only the time of day.

Begin with the simplest way that fits, and change it when measurements show that you must.

### What we would keep in every variant

- The model decides, the code protects.
- The user and the tenant come from the login, never from the text of the model.
- Every number in an answer comes from a result, not from the memory of the model.
- Every question has limits, and every step is recorded.

Which variant is better for you is decided by real questions with known answers. Collect them early. This repository does not have such a collection yet.

Have you found a better way for your case? [Open an issue](https://github.com/sepehreghdami/agentic-reporter/issues) and tell us about it.

## Quickstart

### You need

| | |
|---|---|
| JDK 21 | `java -version` |
| Docker with Compose | for PostgreSQL 17, also for the integration tests |
| Maven | nothing to install, the wrapper `mvnw` is included |
| A key for a model (optional) | [Anthropic](https://platform.claude.com/) or [OpenRouter](https://openrouter.ai/) |

On Windows, write `.\mvnw` instead of `./mvnw`.

### Run it

1. Copy the settings and change the two passwords in the new file. Git ignores `.env`.

   ```bash
   cp .env.example .env
   ```

2. Start the database. It listens on port 5433 of this computer only.

   ```bash
   docker compose up -d
   ```

3. Start the application. The first start creates the tables and fills them with one year of sample data.

   ```bash
   ./mvnw spring-boot:run "-Dspring-boot.run.profiles=dev"
   ```

4. Open <http://localhost:8080> and choose the user `gadget-shop-owner`.

### Try it

These questions work **without a key**, because a ready-made report answers them:

- *What were the top 3 selling products last month?*
- *How much did we sell yesterday?*
- *How much did we sell last week?*

These need a model:

- *Why were sales lower last week?*
- *Which products are often bought together with the action camera?*
- *Show me the sales per hour in December, website against app.*
- *Which employee has the most cancelled orders since November?*
- *How many headphones are left in stock?* (The data is not there. The assistant says so and opens a ticket.)

For them, put a key into `.env` and start again:

| Provider | Variable in `.env` | Profiles in step 3 | Model |
|---|---|---|---|
| Anthropic | `ANTHROPIC_API_KEY` | `dev` | Claude Sonnet 5.6 |
| OpenRouter | `OPENROUTER_API_KEY` | `dev,openrouter` | GPT-6 Luna, much cheaper |

In development the clock stands still on 22 December 2026, so "yesterday" always means the same day.

### The sample shops

| Login | Shop | What it tests |
|---|---|---|
| `gadget-shop-owner` | Gadget Shop | Two branches, euro, and [planted events](docs/ARCHITECTURE.md#sample-data) that a good answer to "why" should find |
| `gadget-shop-central` | the same shop | A manager who sees one branch and no costs |
| `bookshop-one-owner` | کتاب‌فروشی یک | Persian language and Persian calendar |
| `night-shop-owner` | فروشگاه شب | Open until two o'clock at night, so a business day ends after midnight |
| `green-basket-owner` | سبد سبز | Most orders come from the app |
| `twin-outlets-owner` | Twin Outlets | Dollar, New York time, a week that begins on Sunday |
| `staff` | our own people | Only `/api/v1/admin/**`, no business data |

### If something does not work

- **Port 5433 or 8080 is taken.** Change `POSTGRES_PORT` in `.env`, or start with `"-Dspring-boot.run.arguments=--server.port=8081"`.
- **"password authentication failed".** The passwords are set when the database volume is created. After a change in `.env` the volume must be made again: `docker compose down -v`. This deletes the development database.
- **Behind a proxy.** Java does not read `HTTPS_PROXY`. Add `"-Dspring-boot.run.jvmArguments=-Dhttps.proxyHost=... -Dhttps.proxyPort=..."`.
- **IntelliJ.** Run `AgenticReporterApplication` with the active profile `dev` and the project folder as the working directory, so that it finds `.env`.

## Configuration

Secrets come from the environment only. The profile `dev` also reads `.env`.

| Variable | Used by | Meaning |
|---|---|---|
| `POSTGRES_PASSWORD` | compose | Administrator of the development database |
| `REPORTER_DB_PASSWORD` | compose, `dev` | One password for all database users in development |
| `POSTGRES_PORT` | compose, `dev` | Port on this computer, 5433 by default |
| `ANTHROPIC_API_KEY` | all | Key for the default model |
| `OPENROUTER_API_KEY` | `openrouter` | Key for the cheaper model |
| `DEV_LOGIN_KEY` | `dev` | Signs the development login. Empty means a new key at every start |
| `DB_URL`, `REPORTS_DB_URL` | production | The database, and optionally [another one for reports](#example-take-the-load-off-the-main-system) |
| `DB_OWNER_PASSWORD`, `DB_APP_PASSWORD`, `DB_AI_PASSWORD`, `DB_AI_BASIC_PASSWORD` | production | One password per database user |
| `SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUER_URI` | production | Who signs the login tokens |

All limits, the model and its price stand in [application.yml](src/main/resources/application.yml) with a comment. The most important switch is `reporter.sql.enabled`: without free SQL the model can only use the ready-made reports and simple queries that Java builds.

## Development and maintenance

| Package | Content |
|---|---|
| `agent` | The loop, the tools, the guide, the budget. Start reading at [ReportAgent](src/main/java/com/agenticreporter/agent/ReportAgent.java) |
| `sql`, `data` | The guard for SQL, and the only way to business data |
| `answer`, `results` | Checking the text, storing and exporting complete results |
| `questions`, `conversation` | Runs in the background, progress, stored answers, history |
| `reports` | Building blocks of ready-made reports |
| `identity`, `limits`, `gaps`, `admin`, `calendar` | Who asks, how much, what is missing, review, calendars |
| `pack.shop` | **Everything about shops:** reports, views, definitions, sample data |

### How to extend the schema

The model sees only what you write down for it. Example: product reviews.

**1. Table, protection and view** in a new migration `V7__reviews.sql`. The two `ROW LEVEL SECURITY` lines are what separates the tenants. Never leave them out.

```sql
CREATE TABLE product_review (
    id         bigint   GENERATED BY DEFAULT AS IDENTITY,
    tenant_id  bigint   NOT NULL,
    branch_id  bigint   NOT NULL,
    product_id bigint   NOT NULL,
    written_on date     NOT NULL,
    stars      smallint NOT NULL CHECK (stars BETWEEN 1 AND 5),
    PRIMARY KEY (tenant_id, id),
    FOREIGN KEY (tenant_id, branch_id)  REFERENCES branch (tenant_id, id),
    FOREIGN KEY (tenant_id, product_id) REFERENCES product (tenant_id, id)
);
CREATE INDEX product_review_by_day ON product_review (tenant_id, written_on);

ALTER TABLE product_review ENABLE ROW LEVEL SECURITY;
ALTER TABLE product_review FORCE ROW LEVEL SECURITY;
CREATE POLICY own_business ON product_review USING (tenant_id = (SELECT current_tenant()));
CREATE POLICY shop_all ON product_review TO shop_app USING (true);
GRANT SELECT, INSERT, UPDATE, DELETE ON product_review TO shop_app;

CREATE VIEW ai.reviews WITH (security_barrier = true) AS
SELECT r.id AS review_id, b.name AS branch, p.name AS product, r.written_on, r.stars
FROM product_review r
JOIN branch b  ON b.tenant_id = r.tenant_id AND b.id = r.branch_id        -- a manager sees only their own branches
JOIN product p ON p.tenant_id = r.tenant_id AND p.id = r.product_id
WHERE r.written_on >= (SELECT first_visible_day());
GRANT SELECT ON ai.reviews TO reporter_ai, reporter_ai_basic;
```

**2. The guard.** Add the view to [ShopViews](src/main/java/com/agenticreporter/pack/shop/assistant/ShopViews.java), and `written_on` to its date columns. Until then the guard refuses the view.

```java
"reviews", List.of("review_id", "branch", "product", "written_on", "stars"),
```

**3. The guide.** Describe the view in [data_guide.md](src/main/resources/shop/data_guide.md) in one or two lines. Say what one row is, and everything that a stranger could misunderstand. Remove reviews from the list of missing data there and in `ShopPack.missingDataTopics()`.

```
reviews: one row per review of a product.
  review_id, branch, product, written_on, stars (1 to 5, 5 is best)
```

**4. Titles** of the columns for tables and Excel: `column.stars=Stars` in both `columns*.properties`.

**5. Check it.** `ShopViewsIT` fails if the database, the guard and the guide do not have the same columns. Then ask real questions and read the steps (`GET /api/v1/runs/{id}/steps`).

What works well:

- **Give the model as little as possible.** Leave out personal data, technical ids and columns that nobody asks for.
- **Solve traps in the view, not in the prompt.** Example: amounts of cancelled orders are `NULL`, so a sum is right even without a filter.
- **A question that comes again and again deserves a ready-made report.** `GET /api/v1/admin/gaps` counts them.

### How to add custom agent tools

A tool is a Spring bean that implements `AgentTools`. Its input is a record, and `ToolFactory` puts the gate in front of it. So the budget, the step log, the progress on the page, the storing of results and the error messages are already there.

Example: a report about new customers. **First the use case**, in `pack.shop.report`. It knows nothing about AI:

```java
package com.agenticreporter.pack.shop.report;

import com.agenticreporter.data.SqlQuery;
import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.reports.Column;
import com.agenticreporter.reports.ColumnKind;
import com.agenticreporter.reports.Period;
import com.agenticreporter.reports.QueryResult;
import com.agenticreporter.reports.QueryRunner;
import org.springframework.stereotype.Service;

import java.util.List;

/** New customers per branch and city. */
@Service
public class GetNewCustomersUseCase {

    private static final List<Column> COLUMNS = List.of(
            new Column("branch", ColumnKind.TEXT), new Column("city", ColumnKind.TEXT), new Column("new_customers", ColumnKind.NUMBER));

    private final QueryRunner queries;

    GetNewCustomersUseCase(QueryRunner queries) {
        this.queries = queries;
    }

    public QueryResult execute(Period period, AccessScope scope) {
        period.atMost(Fields.MAX_DAYS);
        return queries.run(scope, new SqlQuery("""
                SELECT branch, city, count(*) FROM customers
                WHERE registered_on BETWEEN ? AND ?
                GROUP BY branch, city ORDER BY 3 DESC, 1, 2""", List.of(period.from(), period.to())), COLUMNS);
    }
}
```

**Then the tool**, in `pack.shop.assistant`:

```java
package com.agenticreporter.pack.shop.assistant;

import com.agenticreporter.agent.AgentTools;
import com.agenticreporter.agent.ToolFactory;
import com.agenticreporter.agent.ToolOutput;
import com.agenticreporter.pack.shop.report.GetNewCustomersUseCase;
import com.agenticreporter.reports.Period;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
class NewCustomersTool implements AgentTools {

    record NewCustomers(
            @ToolParam(description = "One short sentence for the owner, in the owner's language, about what this step looks at") String purpose,
            @ToolParam(description = "First day, such as 2026-12-01") String from,
            @ToolParam(description = "Last day, included") String to) implements PeriodInput {
    }

    private final List<ToolCallback> tools;

    NewCustomersTool(ToolFactory factory, GetNewCustomersUseCase getNewCustomers) {
        this.tools = List.of(factory.dataTool("get_new_customers", "Certified. New customers per branch and city.", NewCustomers.class,
                (input, run) -> {
                    Period period = new Period(PeriodInput.day("from", input.from()), PeriodInput.day("to", input.to()));
                    return new ToolOutput.Figures(getNewCustomers.execute(period, run.scope()), null, List.of());
                }));
    }

    @Override
    public List<ToolCallback> tools() {
        return tools;
    }
}
```

**Last**, add `get_new_customers` to `REPORTS` in [ShopPack](src/main/java/com/agenticreporter/pack/shop/assistant/ShopPack.java) and `column.new_customers=New customers` to both `columns*.properties`.

The empty list at the end means: do not use this answer again. The fingerprint for stored answers watches orders, transactions and names, but not customers. To allow it, add the table to the view `ai.changes` and return `input.usedPeriods(dataState, run.scope())` instead, as `ProfitReportTool` does.

**Rules for a tool**

1. **The user comes from `run.scope()`,** never from a parameter. A model must not be able to name a tenant or a role.
2. **A tool that a user may not use does not exist for them.** Override `areFor`.
3. **Say what went wrong and what to do,** with a `ReportException`. The model reads the message.
4. **Few broad tools instead of many narrow ones.** Every tool makes the choice harder.
5. **A tool that reads never writes.** Anything with an effect outside needs a person who confirms it.

**Exports, e-mails and alerts**

| Capability | Where it belongs |
|---|---|
| CSV or PDF of a result | Not a tool. The complete rows are already stored, so add a download next to the Excel one in [RunController](src/main/java/com/agenticreporter/questions/RunController.java). The rows never pass through the model |
| E-mail | The tool only *prepares*: it stores a draft and returns "The owner has to confirm it". Your own endpoint sends it after a click. Take the recipient from your address book, never from the text of the model, because a text in the data could contain an instruction |
| Alert ("tell me when sales drop by 20%") | The tool stores a rule, again after a click. A scheduled job calls the ready-made report and compares. No model is needed at night |

### Using another domain

Copy `pack.shop`, and replace the business tables and views in the migrations. A pack consists of a `BusinessPack` (role, definitions, titles, topics of missing data), a `ViewCatalog` (views and columns for the guard) and the reports as `AgentTools`. The loop, the guard, the lock, the limits and the page stay the same. `ArchitectureTest` fails if the core begins to know the domain.

### Tests

```bash
./mvnw test        # fast tests, without Docker
./mvnw verify      # all tests, with a real PostgreSQL in a container
```

A scripted model takes the place of the real one, so the tests need no key and cost nothing. They attack the lock and the guard, write wrong numbers into answers, break the connection to the model, and compare every report with a separately written query.

GitHub runs all of them for every pull request ([tests.yml](.github/workflows/tests.yml)).

## Production readiness

### Database safety

- [ ] **A user of its own for reading.** `reporter_ai` can read the views in the schema `ai` and nothing else. Set a separate password for each database user. Never use `01_passwords.sh`, it is for development.
- [ ] **Time limit** of 5 seconds per query, in the database (`statement_timeout`) and in the driver.
- [ ] **Row limit** of 50,000 and size limit of 20 MB per result.
- [ ] **Memory limit** per PostgreSQL process, as in `compose.yaml`. PostgreSQL has no such setting of its own. If your provider does not offer it, let the reports read from a replica (`REPORTS_DB_URL`).
- [ ] **Install updates of PostgreSQL quickly.** Tenant separation depends on it.
- [ ] **Run `AccessLockIT` after every change of the schema.**
- [ ] **Never activate the profile `dev`.** It has a login without a password.

### Hallucination and schema drift

| Risk | What helps here | What you should do |
|---|---|---|
| Invented numbers | The number check, `calculate` instead of mental arithmetic, tables that do not pass through the model | Watch the log for `cannot be shown` |
| Invented columns or tables | The guard and PostgreSQL refuse them, and the model gets the reason | Watch the error codes per tool |
| Right number, wrong question | Certified reports first, the period and assumptions in every answer, "How was this calculated?" on the page | Collect real questions with known answers, and ask them again after every change of the model, the guide or a view |
| A view changes, the guide does not | PostgreSQL refuses to drop a column that a view uses. `ShopViewsIT` compares database, guard and guide | Change all three in one commit |
| A report calculates something in another way | The key of stored answers | Raise `reporter.agent.answer-version` |

A model is not deterministic. Ask each test question several times before you trust a new model or a new guide.

### Monitoring and tracing

**In the log**, every line that belongs to a question carries the id of its run. The question itself is never logged.

```
INFO  run=8cb110aa-... RunWorker  : Run started for business 2 (free SQL: true)
INFO  run=8cb110aa-... ToolGate   : Step 2: the model gets the error SQL_ERROR: PostgreSQL says: ...
INFO  run=8cb110aa-... RunWorker  : Run ended with ANSWER (CERTIFIED): RunCost[modelCalls=3, ...]
```

For JSON lines with the run id as a field, set `LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs`. For every single step, set `LOGGING_LEVEL_COM_AGENTICREPORTER_AGENT=debug`.

**In the database**, the tables `run` and `run_step` hold every question with its steps, inputs, executed SQL, durations, tokens and cost.

```sql
-- cost, speed and failures per day
SELECT started_at::date AS day, count(*) AS runs, count(*) FILTER (WHERE status = 'FAILED') AS failed,
       round(sum(cost_usd), 2) AS dollars,
       percentile_cont(0.95) WITHIN GROUP (ORDER BY extract(epoch FROM finished_at - started_at)) AS p95_seconds
FROM run WHERE model IS NOT NULL GROUP BY 1 ORDER BY 1 DESC;

-- which tool fails, and how
SELECT tool, error_code, count(*) FROM run_step WHERE status = 'ERROR' GROUP BY 1, 2 ORDER BY 3 DESC;
```

**Over HTTP**, `/actuator/health` is open and `/actuator/metrics` is for the role `STAFF`. `GET /api/v1/admin/runs` shows answers with a bad rating and a random sample, `GET /api/v1/admin/gaps` what users asked for in vain.

Set an alarm for the share of failed runs, the cost per day, the 95th percentile of the duration, and the share of answers that failed the number check.

### Privacy

The provider of the model gets the question, the last answers and the first 20 rows of each result, with names of products, branches and employees. It never gets names or e-mail addresses of customers. Choose a contract that excludes training with your data, and tell your users.

## API

```
POST /api/v1/questions                      ask, answers at once with a run id
GET  /api/v1/runs/{id}                      state and answer as JSON
GET  /api/v1/runs/{id}/events               progress and answer as server-sent events
GET  /api/v1/runs/{id}/steps                how the answer was calculated
GET  /api/v1/runs/{id}/results/{r}?page=0   the rows of a table, also as {r}.xlsx
POST /api/v1/runs/{id}/cancel               stop
POST /api/v1/runs/{id}/feedback             rate the answer
GET  /api/v1/quick-questions                the buttons of the page
GET  /api/v1/conversations                  the history
GET  /api/v1/reports/sales                  also products, margins, cancellations, transactions, orders: reports without AI
GET  /api/v1/admin/gaps, /api/v1/admin/runs for our own people
```

Every request needs a bearer token. In development, `POST /api/v1/dev/token` gives one without a password.

## State of the project

The automatic tests cover everything described here, with a scripted model. With real models there was only a first look: ten questions about an earlier sample domain, with the same loop, guard and lock. The figures were right, but "why" answers did not always name every cause. The present sample domain has not been tried with a real model, and there was no load test. Nor have we measured how much money and time the ready answers and the use cases save. [What is proven and what is not](docs/ARCHITECTURE.md#what-is-proven-and-what-is-not) has the details.

## License

[Apache License 2.0](LICENSE). You may use, change and sell this code. Keep the license and the notices, and say what you have changed.
