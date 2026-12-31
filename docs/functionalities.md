# Functionalities

How each operation behaves. All database operations can throw `SQLException`.

## Setup

```java
Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
QuestionService questionService =
        new QuestionService(validator, DataManager.getManager(), dataSource);
AnswerService answerService = new AnswerService(questionService);
```

## Validation

`create` and `update` throw `ConstraintViolationException` when a question breaks a rule.

| Applies to | Rule |
| --- | --- |
| All types | `question` and `explanation` are not blank |
| `CHOOSE_THE_BEST`, `MULTI_CHOICE` | 2 to 5 choices, at least one marked correct |
| `MATCH_THE_FOLLOWING` | At least one choice, and at least as many matches as choices |
| `SINGLE_LINE`, `MULTI_LINE`, `CODE_SQL`, `CODE_JAVA` | `answer` is not null |

## Create

```java
Question question = new Question();
question.setQuestion("Which one of these is an object oriented language?");
question.setExplanation("It supports classes and objects");
question.setChoices(List.of(
        new QuestionChoice(null, null, "Java", true),
        new QuestionChoice(null, null, "C", false)));

Question created = questionService.create(
        List.of("programming"),        // categories
        null,                          // tags (not saved)
        QuestionType.CHOOSE_THE_BEST,
        null,                          // locale
        "tom",                         // created by
        question).orElseThrow();
```

1. The type is set on the question, and the question is validated.
2. IDs are generated and the question is saved.
3. If a locale is given, the translation is saved too.
4. Choices are saved for the three choice-based types. A missing correct flag is stored as `false`.
5. For match the following, matches are saved and paired with choices by position. Extra matches become distractors.
6. The question is attached to each category, then read back and returned.

`categories` must not be null. Each ID can be up to 55 characters, without repeats. The `Question` object you pass in is modified.

## Read

```java
Optional<Question> question = questionService.read(id, Locale.GERMAN);
```

Returns the question with its choices and matches, or an empty `Optional` if the ID does not exist. Pass `null` as the locale for the default text. Categories are not returned.

## List

```java
List<Question> questions =
        questionService.list(userName, null, List.of("java", "basics"));
```

- Returns questions that belong to **all** the given categories.
- Pass at least one category, without repeats. The user name must not be null.
- Without a locale, results are ordered by ID, which is random, so the order does not reflect creation time. With a locale, no order is set.
- There is no paging.

## Update

```java
questionService.update(QuestionType.CHOOSE_THE_BEST, id, null, question);
```

Send the whole question, not only the fields that changed. The type must match the stored type. A question's type cannot be changed.

| Item | Without a locale | With a locale |
| --- | --- | --- |
| Question and explanation | Default text is changed | Translation is added or changed |
| Choice labels | Default labels are changed | Translations are added or changed |
| `answer` and correct flags | Changed | Changed, for all languages |

For choice-based types:

- A choice without an ID is added.
- A choice with an ID is updated.
- A saved choice left out of the request is deleted. This happens only if the request keeps at least one saved choice or match.
- A null `choices` list leaves choices unchanged.

For match the following, send both `choices` and `matches`.

`update` returns `null`, not an empty `Optional`, when nothing matched.

## Delete

```java
questionService.delete(id, QuestionType.CHOOSE_THE_BEST);
```

Deletes the question with its choices, translations, category links and match pairs. Pass the stored type.

`questionService.delete()`, with no arguments, deletes **every** question and its related data. The tests use it for cleanup.

## Grade an answer

```java
boolean correct = answerService.answer(questionId, submitted);
```

| Type | Format of `submitted` |
| --- | --- |
| `CHOOSE_THE_BEST` | ID of the correct choice |
| `MULTI_CHOICE` | IDs of all correct choices, comma separated, in any order |
| `MATCH_THE_FOLLOWING` | All choice IDs, then their match IDs in the same order, comma separated |
| Other types | Always returns `false` |

- Do not add spaces around commas.
- A repeated ID in a multiple-choice answer throws `IllegalArgumentException`.
- If a choose-the-best question has several correct choices, only one of them is accepted.
- An unknown question ID returns `false`.

## Translations

Only the language of a `Locale` is used, so `en_GB` and `en_US` share a translation. Creating a question with a locale saves the text both as the default and as that language's translation.

## Answer visibility

`list` returns a null `answer` field to everyone except `tom` (`QuestionService.OWNER_USER`).

Results are still **not** safe to show to students:

- `read` always returns the `answer` field.
- `read` and `list` always include the correct-choice flags.
- For match the following, the order of `choices` and `matches` reveals the pairs.

Remove these in your application before showing a question to someone who has to answer it.

## Known limitations

These were found by reading the code and have not been reproduced by running it.

- **Partial writes:** there are no transactions, so a failure can leave a question partly saved, updated or deleted.
- **Multiple translations:** requesting a language that a question or choice lacks can return repeated rows once it has two or more translations.
- **Adding a pair:** a pair added to a match-the-following question through `update` is saved without being linked.
- **Removing a pair:** removing an existing pair leaves a stale link, after which reading the question fails.
- **Match grading:** it relies on the database returning choices in insertion order, which is not guaranteed, especially after updates.
- **Delete with the wrong type:** the question stays, but its choices, translations and categories are removed.
- **Translated update that matches nothing:** `update` with a locale and a wrong type or ID may try to add a translation instead.
