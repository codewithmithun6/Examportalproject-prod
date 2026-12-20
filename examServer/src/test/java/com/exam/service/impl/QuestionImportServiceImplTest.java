package com.exam.service.impl;

import com.exam.exam.Question;
import com.exam.exam.Quiz;
import com.exam.repository.QuestionRepository;
import com.exam.repository.QuizRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class QuestionImportServiceImplTest {
    @Mock
    private QuizRepository quizRepository;
    @Mock
    private QuestionRepository questionRepository;

    private QuestionImportServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new QuestionImportServiceImpl(quizRepository, questionRepository);
    }

    @Test
    void importsCsvRowsAndMapsAnswerLettersToOptionValues() throws IOException {
        Quiz quiz = new Quiz();
        when(quizRepository.findById(3L)).thenReturn(Optional.of(quiz));
        MockMultipartFile file = csv("Question,Option A,Option B,Option C,Option D,Correct Answer\n"
                + "\"Question, with comma\",First,Second,Third,Fourth,c\n"
                + ",,,,,\n");

        assertEquals(1, service.importQuestions(3L, file));

        ArgumentCaptor<List<Question>> captor = ArgumentCaptor.forClass(List.class);
        verify(questionRepository).saveAll(captor.capture());
        Question saved = captor.getValue().get(0);
        assertEquals(quiz, saved.getQuiz());
        assertEquals("Question, with comma", saved.getContent());
        assertEquals("First", saved.getOption1());
        assertEquals("Third", saved.getAnswer());
    }

    @Test
    void importsExcelRows() throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            org.apache.poi.ss.usermodel.Sheet sheet = workbook.createSheet();
            String[] headers = {"Question", "Option A", "Option B", "Option C", "Option D", "Correct Answer"};
            org.apache.poi.ss.usermodel.Row header = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                header.createCell(i).setCellValue(headers[i]);
            }
            org.apache.poi.ss.usermodel.Row row = sheet.createRow(1);
            String[] values = {"Q", "A", "B", "C", "D", "D"};
            for (int i = 0; i < values.length; i++) {
                row.createCell(i).setCellValue(values[i]);
            }
            workbook.write(output);
        }

        when(quizRepository.findById(3L)).thenReturn(Optional.of(new Quiz()));
        MockMultipartFile file = new MockMultipartFile(
                "file", "questions.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                output.toByteArray());

        assertEquals(1, service.importQuestions(3L, file));
        verify(questionRepository).saveAll(anyList());
    }

    @Test
    void rejectsUnsupportedFormatAndInvalidHeadersBeforeRepositoryLookup() {
        MockMultipartFile unsupported = new MockMultipartFile("file", "questions.json",
                "application/json", "{}".getBytes());
        MockMultipartFile invalidHeader = csv("Question,Option A,Option B,Option C,Option D,Answer\n");

        assertThrows(IllegalArgumentException.class, () -> service.importQuestions(3L, unsupported));
        assertThrows(IllegalArgumentException.class, () -> service.importQuestions(3L, invalidHeader));

        verify(quizRepository, never()).findById(3L);
        verify(questionRepository, never()).saveAll(anyList());
    }

    @Test
    void rejectsMissingQuizAndInvalidAnswerWithoutSaving() {
        when(quizRepository.findById(3L)).thenReturn(Optional.empty());
        MockMultipartFile valid = csv("Question,Option A,Option B,Option C,Option D,Correct Answer\n"
                + "Q,A,B,C,D,A\n");
        MockMultipartFile invalidAnswer = csv("Question,Option A,Option B,Option C,Option D,Correct Answer\n"
                + "Q,A,B,C,D,E\n");

        assertThrows(IllegalArgumentException.class, () -> service.importQuestions(3L, valid));

        when(quizRepository.findById(3L)).thenReturn(Optional.of(new Quiz()));
        assertThrows(IllegalArgumentException.class, () -> service.importQuestions(3L, invalidAnswer));
        verify(questionRepository, never()).saveAll(anyList());
    }

    @Test
    void rejectsIncompleteRowsAndFilesWithNoQuestions() {
        when(quizRepository.findById(3L)).thenReturn(Optional.of(new Quiz()));
        MockMultipartFile incomplete = csv("Question,Option A,Option B,Option C,Option D,Correct Answer\n"
                + "Q,A,B\n");
        MockMultipartFile headerOnly = csv("Question,Option A,Option B,Option C,Option D,Correct Answer\n");

        assertThrows(IllegalArgumentException.class, () -> service.importQuestions(3L, incomplete));
        assertThrows(IllegalArgumentException.class, () -> service.importQuestions(3L, headerOnly));

        verify(questionRepository, never()).saveAll(anyList());
    }

    @Test
    void acceptsUtf8BomAndTabDelimitedText() throws IOException {
        when(quizRepository.findById(3L)).thenReturn(Optional.of(new Quiz()));
        MockMultipartFile file = new MockMultipartFile("file", "questions.txt", "text/plain",
                ("\uFEFFQuestion\tOption A\tOption B\tOption C\tOption D\tCorrect Answer\n"
                        + "Q\tA\tB\tC\tD\tb\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));

        assertEquals(1, service.importQuestions(3L, file));

        ArgumentCaptor<List<Question>> captor = ArgumentCaptor.forClass(List.class);
        verify(questionRepository).saveAll(captor.capture());
        assertEquals("B", captor.getValue().get(0).getAnswer());
    }

    @Test
    void enforcesTheMaximumQuestionCountWithoutPersistingPartialImports() {
        StringBuilder contents = new StringBuilder("Question,Option A,Option B,Option C,Option D,Correct Answer\n");
        for (int i = 0; i < 501; i++) {
            contents.append("Q").append(i).append(",A,B,C,D,A\n");
        }
        when(quizRepository.findById(3L)).thenReturn(Optional.of(new Quiz()));

        assertThrows(IllegalArgumentException.class, () -> service.importQuestions(3L, csv(contents.toString())));

        verify(questionRepository, never()).saveAll(anyList());
    }

    @Test
    void rejectsEmptyAndOversizedUploads() {
        MockMultipartFile empty = new MockMultipartFile("file", "empty.csv", "text/csv", new byte[0]);
        MockMultipartFile oversized = new MockMultipartFile("file", "large.csv", "text/csv",
                new byte[5 * 1024 * 1024 + 1]);

        assertThrows(IllegalArgumentException.class, () -> service.importQuestions(3L, empty));
        assertThrows(IllegalArgumentException.class, () -> service.importQuestions(3L, oversized));
        verify(quizRepository, never()).findById(3L);
    }

    private MockMultipartFile csv(String contents) {
        return new MockMultipartFile("file", "questions.csv", "text/csv",
                contents.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
