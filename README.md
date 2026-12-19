# Velocity limits

A Spring Boot application that accepts or declines attempts to load funds into customer accounts.

| Limit per customer | Value |
|---|---|
| Amount per day | $5,000 |
| Amount per week | $20,000 |
| Loads per day | 3 |

Days end at midnight UTC and weeks start on Monday. A load ID repeated for the same customer is ignored.

## Running it

You need JDK 17 or newer to start Gradle. Gradle downloads Java 25 for the application if it is missing.

```bash
./gradlew bootRun    # reads input.txt, writes output.txt
./gradlew build      # compiles and runs all tests
```

To use other files:

```bash
./gradlew bootRun --args='--velocity.input-file=/path/in.txt --velocity.output-file=/path/out.txt'
```

To compare the result with the expected output:

```bash
cmp output.txt src/test/resources/sample-expected-output.txt
```

The limits are set in [`application.yml`](src/main/resources/application.yml). Responses go to a file because
the console carries the logs.

## Design

```
com.venn.velocity
├── load
│   ├── domain          rules and value types, no framework code
│   ├── application     ProcessLoadService: one load, one transaction
│   └── infrastructure  SQL and configuration
└── file                reads lines, writes responses
```

For each line, the application:

1. Parses and validates it.
2. Checks whether this customer has already used the load ID. If so, there is no response.
3. Reads the customer's accepted count and totals for that day and week with one query.
4. Lets `VelocityPolicy` decide: daily count first, then daily amount, then weekly amount.
5. Stores the attempt with its decision, commits, and writes the response.

Some choices worth explaining:

- **Declined loads are stored too.** They use up their ID, but never count towards a limit.
- **The policy gets the customer's activity as an argument.** It can be tested without Spring or a database.
- **The primary key is `(customer_id, load_id)`.** The database refuses a duplicate even if the code misses it.
- **Plain SQL through `JdbcClient` instead of JPA.** There are three statements, and the main one is an aggregate.
- **`schema.sql` instead of a migration tool.** The H2 database is in memory and created again on every run.
- **Windows come from the load's own timestamp**, never from the system clock or the local time zone.

## Errors and logs

| Situation | Result |
|---|---|
| Invalid line (bad JSON, missing or repeated field, bad or zero amount) | Warning with line number and reason, no response, run continues |
| Repeated load ID | Logged, no response |
| Missing input, database or write failure | Run stops with a non-zero exit code |

A technical failure is never reported as `"accepted": false`. After a failure, `output.txt` may be incomplete.

Each decline is logged with its reason and the totals it was based on. Every run ends with a count of accepted,
declined, duplicate and invalid lines. Accepted loads are logged at debug level
(`--logging.level.com.venn.velocity=debug`). Invalid payloads are not logged.

## Assumptions

- "3 loads per day" means accepted loads. A declined attempt does not use up one of the three.
- A declined attempt uses up its load ID: a repeat is ignored even if it would now pass. The sample requires this
  (customer 562, load 6928: the first attempt is declined, and the second, which would be accepted, gets no response).
- Reaching a limit exactly is allowed.
- An invalid line gets no response, because it may not have a usable ID. It does not use up its ID either.
- All amounts are in dollars.
- Output uses CRLF line endings, like the supplied files, so the two can be compared byte for byte.

## Tests

One test runs the whole application on the supplied input and compares the output byte for byte. That alone is not
enough, because the sample leaves several rules unchecked:

- The daily count never causes a decline.
- The weekly limit is never the only reason for a decline.
- Starting the week on Sunday gives the same output.
- Declining a total of exactly $5,000 gives the same output.
- Counting declined attempts towards the three daily loads gives the same output.

Separate tests cover each of these against the real schema and SQL. The tests run in a New Zealand time zone, so any
accidental use of local time fails them.

## Follow-up questions

**What if two loads for the same customer arrive at the same time?**
That cannot happen today, because lines are processed one by one. With concurrent callers, `@Transactional` alone
would not be enough: both transactions could read the same total and together exceed the limit. Locking the customer's
existing loads would not help either, because a customer with no loads yet has nothing to lock. I would lock one row per
customer at the start of the transaction: add a `customer` row if it is missing (`INSERT ... ON CONFLICT DO NOTHING`),
then `SELECT ... FOR UPDATE` it. Loads for one customer then queue up, and different customers do not block each other.
In PostgreSQL, a transaction-level advisory lock on the customer ID does the same without a table. The primary key
already prevents duplicates.

**What if the application crashes halfway through a file?**
Run it again. The database is in memory, so the run starts from scratch and produces the full output. With a
persistent database, a load could be committed without its response being written, and a rerun would treat it as a
duplicate. I would then return the stored decision for a repeated request, or write responses to an outbox table in
the same transaction.

**What if loads arrive out of order?**
The task guarantees chronological order. A late load would be checked against everything already accepted in its own
day and week, so the limits would still hold. Earlier decisions would not be revisited.

**How would this scale to millions of customers?**
Customers are independent, so work can be partitioned by customer ID, which also keeps each customer's loads in order.
The query only reads one customer's week through an index. If that became too slow, I would keep running daily and
weekly totals per customer and update them in the same transaction.

**How would limits per customer work?**
`VelocityPolicy` would take the limits as an argument, and the service would load them with the customer's activity. I
would also store the limits used with each decision, so that old decisions can still be explained.

**What would change for production?**
A persistent database such as PostgreSQL with versioned migrations, the customer lock described above, and metrics and
alerts on decline, invalid and failure rates. An HTTP or queue consumer would call `ProcessLoadService` in the same way
the file runner does now.
