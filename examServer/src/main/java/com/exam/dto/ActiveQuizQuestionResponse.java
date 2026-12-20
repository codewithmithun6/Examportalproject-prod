package com.exam.dto;

import com.exam.exam.Question;
import com.exam.exam.Quiz;

public class ActiveQuizQuestionResponse {
    private Long quesId;
    private String content;
    private String image;
    private String option1;
    private String option2;
    private String option3;
    private String option4;
    private String givenAnswer;
    private QuizDetails quiz;

    public ActiveQuizQuestionResponse(Question question) {
        this.quesId = question.getQuesId();
        this.content = question.getContent();
        this.image = question.getImage();
        this.option1 = question.getOption1();
        this.option2 = question.getOption2();
        this.option3 = question.getOption3();
        this.option4 = question.getOption4();
        this.givenAnswer = question.getGivenAnswer();

        Quiz sourceQuiz = question.getQuiz();
        if (sourceQuiz != null) {
            this.quiz = new QuizDetails(
                    sourceQuiz.getqId(),
                    sourceQuiz.getTitle(),
                    sourceQuiz.getMaxMarks(),
                    sourceQuiz.getCategory() == null ? null : sourceQuiz.getCategory().getTitle());
        }
    }

    public Long getQuesId() { return quesId; }
    public String getContent() { return content; }
    public String getImage() { return image; }
    public String getOption1() { return option1; }
    public String getOption2() { return option2; }
    public String getOption3() { return option3; }
    public String getOption4() { return option4; }
    public String getGivenAnswer() { return givenAnswer; }
    public QuizDetails getQuiz() { return quiz; }

    public static class QuizDetails {
        private final Long qId;
        private final String title;
        private final String maxMarks;
        private final CategoryDetails category;

        public QuizDetails(Long qId, String title, String maxMarks, String categoryTitle) {
            this.qId = qId;
            this.title = title;
            this.maxMarks = maxMarks;
            this.category = categoryTitle == null ? null : new CategoryDetails(categoryTitle);
        }

        public Long getqId() { return qId; }
        public String getTitle() { return title; }
        public String getMaxMarks() { return maxMarks; }
        public CategoryDetails getCategory() { return category; }
    }

    public static class CategoryDetails {
        private final String title;

        public CategoryDetails(String title) {
            this.title = title;
        }

        public String getTitle() { return title; }
    }
}
