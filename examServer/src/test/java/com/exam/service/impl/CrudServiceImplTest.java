package com.exam.service.impl;

import com.exam.exam.Category;
import com.exam.exam.Question;
import com.exam.exam.Quiz;
import com.exam.repository.CategoryRepository;
import com.exam.repository.QuestionRepository;
import com.exam.repository.QuizRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CrudServiceImplTest {
    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private QuizRepository quizRepository;
    @Mock
    private QuestionRepository questionRepository;

    @InjectMocks
    private CategoryServiceImpl categoryService;
    @InjectMocks
    private QuizServiceImpl quizService;
    @InjectMocks
    private QuestionServiceImpl questionService;

    @Test
    void categoryOperationsDelegateAndMissingCategoryIsExplicit() {
        Category category = new Category("Framework", "Framework topics");
        when(categoryRepository.save(category)).thenReturn(category);
        when(categoryRepository.findAll()).thenReturn(Arrays.asList(category));
        when(categoryRepository.findById(5L)).thenReturn(Optional.of(category));

        assertSame(category, categoryService.addCategory(category));
        assertSame(category, categoryService.updateCategory(category));
        assertEquals(1, categoryService.getCategories().size());
        assertSame(category, categoryService.getCategory(5L));

        when(categoryRepository.findById(404L)).thenReturn(Optional.empty());
        assertThrows(NoSuchElementException.class, () -> categoryService.getCategory(404L));
    }

    @Test
    void categoryDeleteUsesTheRequestedId() {
        categoryService.deleteCategory(17L);

        ArgumentCaptor<Category> captor = ArgumentCaptor.forClass(Category.class);
        verify(categoryRepository).delete(captor.capture());
        assertEquals(17L, captor.getValue().getCid());
    }

    @Test
    void quizSearchTrimsTermsAndFallsBackToAllForBlankInput() {
        Quiz quiz = new Quiz();
        List<Quiz> quizzes = Collections.singletonList(quiz);
        when(quizRepository.searchByText("Spring")).thenReturn(quizzes);
        when(quizRepository.findAll()).thenReturn(quizzes);
        when(quizRepository.findByActive(true)).thenReturn(quizzes);

        assertSame(quizzes, quizService.searchQuizzes("  Spring  "));
        assertSame(quizzes, quizService.searchQuizzes("  "));
        assertSame(quizzes, quizService.searchQuizzes(null));
        assertSame(quizzes, quizService.getActiveQuizzes());

        verify(quizRepository).searchByText("Spring");
        verify(quizRepository, org.mockito.Mockito.times(2)).findAll();
    }

    @Test
    void quizFiltersUseTheRequestedCategoryAndActiveFlag() {
        Category category = new Category();
        List<Quiz> quizzes = Collections.singletonList(new Quiz());
        when(quizRepository.findByCategory(category)).thenReturn(quizzes);
        when(quizRepository.findByCategoryAndActive(category, true)).thenReturn(quizzes);

        assertSame(quizzes, quizService.getQuizzesOfCategory(category));
        assertSame(quizzes, quizService.getActiveQuizzesOfCategory(category));

        verify(quizRepository).findByCategory(category);
        verify(quizRepository).findByCategoryAndActive(category, true);
    }

    @Test
    void questionOperationsDelegateAndDeleteUsesTheRequestedId() {
        Question question = new Question();
        Quiz quiz = new Quiz();
        Set<Question> questions = Collections.singleton(question);
        when(questionRepository.save(question)).thenReturn(question);
        when(questionRepository.findAll()).thenReturn(Collections.singletonList(question));
        when(questionRepository.findById(9L)).thenReturn(Optional.of(question));
        when(questionRepository.findByQuiz(quiz)).thenReturn(questions);
        when(questionRepository.getOne(9L)).thenReturn(question);

        assertSame(question, questionService.addQuestion(question));
        assertSame(question, questionService.updateQuestion(question));
        assertEquals(1, questionService.getQuestions().size());
        assertSame(question, questionService.getQuestion(9L));
        assertSame(questions, questionService.getQuestionsOfQuiz(quiz));
        assertSame(question, questionService.get(9L));

        questionService.deleteQuestion(9L);
        ArgumentCaptor<Question> captor = ArgumentCaptor.forClass(Question.class);
        verify(questionRepository).delete(captor.capture());
        assertEquals(9L, captor.getValue().getQuesId());
    }
}
