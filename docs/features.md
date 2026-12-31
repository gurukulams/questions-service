# Features

What the Question Bank Service offers. For how each operation behaves, see [Functionalities](functionalities.md).

## Question types

| Type | What the learner does | Graded automatically |
| --- | --- | --- |
| `CHOOSE_THE_BEST` | Picks one choice | Yes |
| `MULTI_CHOICE` | Picks every correct choice | Yes |
| `MATCH_THE_FOLLOWING` | Pairs choices with matches, which may include distractors | Yes |
| `SINGLE_LINE` | Writes a short answer | No |
| `MULTI_LINE` | Writes a long answer | No |
| `CODE_SQL` | Writes SQL | No |
| `CODE_JAVA` | Writes Java | No |

## Authoring

Create, read, update and delete questions, each with an explanation. Invalid questions are rejected before they are saved.

## Categories

File a question under several categories, then list the questions that belong to all of the categories you ask for.

## Translations

Store questions, explanations and choice labels in several languages. Text that has not been translated falls back to the default.

## Grading

Check an answer to a single question and get a correct or incorrect result. There is no partial credit, and these checks are not stored.

## Exams

Put saved questions into an exam with a title and a fixed order. Learners get the questions without the answers, submit once, and receive a score. Their answers are saved.

## Not available yet

- Tagging questions
- Reading back submitted answers or past scores
- Listing, updating or deleting exams
- Automatic grading of written and code answers
- Changing a question's categories after creation
- A REST API or user interface
