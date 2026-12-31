# Architecture

Question Bank Service is an embeddable Java library. It runs inside the host application's process and talks to PostgreSQL through a `DataSource` that the application provides.

```mermaid
flowchart TD
    app[Host application]
    subgraph lib[gurukulams.questionbank]
        answer[AnswerService]
        question[QuestionService]
        exam[ExamService]
        validation[Validation rules]
        store[Generated DataManager and stores]
    end
    db[(PostgreSQL)]

    app --> question
    app --> answer
    app --> exam
    exam --> question
    exam --> answer
    exam --> store
    answer --> question
    question --> validation
    question --> store
    store --> db
```

## Packages

All packages are under `com.gurukulams.questionbank`.

| Package | Contents | Source |
| --- | --- | --- |
| `service` | `QuestionService` (persistence and rules), `AnswerService` (grading) and `ExamService` (exams and submissions) | Hand written |
| `payload` | `Question` and `QuestionType`, used in the public API | Hand written |
| `validation` | `ValidQuestion`, `QuestionValidator` and the `QuestionRules` group | Hand written |
| `model` | One record per table, such as `QuestionChoice` | Generated |
| `store` | One store per table, used to build and run SQL | Generated |
| (root) | `DataManager`, which gives access to the stores | Generated |

`QuestionChoice` is a generated record that is also part of the public API, so a change to the `question_choice` table changes that API.

The Java module `gurukulams.questionbank` exports every package above except `store`.

## Code generation

```mermaid
flowchart LR
    sql[SQL scripts] --> db[(Running PostgreSQL)]
    db --> plugin[SQLComponents Maven plugin]
    config[sql-components.yml] --> plugin
    plugin --> code[DataManager, models and stores]
```

The plugin runs in Maven's `generate-sources` phase and reads the live database schema. This is why a build needs a running database. Generated code is not committed.

`QuestionService` uses the generated query builders for simple statements. It uses hand-written SQL for translated reads, category filtering and some updates and deletes.

## Data model

```mermaid
erDiagram
    question ||--o{ question_localized : "translated by"
    question ||--o{ question_choice : has
    question_choice ||--o{ question_choice_localized : "translated by"
    question ||--o{ question_category : "filed under"
    question ||--o{ question_tag : "tagged with"
    question ||--o{ answer : "answered by"
    exam ||--o{ exam_questions : contains
    question ||--o{ exam_questions : "asked in"
    exam ||--o{ answer : receives
    question ||--o{ matches : pairs
```

| Table | Holds |
| --- | --- |
| `question` | Question, explanation, type, answer and audit fields |
| `question_localized` | Translated question and explanation, one row per language |
| `question_choice` | Both choices and matches, with the correct-answer flag |
| `question_choice_localized` | Translated labels, one row per language |
| `matches` | Links a choice ID to a match ID. A distractor has no choice ID. |
| `question_category` | Category IDs of a question |
| `question_tag` | Reserved for tags, not written to yet |
| `exam` | Title, description and audit fields |
| `exam_questions` | Questions of an exam and their positions |
| `answer` | Submitted answers, one per user, exam and question |

The `matches` table has no primary key or foreign keys. Its link to `question` in the diagram is by `question_id` only.

The schema scripts are in [`src/main/resources/db/upgrades`](../src/main/resources/db/upgrades). `V1__practice.sql` creates the main and exam tables, `V2__matches.sql` adds `matches`, and `init.sql` creates database users and the database if they are missing. The library does not run these scripts itself. Docker Compose runs them when it creates the local database.

## Design notes

- **Validation is in two steps.** The blank-field checks run first. The type-specific `QuestionRules` run only if those pass.
- **No transaction management.** Each statement is executed against the `DataSource` separately.
- **No authentication.** Callers pass user names in. The only access rule is that `list` hides the `answer` field from anyone but the fixed owner, `tom`.
- **Database support.** H2 is declared as a dependency, but the code generation, local setup and tests all use PostgreSQL.

## Build and delivery

- Java 23 or later, built with Maven. Compiler warnings fail the build.
- Checkstyle runs in the `validate` phase.
- Tests run against the local PostgreSQL database. JaCoCo requires 95% line coverage of the `service` package.
- GitHub Actions builds `develop` and its pull requests, and publishes `main` to GitHub Packages.
