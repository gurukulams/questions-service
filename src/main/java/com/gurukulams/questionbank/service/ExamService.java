package com.gurukulams.questionbank.service;

import com.gurukulams.questionbank.DataManager;
import com.gurukulams.questionbank.model.Answer;
import com.gurukulams.questionbank.model.Exam;
import com.gurukulams.questionbank.model.ExamQuestions;
import com.gurukulams.questionbank.model.QuestionChoice;
import com.gurukulams.questionbank.payload.Question;
import com.gurukulams.questionbank.store.AnswerStore;
import com.gurukulams.questionbank.store.ExamQuestionsStore;
import com.gurukulams.questionbank.store.ExamStore;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Service For conducting and evaluating the exams.
 */
public class ExamService {
    /**
     * Store questions.
     */
    private final QuestionService questionService;

    /**
     * Validates answers.
     */
    private final AnswerService answerService;

    /**
     * Datasource for persistence.
     */
    private final DataSource dataSource;

    /**
     * ExamStore.
     */
    private final ExamStore examStore;

    /**
     * ExamQuestionsStore.
     */
    private final ExamQuestionsStore examQuestionsStore;

    /**
     * AnswerStore.
     */
    private final AnswerStore answerStore;

    /**
     * Builds Exam Service.
     * @param theQuestionService
     * @param theAnswerService
     * @param dataManager
     * @param theDataSource
     */
    public ExamService(final QuestionService theQuestionService,
                       final AnswerService theAnswerService,
                       final DataManager dataManager,
                       final DataSource theDataSource) {
        this.questionService = theQuestionService;
        this.answerService = theAnswerService;
        this.dataSource = theDataSource;
        this.examStore = dataManager.getExamStore();
        this.examQuestionsStore = dataManager.getExamQuestionsStore();
        this.answerStore = dataManager.getAnswerStore();
    }

    /**
     * Creates an Exam from saved questions.
     * @param title
     * @param description
     * @param questions in the order they are to be asked
     * @param createdBy
     * @return exam
     */
    public Exam create(final String title,
                       final String description,
                       final Question[] questions,
                       final String createdBy) throws SQLException {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Title is mandatory");
        }
        if (questions == null || questions.length == 0) {
            throw new IllegalArgumentException("Questions are mandatory");
        }

        final UUID examId = UUID.randomUUID();
        final LocalDateTime now = LocalDateTime.now();
        final List<ExamQuestions> examQuestions = new ArrayList<>();

        for (int i = 0; i < questions.length; i++) {
            final UUID questionId = questions[i].getId();
            if (questionId == null
                    || questionService.read(questionId, null).isEmpty()) {
                throw new IllegalArgumentException(
                        "Question is not saved : " + questionId);
            }
            if (examQuestions.stream().anyMatch(examQuestion ->
                    examQuestion.questionId().equals(questionId))) {
                throw new IllegalArgumentException(
                        "Question is repeated : " + questionId);
            }
            examQuestions.add(new ExamQuestions(examId, questionId,
                    (long) i, now));
        }

        final Exam exam = new Exam(examId, title, description, now,
                createdBy, null, null);
        this.examStore.insert().values(exam).execute(this.dataSource);
        this.examQuestionsStore.insert().values(examQuestions)
                .execute(this.dataSource);
        return exam;
    }

    /**
     * List Exam Questions. Only the creator of the exam gets the answers.
     * For others, matches are shuffled.
     * @param examId
     * @param userName
     * @return questions
     */
    public Question[] list(final UUID examId,
                           final String userName) throws SQLException {
        final boolean isCreator = readExam(examId).createdBy()
                .equals(userName);
        final List<Question> questions = new ArrayList<>();

        for (ExamQuestions examQuestion : listExamQuestions(examId)) {
            final Question question = this.questionService
                    .read(examQuestion.questionId(), null)
                    .orElseThrow();
            if (!isCreator) {
                hideAnswers(question);
            }
            questions.add(question);
        }
        return questions.toArray(Question[]::new);
    }

    /**
     * Saves the answers of a user and scores them. A user can submit an exam
     * only once. Questions that cannot be graded automatically add nothing
     * to the score.
     *
     * @param userName the user name
     * @param examId   the exam id
     * @param answers  one per question, in the order of the exam questions.
     *                 null for an unanswered question.
     * @return number of correct answers
     */
    public final int submit(final String userName,
                            final UUID examId,
                            final String[] answers) throws SQLException {
        readExam(examId);
        final List<ExamQuestions> examQuestions = listExamQuestions(examId);
        if (answers == null || answers.length != examQuestions.size()) {
            throw new IllegalArgumentException(
                    "Expected " + examQuestions.size() + " answers");
        }
        if (isSubmitted(userName, examId)) {
            throw new IllegalStateException("Exam is already submitted");
        }

        final List<Answer> submittedAnswers = new ArrayList<>();
        int score = 0;

        for (int i = 0; i < answers.length; i++) {
            final UUID questionId = examQuestions.get(i).questionId();
            final String answer = answers[i] == null ? "" : answers[i];
            if (!answer.isEmpty()
                    && this.answerService.answer(questionId, answer)) {
                score++;
            }
            submittedAnswers.add(new Answer(UUID.randomUUID(), examId,
                    questionId, userName, answer));
        }

        // A single statement, so either all the answers are saved or none
        this.answerStore.insert().values(submittedAnswers)
                .execute(this.dataSource);
        return score;
    }

    private Exam readExam(final UUID examId) throws SQLException {
        return this.examStore.select(this.dataSource, examId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Exam not found : " + examId));
    }

    private List<ExamQuestions> listExamQuestions(final UUID examId)
            throws SQLException {
        final List<ExamQuestions> examQuestions =
                new ArrayList<>(this.examQuestionsStore.select()
                        .where(ExamQuestionsStore.examId().eq(examId))
                        .execute(this.dataSource));
        examQuestions.sort(Comparator.comparing(ExamQuestions::position));
        return examQuestions;
    }

    private boolean isSubmitted(final String userName, final UUID examId)
            throws SQLException {
        return !this.answerStore.select()
                .where(AnswerStore.examId().eq(examId)
                        .and().userName().eq(userName))
                .execute(this.dataSource)
                .isEmpty();
    }

    private void hideAnswers(final Question question) {
        question.setAnswer(null);
        question.setExplanation(null);
        if (question.getChoices() != null) {
            question.setChoices(withoutAnswers(question.getChoices()));
        }
        if (question.getMatches() != null) {
            final List<QuestionChoice> matches =
                    withoutAnswers(question.getMatches());
            Collections.shuffle(matches);
            question.setMatches(matches);
        }
    }

    private List<QuestionChoice> withoutAnswers(
            final List<QuestionChoice> choices) {
        return new ArrayList<>(choices.stream()
                .map(choice -> choice.withAnswer(null))
                .toList());
    }
}
