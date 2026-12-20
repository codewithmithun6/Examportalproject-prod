import { ComponentFixture, TestBed } from '@angular/core/testing';
import { CommonModule } from '@angular/common';
import { NO_ERRORS_SCHEMA } from '@angular/core';
import { MatDialog } from '@angular/material/dialog';
import { ActivatedRoute, Router } from '@angular/router';
import { RouterTestingModule } from '@angular/router/testing';
import { ActiveQuizSession, QuestionService } from 'src/app/services/question.service';
import { LoginService } from 'src/app/services/login.service';
import { Subject, of, throwError } from 'rxjs';
import Swal from 'sweetalert2';

import { StartComponent } from './start.component';

describe('StartComponent', () => {
  let component: StartComponent;
  let fixture: ComponentFixture<StartComponent>;
  let questionService: jasmine.SpyObj<QuestionService>;
  let sessionResponse: Subject<ActiveQuizSession>;

  const createSession = (): ActiveQuizSession => ({
    quizId: 10,
    questionIds: [11, 12],
    answers: {},
    expiresAtEpochMs: Date.now() + 120000
  });

  const createQuestions = () => [
    {
      quesId: 11,
      content: 'First question',
      option1: 'A',
      option2: 'B',
      option3: 'C',
      option4: 'D',
      givenAnswer: '',
      quiz: {
        qId: 10,
        title: 'Sample quiz',
        maxMarks: '10',
        numberOfQuestions: '2',
        category: { title: 'Java' }
      }
    },
    {
      quesId: 12,
      content: 'Second question',
      option1: 'One',
      option2: 'Two',
      option3: 'Three',
      option4: 'Four',
      givenAnswer: '',
      quiz: {
        qId: 10,
        title: 'Sample quiz',
        maxMarks: '10',
        numberOfQuestions: '2',
        category: { title: 'Java' }
      }
    }
  ];

  const loadSession = () => {
    sessionResponse.next(createSession());
    sessionResponse.complete();
    fixture.detectChanges();
  };

  beforeEach(() => {
    localStorage.removeItem('activeQuiz:learner:10');
    sessionResponse = new Subject<ActiveQuizSession>();
    questionService = jasmine.createSpyObj<QuestionService>(
      'QuestionService',
      ['getActiveQuizSession', 'getActiveQuizQuestions', 'saveActiveQuizAnswers', 'evalQuiz']
    );
    questionService.getActiveQuizSession.and.returnValue(sessionResponse.asObservable());
    questionService.getActiveQuizQuestions.and.returnValue(of(createQuestions()));
    questionService.saveActiveQuizAnswers.and.returnValue(of(createSession()));
    questionService.evalQuiz.and.returnValue(of({}));

    TestBed.configureTestingModule({
      imports: [CommonModule, RouterTestingModule],
      declarations: [StartComponent],
      schemas: [NO_ERRORS_SCHEMA],
      providers: [
        { provide: QuestionService, useValue: questionService },
        { provide: LoginService, useValue: { getUser: () => ({ userName: 'learner' }) } },
        { provide: MatDialog, useValue: { open: () => ({ afterClosed: () => of(undefined) }) } },
        {
          provide: ActivatedRoute,
          useValue: {
            snapshot: { params: { qid: '10' }, queryParams: {} }
          }
        }
      ]
    });
    fixture = TestBed.createComponent(StartComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('shows a loading timer before the saved session is loaded', () => {
    expect(component.getFormatedTime()).toBe('Loading...');
  });

  it('formats the remaining time consistently with padded seconds', () => {
    component.timer = 65;
    expect(component.getFormatedTime()).toBe('01:05');

    component.timer = 5;
    expect(component.getFormatedTime()).toBe('00:05');
  });

  it('calculates a bounded time bar from the quiz duration', () => {
    component.questions = createQuestions();
    component.timer = 120;
    expect(component.timeRemainingPercentage).toBe(50);

    component.timer = 300;
    expect(component.timeRemainingPercentage).toBe(100);

    component.timer = 0;
    expect(component.timeRemainingPercentage).toBe(0);
  });

  it('shows one question and selects an answer without submitting or navigating', () => {
    loadSession();

    const optionButtons = fixture.nativeElement.querySelectorAll('.answer-option') as NodeListOf<HTMLButtonElement>;
    expect(optionButtons.length).toBe(4);
    expect(fixture.nativeElement.querySelectorAll('.question-number').length).toBe(2);
    expect(fixture.nativeElement.textContent).toContain('First question');
    expect(fixture.nativeElement.textContent).not.toContain('Second question');

    const initialUrl = TestBed.inject(Router).url;
    optionButtons[1].click();
    fixture.detectChanges();

    expect(component.questions[0].givenAnswer).toBe('B');
    expect(optionButtons[1].getAttribute('aria-pressed')).toBe('true');
    expect(component.isSubmit).toBeFalse();
    expect(TestBed.inject(Router).url).toBe(initialUrl);
    expect(questionService.evalQuiz).not.toHaveBeenCalled();
  });

  it('saves the full answer map before moving to the next question', () => {
    loadSession();
    component.selectAnswer(component.currentQuestion, 'B');

    expect(questionService.saveActiveQuizAnswers).not.toHaveBeenCalled();

    component.saveAndNext();
    fixture.detectChanges();

    expect(questionService.saveActiveQuizAnswers).toHaveBeenCalledWith(10, { 11: 'B' });
    expect(component.currentQuestionIndex).toBe(1);
    expect(fixture.nativeElement.textContent).toContain('Second question');
    expect(fixture.nativeElement.textContent).not.toContain('First question');
  });

  it('navigates back to the previous question without losing its answer', () => {
    loadSession();
    component.selectAnswer(component.currentQuestion, 'B');
    component.saveAndNext();

    component.previousQuestion();

    expect(component.currentQuestionIndex).toBe(0);
    expect(component.currentQuestion.givenAnswer).toBe('B');
  });

  it('navigates from the question palette and tracks skipped and answered questions', () => {
    loadSession();

    expect(component.questionStatus(0)).toBe('not-answered');
    expect(component.questionStatus(1)).toBe('not-visited');

    const secondQuestionButton = fixture.nativeElement.querySelector('[data-question-index="1"]') as HTMLButtonElement;
    secondQuestionButton.click();
    fixture.detectChanges();
    component.selectAnswer(component.currentQuestion, 'Two');

    expect(component.currentQuestionIndex).toBe(1);
    expect(component.questionStatus(0)).toBe('skipped');
    expect(component.questionStatus(1)).toBe('answered');
  });

  it('marks a question for review and keeps that state in local progress', () => {
    loadSession();

    const markButton = fixture.nativeElement.querySelector('.mark-action') as HTMLButtonElement;
    markButton.click();
    fixture.detectChanges();

    const progress = JSON.parse(localStorage.getItem('activeQuiz:learner:10') || '{}');
    expect(component.questionStatus(0)).toBe('marked');
    expect(component.markedCount).toBe(1);
    expect(progress.markedQuestionIds).toEqual([11]);
  });

  it('clears the current answer without clearing its marked status', () => {
    loadSession();
    component.selectAnswer(component.currentQuestion, 'B');
    component.toggleCurrentQuestionMarked();
    fixture.detectChanges();

    const clearButton = fixture.nativeElement.querySelector('.clear-action') as HTMLButtonElement;
    clearButton.click();
    fixture.detectChanges();

    expect(component.currentQuestion.givenAnswer).toBe('');
    expect(component.questionStatus(0)).toBe('marked');
  });

  it('stays on the current question and reports an error when saving fails', () => {
    loadSession();
    component.selectAnswer(component.currentQuestion, 'B');
    questionService.saveActiveQuizAnswers.and.returnValue(throwError(() => new Error('offline')));
    const showSaveError = spyOn(Swal, 'fire').and.returnValue(Promise.resolve({} as any));

    component.saveAndNext();

    expect(component.currentQuestionIndex).toBe(0);
    expect(showSaveError).toHaveBeenCalledWith(
      'Unable to save answer',
      'Your answer is stored on this device, but could not be saved to the server. Check your connection and try again.',
      'error'
    );
  });
});
