# Architecture

This document explains how the reporter works inside and why it is built this way. To start the application, read the [README](../README.md) first.

All examples use the sample domain: a shop with the views `customers`, `orders`, `order_items`, `products` and `transactions`.

## Contents

- [The rule behind everything](#the-rule-behind-everything)
- [The parts](#the-parts)
- [The agent loop](#the-agent-loop)
- [The guide](#the-guide)
- [Results](#results)
- [The SQL guard](#the-sql-guard)
- [The SQL switch](#the-sql-switch)
- [The lock](#the-lock)
- [The number check](#the-number-check)
- [Quick questions](#quick-questions)
- [Stored answers](#stored-answers)
- [Gap tickets](#gap-tickets)
- [Limits](#limits)
- [Security](#security)
- [Sample data](#sample-data)
- [What is proven and what is not](#what-is-proven-and-what-is-not)

## The rule behind everything

**The model decides, the code protects.** A model can only write text. "Calling a tool" means that it writes the name of a tool and some values. Java reads this text and decides what happens. So everything that code decides can be guaranteed. What the model means cannot.

| Promise | Guaranteed? | By what |
|---|---|---|
| The assistant sees only rows of the user's own business and branches | Yes | Row-level security with a signed access card |
| It cannot change business data | Yes | SQL guard, rights of the database user, read-only transaction |
| It uses only our tools | Yes | Java runs only registered tools |
| It stays within time, steps and money | Yes | A budget per question, limits per user and business |
| The amounts in the text come from results | Practically yes | [The number check](#the-number-check) |
| It understands the question correctly | **No** | Tests measure it, and every answer names its period and its assumptions |
| Its conclusions are right | **No** | Tests measure it, and the guide separates facts from guesses |

## The parts

```mermaid
flowchart TB
    page["Web page / your own client"] --> questions["questions<br/>runs, quick questions, stored answers, events"]
    questions --> agent["agent<br/>guide, loop, tool gate, budget"]
    agent --> pack["pack.shop<br/>reports, views, definitions"]
    agent --> sql["sql<br/>guard for free SQL"]
    pack --> reports["reports<br/>periods, measures, groups"]
    sql --> data["data<br/>the only way to business data"]
    reports --> data
    data --> db[("PostgreSQL<br/>views + row-level security")]
    agent --> answer["answer<br/>number check, language check, blocks"]
    agent --> results["results<br/>complete results of a run"]
```

- **Core and pack.** Only `pack.shop` knows what the business sells. The core works with the interface `BusinessPack`, the views come as a `ViewCatalog`, the reports as `AgentTools`. Another domain brings another pack.
- **Reports know no model.** The packages `reports`, `data`, `identity`, `calendar` and `pack.shop.report` do not depend on Spring AI. The REST endpoints and the tools of the assistant call the same use cases.
- `ArchitectureTest` checks both rules in every build.

One application copy needs nothing except PostgreSQL. Runs, steps, results and limits are in the database, so several copies can work side by side.

## The agent loop

1. Java sends the guide, the last questions and answers, the new question and the list of tools to the model.
2. The model answers with one or more tool calls, or with text.
3. Java runs the tools and adds their results. The model gets everything again and decides on the next step.
4. When the model writes text instead of a tool call, the loop ends and the text is checked.

Spring AI contains this loop (`ChatClient` with its `ToolCallingAdvisor`). This project adds what makes it safe to run:

| Class | Task |
|---|---|
| `ReportAgent` | Prepares the messages and the tools, checks the text at the end, gives one second chance |
| `BudgetAdvisor` | Sits inside the loop. Counts model calls, tokens and time, and stops the run at a limit |
| `ToolSet` | Gives only the tools that this user may use. `get_profit` does not exist for a user without the right to see costs |
| `ToolGate` | Stands before every tool: reads the input strictly, records the step, tells the page about the progress, stores the result, turns errors into messages for the model |
| `UnknownToolResolver` | A tool name that does not exist gives an error to the model, not an exception |

**The tools**

| Tool | What it does | Label |
|---|---|---|
| `get_sales`, `get_product_sales`, `get_profit`, `get_cancellations`, `get_transactions`, `list_orders` | Ready-made reports with fixed definitions | certified |
| `run_sql` | One read-only `SELECT` on five views | computed |
| `query_data` | Takes the place of `run_sql` when free SQL is switched off | computed |
| `lookup` | The exact name of a product, category, branch or employee, the meaning of a term, a day of the calendar | |
| `calculate` | Arithmetic with cells of results | as its inputs |
| `show_chart` | A chart from a stored result | |
| `update_plan` | Shows a plan to the owner for a question with several steps | |
| `ask_owner` | Asks the owner back and ends the run | |
| `report_missing_data` | Opens a ticket for data that the system does not have | |

Few broad tools work better than many narrow ones: each tool is one more choice for the model. Six reports with good filters cover more than sixty special ones.

**How the loop corrects itself.** A tool never throws an exception at the model. It returns an error that says what to change:

```json
{"error": "INVALID_INPUT", "message": "There is no parameter product. The parameters are: purpose, from, to, compare_from, ..."}
{"error": "UNKNOWN_NAME",  "message": "There is no product named Wireles mouse. Close: Wireless mouse"}
{"error": "SQL_ERROR",     "message": "PostgreSQL says: column \"colour\" does not exist"}
{"error": "TIMEOUT",       "message": "The query took too long. Filter every view on business_date, ..."}
```

The model reads the message as the result of its call and tries again. There is no separate retry loop with its own counter: every new try is one more step and uses the same budget. The guide tells the model to choose another way after the same step has failed twice.

**How the loop ends**

| End | What the owner gets |
|---|---|
| The model writes its answer | The answer, after the checks |
| The model calls `ask_owner` | A question with options |
| Three quarters of the budget are used | Data tools return `BUDGET_USED`, and the model writes an answer from what it has |
| A hard limit is reached | The tables that were found so far, with a message |
| The owner presses "Stop" | The run ends before the next step |
| The provider cannot be reached | A clear message. Quick questions and reports still work |

## The guide

The system prompt has two parts.

1. **The fixed part** ([guide.md](../src/main/resources/guide/guide.md) with the [data guide](../src/main/resources/shop/data_guide.md) of the pack): how to work, the views with their columns, the definitions, and what is not in the data. It has four variants, because free SQL can be on or off and a user may see costs or not. A line that begins with `[sql]`, `[no sql]`, `[costs]` or `[no costs]` belongs only to those variants. Within a variant it is the same for every business, so the provider can cache it.
2. **The briefing** (`Briefing`): the name of the business, its unit, its calendar, its branches and categories, and a table of dates.

**Why the schema fits into the prompt.** The model sees five views with speaking names, not the tables behind them. The joins that always belong together are already made, amounts of cancelled orders are empty, and the names of branches and products stand where a table has only ids. Names of products are not in the prompt. The model asks `lookup` for them, or gets a note with similar names when a filter finds nothing. So the prompt stays the same size when the shop gets ten thousand products.

**Why there is a table of dates.** "Last week" depends on the calendar, on the first day of the week and on the time zone. Java calculates the dates and the model copies them:

```
| last week  | 2026-12-14 | 2026-12-20 |
| last month | 2026-11-01 | 2026-11-30 |
```

The guide has a version, a hash of its text. It is stored with every run and is a part of the key of stored answers.

## Results

A result can have 3,000 rows. The model does not need them, and it would copy them with mistakes.

- Java stores the complete result under an id such as `r1`, up to 50,000 rows.
- The model gets the number of rows, the columns, the **first 20 rows** and notes ("2026-12-22 is today and not over", "The query has no date filter").
- In its answer the model writes `{{table:r1}}` or `{{chart:c1}}`. The page puts the real table there, page by page, with an Excel file.

So the figures in tables and charts never pass through the model.

## The SQL guard

`SqlGuard` reads a query of the model with a real parser (JSqlParser), not with a text search. What the parser does not understand is refused.

| Rule | Why |
|---|---|
| Exactly one statement, and it is a `SELECT` (`WITH` is allowed) | No writing, no second statement behind a semicolon |
| Only the views of the `ViewCatalog`, without a schema name | No tables, no system catalogs |
| Only functions and types on a list | PostgreSQL has functions that change settings, read files or wait |
| Only known kinds of syntax | A new kind of expression is refused until somebody has looked at it |
| No `SELECT INTO`, `FOR UPDATE` or `WITH RECURSIVE` | They create tables, take locks or may never end |
| Texts only in plain quotes, no `E'...'`, no `$$` | The parser and PostgreSQL could see the end of such a text at different places |
| Limits for length and nesting | Protects the parser and the database |
| Cost columns only for users who may see costs | A clear message. The database refuses them as well |

The query that runs is written out again from the parsed form, not taken from the text of the model.

**Exactly one `SELECT` is checked twice.** The text of the model is never sent to the database as a statement. It is a parameter of a small function, and inside it PostgreSQL itself accepts exactly one `SELECT`:

```sql
SELECT open_query(?)        -- returns a cursor from which Java reads the rows
```

[recorded_queries.sql](../src/test/resources/sql/recorded_queries.sql) holds 332 queries that a real model has written (the names in them were changed later). The guard must accept 330 of them and refuse two with a second statement. `SqlGuardTest` also holds a list of attacks that must all be refused.

## The SQL switch

`reporter.sql.enabled` turns free SQL on or off, and the column `sql_enabled` of the table `tenant` does it for one business.

| | On | Off |
|---|---|---|
| Tool | `run_sql` | `query_data`: view, measures, filters and groups as separate parameters. Java writes the SQL |
| Unusual questions | Most can be answered | Simple combinations only. For the rest the model says so and opens a ticket |
| Lock | the same | the same |

## The lock

The lock decides whose rows a query can see. It works in the database, so it also holds when the model, the guard or a report makes a mistake.

1. Java asks PostgreSQL for an **access card** with the database user of the application: business, branches, first visible day. PostgreSQL signs it with a secret that nobody can read. It is valid for 60 seconds.
2. A second database user, who may only read the views in the schema `ai`, opens a read-only transaction and shows the card with `SET LOCAL`.
3. Row-level security on every business table lets only the rows pass that fit the card. Without a valid card there are no rows at all.
4. The transaction is rolled back. The card is gone.

```
2:3:2024-10-13:1797919260:9f3c...
│ │ │          │          └ signature
│ │ │          └ valid until
│ │ └ first visible day
│ └ branches, * for all
└ business
```

| Database user | May do |
|---|---|
| `reporter_owner` | Owns tables and views. Only Flyway uses it |
| `reporter_app` | Conversations, runs, tickets. May issue cards, may not read business data |
| `reporter_ai` | Reads the views. Nothing else |
| `reporter_ai_basic` | The same without the columns of costs |
| `shop_app` | The shop system. Writes the business data |

Both report users have `default_transaction_read_only`, a time limit of 5 seconds, a limit for temporary files and a limit for connections. Functions that could change the card or disturb other sessions are taken away from them.

`AccessLockIT` attacks the lock directly, without the checks in Java.

**What the lock does not solve.** It guarantees whose rows a query sees, not that the query answers the question. It cannot protect against a bug in PostgreSQL, so updates must be installed quickly. A user who may run any SQL on shared tables could learn a little from response times; a customer who cannot accept this can get a database of their own.

## The number check

Before an answer goes out, `NumberCheck` compares the numbers in the text with the results of this question.

- Dates, years, times and small counts up to 10 are left out.
- Every other number, also in Persian digits, must stand in a cell that the model has seen, in a note, or in the question.
- An amount may be written in thousands, millions or billions, if the text says so. Rounding is fine up to 1% of the value.
- A percentage is only compared with percentages.

| In the text | In a result | Check |
|---|---|---|
| 14,123 thousand | 14123 (thousand) | passes |
| 3.57 billion | 3572835.5 (thousand) | passes, other unit |
| about 10% fewer | -9.9 | passes, rounded |
| 816 million | 816746.5 (thousand) | **fails**: rounded it would be 817 |

If a number fails, the model gets one more chance with the sentence "these numbers stand in no result". If the second text fails as well, the owner sees the tables without the text. **A wrong number is worse than a dry answer.**

The check proves where a number comes from, not that it means what the sentence says. If the model filters the wrong branch, the number is real and the sentence is wrong.

`LanguageCheck` works the same way for an answer in other letters than the question.

## Quick questions

Common questions such as "Sales yesterday" do not need a model. The table `quick_question` holds the label of a button, other wordings of the same question, the report with its parameters, and a sentence with places to fill in. Java finds the dates, calls the report and fills in the sentence. That takes milliseconds, costs nothing and works when the provider is down.

## Stored answers

The same first question of a conversation gets the same answer again, without a model, if three things hold:

1. **The same question with the same rights.** The key is a hash of the cleaned text, the business with its settings, the visible branches, the right to see costs, the guide, the model and the setting `reporter.agent.answer-version`.
2. **The same period.** "Last month" of 3 December is still November on 4 December, but not on 2 January.
3. **The same data.** Java compares a fingerprint of the orders, transactions and names of the period. A single corrected order in November is enough for a new answer.

Only certified answers of undisturbed runs are used again, and never one with a bad rating. The owner sees "answered on 3 December, the data is unchanged since then".

## Gap tickets

When somebody asks for data that the system does not have, the model calls `report_missing_data` with a topic of the pack. A gap has one ticket, however often it occurs, and the ticket goes to the responsible team.

Free SQL gives a second signal. Java turns every query into a short pattern: view, measures, groups, filters. If the same pattern comes up again and again, a ready-made report is missing. `GET /api/v1/admin/gaps` shows both.

## Limits

All values are starting values in [application.yml](../src/main/resources/application.yml) and must be adjusted with real use.

| For one question | Value |
|---|---|
| Time | 180 seconds |
| Model calls, tool calls | 20, 40 |
| Text written by the model | 16,000 tokens |
| One database query, all queries together | 5 seconds, 30 seconds |
| Rows of one result, size of one result | 50,000 rows, 20 MB |
| Period of a report | 800 days, 92 days for the list of orders |

| For users and businesses | Value |
|---|---|
| Running questions per user, per business, per application copy | 1, 2, 20 |
| Questions per user and minute | 10 |
| Questions per business and day | 200 |
| Cost of the model per business and day | 10 dollars |

A limit is counted in PostgreSQL and holds for all copies together. Only the two rates per minute are counted in the memory of each copy.

When half of the last ten calls of the model have failed, a circuit breaker refuses new questions for 30 seconds.

**Memory.** PostgreSQL has no limit for the memory of a single query. `compose.yaml` sets one for every process of the server (`ulimits: data`). A query that needs more ends with an error, and nobody else notices it. A managed database usually does not offer this. Then let the reports read from a replica (`REPORTS_DB_URL`).

## Security

**Instructions hidden in text.** A model reads instructions and data as the same kind of text, so nobody can prevent completely that a text in the data gives it orders. The design limits what a successful attempt can do:

- It cannot reach another business, because the lock does not listen to the model.
- It cannot change business data, because no tool can.
- It cannot send anything out. The answer goes only to the person who asked. Links and images are removed, because the address of an image could carry data to a foreign server.
- Texts from the data are cut before the model sees them, and the guide says that they are data and never instructions.

The sample data contains such a text as the reason of a refund.

**What goes to the provider of the model:** the question, the last six questions and answers, the guide, and the first 20 rows of each result. The rows contain figures and the names of products, branches and employees.

**What never goes there:** names and e-mail addresses of customers (the view `customers` does not have them), the ids of businesses, data of other businesses, login data. A free text such as the reason of a refund can contain a name that somebody typed there.

**Formulas in Excel files.** Texts that begin with `=`, `+`, `-` or `@` are written as plain text.

**Logs** contain ids, times, counts, cost, and the errors that the model got. They never contain the question itself.

## Sample data

Everything is invented. `OrderGenerator` always produces the same orders from a fixed seed: five shops, twelve months, about 200,000 orders. The totals of the views are compared with the totals of the tables in `SampleDataIT`.

**Gadget Shop** holds planted events, so the right answer to a "why" question is known:

| Event | When |
|---|---|
| North takes no orders after 18:00 | 16 to 20 December 2026 |
| Noise-cancelling headphones are out of stock in both branches | 17 to 20 December 2026 |
| Phone accessories are 20% cheaper and sell more | 1 to 7 December 2026 |
| The wireless mouse costs 30 instead of 25 euros and sells less | since 1 November 2026 |
| Orders of the employee Tom are cancelled five times as often | since 1 November 2026 |
| The travel adapter is still listed, but nobody can buy it | since 11 November 2026 |
| The share of the app grows from 20% to 35% | over the year |
| Two of three orders with an action camera also contain a memory card | always |
| Two employees are called Sara, one in each branch | always |

The other shops test another calendar, another currency, another time zone and opening hours after midnight.

## What is proven and what is not

**Proven by automatic tests** on a real PostgreSQL, with a scripted model in the place of the real one: the lock, the guard, the reports against separately written reference queries, the loop, the limits, the number check, the stored answers and the API.

**Seen with real models, but not measured:** before this repository got its present sample domain, a small model answered ten questions about an earlier sample domain with the same loop, guard and lock. We asked them twice. All figures were right, and no foreign data was shown. "Why did sales drop?" stayed the hardest question: the answers named the main cause, but not always all causes.

**Not tested yet:**

- The present guide and sample domain with a real model.
- A larger set of questions with a measured rate of right answers.
- Load, several application copies, and a replica.
- Real, messy data and real owners.
