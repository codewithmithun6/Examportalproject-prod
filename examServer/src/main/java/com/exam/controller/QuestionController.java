package com.exam.controller;

import com.exam.exam.Question;
import com.exam.exam.Quiz;
import com.exam.dto.ActiveQuizAnswersRequest;
import com.exam.dto.ActiveQuizSessionRequest;
import com.exam.service.ActiveQuizSessionService;
import com.exam.service.ActiveQuizSessionExpiredException;
import com.exam.service.ActiveQuizSessionNotFoundException;
import com.exam.service.QuestionService;
import com.exam.service.QuestionImportService;
import com.exam.service.QuizAttemptService;
import com.exam.service.QuizService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.Principal;
import java.util.*;

@RestController
@RequestMapping("/question")
@CrossOrigin("*")
public class QuestionController {

    @Autowired
    private QuestionService questionService;

    @Autowired
    private QuizService quizService;

    @Autowired
    private QuizAttemptService quizAttemptService;

    @Autowired
    private QuestionImportService questionImportService;

    @Autowired
    private ActiveQuizSessionService activeQuizSessionService;

    // add question service

    @PostMapping("/")
    public ResponseEntity<Question>  addQuestion(@RequestBody Question question){
        return ResponseEntity.ok(this.questionService.addQuestion(question));
    }

    @PreAuthorize("hasAuthority('ADMIN')")
    @PostMapping(value = "/import/{quizId}", consumes = "multipart/form-data")
    public ResponseEntity<?> importQuestions(@PathVariable Long quizId,
                                             @RequestParam("file") MultipartFile file) {
        try {
            int importedCount = questionImportService.importQuestions(quizId, file);
            return ResponseEntity.ok(Collections.singletonMap("importedCount", importedCount));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Collections.singletonMap("message", ex.getMessage()));
        } catch (IOException ex) {
            return ResponseEntity.badRequest().body(Collections.singletonMap("message", "Unable to read the uploaded file"));
        }
    }

    // update question

    @PutMapping("/")
    public ResponseEntity<Question> updateQuestion(@RequestBody Question question){
        return ResponseEntity.ok(this.questionService.updateQuestion(question));
    }

    // get all question of any quiz

    @GetMapping("/quiz/{quizId}")
    public ResponseEntity<?> getQuestionsOfQuiz(@PathVariable("quizId") Long quizId){

//        Quiz quiz = new Quiz();
//        quiz.setqId(quizId);
//        Set<Question> questionsOfQuiz = this.questionService.getQuestionsOfQuiz(quiz);
//        return ResponseEntity.ok(questionsOfQuiz);

        Quiz quiz = this.quizService.getQuiz(quizId);
        Set<Question> questions = quiz.getQuestions();
        List<Question> list = new ArrayList<>(questions);
        int requestedQuestionCount = Integer.parseInt(quiz.getNumberOfQuestions());

        if (list.size() > requestedQuestionCount) {
            list = new ArrayList<>(list.subList(0, requestedQuestionCount));
        }


        Collections.shuffle(list);
        return ResponseEntity.ok(list);
    }

    // get all question of any quiz for admin

    @GetMapping("/quiz/all/{quizId}")
    public ResponseEntity<?> getQuestionsOfQuizAdmin(@PathVariable("quizId") Long quizId){

        Quiz quiz = new Quiz();
        quiz.setqId(quizId);
        Set<Question> questionsOfQuiz = this.questionService.getQuestionsOfQuiz(quiz);
        return ResponseEntity.ok(questionsOfQuiz);


//        return ResponseEntity.ok(list);
    }


    // get single question
    @GetMapping("/{quesId}")
    public Question getQuestion(@PathVariable("quesId") Long quesId){
        return this.questionService.getQuestion(quesId);
    }

//    delete question

    @DeleteMapping("/{quesId}")
    public void deleteQuestion(@PathVariable("quesId") Long quesId){
        this.questionService.deleteQuestion(quesId);
    }

    // eval quiz
    @PostMapping("/eval-quiz")
    public ResponseEntity<?> evalQuiz(@RequestBody List<Question> questions, Principal principal){
        try {
            Map<String, Object> result = quizAttemptService.evaluateAndSave(questions, principal.getName());
            if (questions != null && !questions.isEmpty()
                    && questions.get(0).getQuiz() != null
                    && questions.get(0).getQuiz().getqId() != null) {
                activeQuizSessionService.clearSession(principal.getName(), questions.get(0).getQuiz().getqId());
            }
            return ResponseEntity.ok(result);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    @PostMapping("/resume/{quizId}")
    public ResponseEntity<?> startOrResumeTest(@PathVariable Long quizId,
                                               @RequestBody ActiveQuizSessionRequest request,
                                               Principal principal) {
        try {
            return ResponseEntity.ok(activeQuizSessionService.startOrResume(principal.getName(), quizId, request));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    @GetMapping("/resume/{quizId}")
    public ResponseEntity<?> getActiveTest(@PathVariable Long quizId, Principal principal) {
        try {
            return ResponseEntity.ok(activeQuizSessionService.getActiveSession(principal.getName(), quizId));
        } catch (ActiveQuizSessionExpiredException ex) {
            return ResponseEntity.status(410).body(ex.getMessage());
        } catch (ActiveQuizSessionNotFoundException ex) {
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/resume")
    public ResponseEntity<?> getActiveTests(Principal principal) {
        return ResponseEntity.ok(activeQuizSessionService.getActiveSessions(principal.getName()));
    }

    @GetMapping("/resume/{quizId}/questions")
    public ResponseEntity<?> getActiveTestQuestions(@PathVariable Long quizId, Principal principal) {
        try {
            return ResponseEntity.ok(activeQuizSessionService.getSessionQuestions(principal.getName(), quizId));
        } catch (ActiveQuizSessionExpiredException ex) {
            return ResponseEntity.status(410).body(ex.getMessage());
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.notFound().build();
        }
    }

    @PutMapping("/resume/{quizId}")
    public ResponseEntity<?> saveActiveTestAnswers(@PathVariable Long quizId,
                                                   @RequestBody ActiveQuizAnswersRequest request,
                                                   Principal principal) {
        try {
            return ResponseEntity.ok(activeQuizSessionService.saveAnswers(principal.getName(), quizId, request));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    @DeleteMapping("/resume/{quizId}")
    public ResponseEntity<?> clearActiveTest(@PathVariable Long quizId, Principal principal) {
        activeQuizSessionService.clearSession(principal.getName(), quizId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/attempts")
    public ResponseEntity<?> getMyAttempts(Principal principal) {
        return ResponseEntity.ok(quizAttemptService.getUserAttempts(principal.getName()));
    }

    @PreAuthorize("hasAuthority('ADMIN')")
    @GetMapping("/attempts/all")
    public ResponseEntity<?> getAllAttempts(@RequestParam(name = "quizId", required = false) Long quizId) {
        return ResponseEntity.ok(quizAttemptService.getAllAttempts(quizId));
    }
}
