package com.gurukulams.questionbank.service;

import com.gurukulams.questionbank.model.Exam;
import com.gurukulams.questionbank.model.QuestionChoice;
import com.gurukulams.questionbank.payload.Question;
import com.gurukulams.questionbank.payload.QuestionType;
import com.gurukulams.questionbank.util.TestUtil;
import jakarta.validation.Validation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

class ExamServiceTest {

    private static final String TEACHER = "teacher";

    private static final String STUDENT = "student";

    private final QuestionService questionService;

    private final ExamService examService;

    ExamServiceTest() {
        this.questionService = new QuestionService(
                Validation.buildDefaultValidatorFactory().getValidator(),
                TestUtil.questionBankManager(),
                TestUtil.getDataSource());
        this.examService = new ExamService(this.questionService,
                new AnswerService(this.questionService),
                TestUtil.questionBankManager(),
                TestUtil.getDataSource());
    }

    @BeforeEach
    @AfterEach
    void cleanUp() throws SQLException {
        questionService.delete();
    }

    @Test
    void testListKeepsQuestionOrder() throws SQLException {
        Question[] questions = {createWritten(), createChooseTheBest(),
                createMatchTheFollowing()};
        Exam exam = createExam(questions);

        Assertions.assertArrayEquals(ids(questions),
                ids(examService.list(exam.id(), STUDENT)));
    }

    @Test
    void testListHidesAnswersFromStudents() throws SQLException {
        Exam exam = createExam(createWritten(), createChooseTheBest(),
                createMatchTheFollowing());

        for (Question question : examService.list(exam.id(), STUDENT)) {
            Assertions.assertNull(question.getAnswer());
            Assertions.assertNull(question.getExplanation());
            Stream.of(question.getChoices(), question.getMatches())
                    .filter(choices -> choices != null)
                    .flatMap(List::stream)
                    .forEach(choice -> Assertions.assertNull(choice.answer()));
        }
    }

    @Test
    void testListShowsAnswersToCreator() throws SQLException {
        Exam exam = createExam(createWritten(), createChooseTheBest());

        Question[] questions = examService.list(exam.id(), TEACHER);

        Assertions.assertEquals("42", questions[0].getAnswer());
        Assertions.assertNotNull(questions[0].getExplanation());
        Assertions.assertTrue(questions[1].getChoices().stream()
                .anyMatch(QuestionChoice::answer));
    }

    @Test
    void testSubmitScoresAnswers() throws SQLException {
        Question chooseTheBest = createChooseTheBest();
        Question matchTheFollowing = createMatchTheFollowing();
        Exam exam = createExam(createWritten(), chooseTheBest,
                matchTheFollowing);

        int score = examService.submit(STUDENT, exam.id(), new String[]{
                "42",
                correctChoice(chooseTheBest),
                correctPairs(matchTheFollowing)});

        // The written answer is not graded
        Assertions.assertEquals(2, score);
    }

    @Test
    void testSubmitAllowsUnansweredQuestions() throws SQLException {
        Exam exam = createExam(createChooseTheBest(),
                createMatchTheFollowing());

        Assertions.assertEquals(0, examService.submit(STUDENT, exam.id(),
                new String[]{null, ""}));
    }

    @Test
    void testSubmitOnlyOncePerUser() throws SQLException {
        Question question = createChooseTheBest();
        Exam exam = createExam(question);
        String[] answers = {correctChoice(question)};

        examService.submit(STUDENT, exam.id(), answers);

        Assertions.assertThrows(IllegalStateException.class,
                () -> examService.submit(STUDENT, exam.id(), answers));
        Assertions.assertEquals(1,
                examService.submit("another", exam.id(), answers));
    }

    @Test
    void testSubmitNeedsOneAnswerPerQuestion() throws SQLException {
        Exam exam = createExam(createChooseTheBest());

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> examService.submit(STUDENT, exam.id(), null));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> examService.submit(STUDENT, exam.id(),
                        new String[]{"a", "b"}));
    }

    @Test
    void testUnknownExam() {
        UUID examId = UUID.randomUUID();

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> examService.list(examId, STUDENT));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> examService.submit(STUDENT, examId, new String[0]));
    }

    @Test
    void testInvalidExams() throws SQLException {
        Question saved = createWritten();
        Question unknown = new Question();
        unknown.setId(UUID.randomUUID());

        assertInvalid(null, saved);
        assertInvalid(" ", saved);
        assertInvalid("Exam");
        assertInvalid("Exam", new Question());
        assertInvalid("Exam", unknown);
        assertInvalid("Exam", saved, saved);
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> examService.create("Exam", null, null, TEACHER));
    }

    @Test
    void testQuestionInExamCannotBeDeleted() throws SQLException {
        Question question = createChooseTheBest();
        createExam(question);

        Assertions.assertThrows(IllegalStateException.class,
                () -> questionService.delete(question.getId(),
                        question.getType()));
        Assertions.assertEquals(2, questionService
                .read(question.getId(), null).orElseThrow()
                .getChoices().size());
    }

    private void assertInvalid(final String title,
                               final Question... questions) {
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> examService.create(title, null, questions, TEACHER));
    }

    private Exam createExam(final Question... questions) throws SQLException {
        return examService.create("Exam", "Description", questions, TEACHER);
    }

    private Question createWritten() throws SQLException {
        Question question = newQuestion();
        question.setAnswer("42");
        return save(QuestionType.SINGLE_LINE, question);
    }

    private Question createChooseTheBest() throws SQLException {
        Question question = newQuestion();
        question.setChoices(List.of(choice("Java", true),
                choice("Tamil", false)));
        return save(QuestionType.CHOOSE_THE_BEST, question);
    }

    private Question createMatchTheFollowing() throws SQLException {
        Question question = newQuestion();
        question.setChoices(List.of(choice("Java", false),
                choice("Tamil", false)));
        question.setMatches(List.of(choice("Programming", false),
                choice("Regional", false),
                choice("Universal", false)));
        return save(QuestionType.MATCH_THE_FOLLOWING, question);
    }

    private Question newQuestion() {
        Question question = new Question();
        question.setQuestion("Question");
        question.setExplanation("Explanation");
        return question;
    }

    private QuestionChoice choice(final String label, final boolean answer) {
        return new QuestionChoice(null, null, label, answer);
    }

    private Question save(final QuestionType type, final Question question)
            throws SQLException {
        return questionService.create(List.of("c1"), null, type, null,
                TEACHER, question).orElseThrow();
    }

    private String correctChoice(final Question question) {
        return question.getChoices().stream()
                .filter(QuestionChoice::answer)
                .findFirst().orElseThrow()
                .id().toString();
    }

    private String correctPairs(final Question question) {
        return Stream.concat(question.getChoices().stream(),
                        question.getMatches().stream()
                                .limit(question.getChoices().size()))
                .map(choice -> choice.id().toString())
                .collect(Collectors.joining(","));
    }

    private UUID[] ids(final Question[] questions) {
        return Arrays.stream(questions).map(Question::getId)
                .toArray(UUID[]::new);
    }
}
