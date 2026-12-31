# Question Bank Service

Gurukulams Question Bank Service is a Java library for authoring, translating, categorizing and grading questions. It stores data in PostgreSQL. It has no REST API or server of its own: you call its classes from your application.

## Features

- Seven question types, including choose the best, multiple choice, match the following and code questions
- Create, read, update, delete and list questions by category
- Translations with fallback to the default text
- Automatic grading for the three choice-based types

**Note:** returned questions include the correct answers. Remove them before showing a question to a student. See [Answer visibility](docs/functionalities.md#answer-visibility).

## Documentation

- [Features](docs/features.md): what the service offers
- [Functionalities](docs/functionalities.md): how each operation behaves, with examples and known limitations
- [Architecture](docs/architecture.md): components, code generation and data model

## Usage

The library is published to GitHub Packages:

```xml
<dependency>
    <groupId>com.gurukulams</groupId>
    <artifactId>questions-service</artifactId>
    <version>0.0.1-SNAPSHOT</version>
</dependency>
```

The Java module name is `gurukulams.questionbank`. Your application must provide a Jakarta Validation implementation, such as Hibernate Validator, and a Jakarta EL implementation.

## Dev Setup

You need:

- JDK 23 or later
- Docker
- A GitHub username and access token that can read GitHub Packages, used to download the build plugin

```shell
docker compose up -d
export USER_NAME=<github-username>
export ACCESS_TOKEN=<github-token>
./mvnw -s src/main/res/.m2/settings.xml clean package
```

The database must be running during the build. The [SQLComponents](https://github.com/sqlcomponents/sqlcomponents) Maven plugin reads its schema, as configured in `sql-components.yml`, to generate `DataManager` and the model and store classes.

The schema scripts run only when the database is first created. After changing them, recreate the container:

```shell
docker compose down -v
docker compose up -d
```

The build also runs Checkstyle, the tests and a coverage check that requires 95% line coverage of the service package. The tests delete all question data in the local database.

## CI and release

- Pushes and pull requests to `develop` run the build and tests.
- Pushes to `main` build and publish the package to GitHub Packages.
