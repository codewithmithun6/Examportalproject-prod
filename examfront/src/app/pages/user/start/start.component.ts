import { LocationStrategy } from '@angular/common';
import { Component, ElementRef, OnDestroy, OnInit, ViewChild } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { MatDialog } from '@angular/material/dialog';
import { ActiveQuizSession, QuestionService } from 'src/app/services/question.service';
import { LoginService } from 'src/app/services/login.service';
import { ExamFeedbackDialogComponent, ExamFeedbackDialogData } from '../feedback/exam-feedback-dialog.component';
import Swal from 'sweetalert2';

interface LocalQuizProgress {
  answers: { [questionId: number]: string };
  markedQuestionIds?: number[];
  visitedQuestionIds?: number[];
  skippedQuestionIds?: number[];
}

@Component({
  selector: 'app-start',
  templateUrl: './start.component.html',
  styleUrls: ['./start.component.css']
})
export class StartComponent implements OnInit, OnDestroy{
  [x: string]: any;

  @ViewChild('questionGrid') private questionGrid?: ElementRef<HTMLElement>;

  qid:any;
  questions:any;
  currentQuestionIndex = 0;

  marksGot=0;
  totalMarks=0;
  correctAnswers=0;
  attempted = 0;
  unattempted = 0;
  wrongAnswers = 0;
  percentage = 0;
  attemptId: number | null = null;
  isSubmit=false;
  user: any;

  timer:any;
  private timerInterval: any;
  private expiresAtEpochMs = 0;
  private sessionKey = '';
  private answersDirty = false;
  private answerSaveInProgress = false;
  private pendingSaveAction: 'next' | 'submit' | null = null;
  private testCompleted = false;
  private evaluationStarted = false;
  private previousDocumentTitle = '';
  private handleOnline = () => {
    this.saveAnswersToServer();
    if (this.timer <= 0 && this.questions?.length) {
      this.evalQuiz();
    }
  };

  constructor(
    private locationSt: LocationStrategy,
    private _route: ActivatedRoute,
    private router: Router,
    private _question: QuestionService,
    private login: LoginService,
    private dialog: MatDialog
  ){}
  ngOnInit(): void {

    this.preventBackButton();
    this.qid = this._route.snapshot.params['qid'];
    this.user = this.login.getUser();
    this.sessionKey = `activeQuiz:${this.user?.userName || 'learner'}:${this.qid}`;
    window.addEventListener('online', this.handleOnline);
    if (history.state?.startNewAttempt) {
      const state = { ...history.state };
      delete state.startNewAttempt;
      history.replaceState(state, '', window.location.href);
      this.loadQuestionsForNewSession();
    } else {
      this.resumeOrStartQuiz();
    }
  }

  private resumeOrStartQuiz(): void {
    this._question.getActiveQuizSession(Number(this.qid)).subscribe({
      next: (session) => this.loadSessionQuestions(session),
      error: (error) => {
        if (error.status === 404) {
          this.loadQuestionsForNewSession();
          return;
        }
        if (error.status === 410) {
          this.loadQuestionsForNewSession();
          return;
        }
        console.error('Unable to check for a saved test', error);
        Swal.fire('Unable to resume test', 'Please reconnect and try again. Your saved test has not been restarted.', 'error');
      }
    });
  }

  private loadQuestionsForNewSession(): void {
    this._question.getQuestionsOfQuizForTest(this.qid).subscribe(
      (data:any)=>{
        if (!Array.isArray(data) || data.length === 0) {
          Swal.fire('Unable to start test', 'This quiz has no available questions.', 'error');
          return;
        }
        const questionIds = data.map((question: any) => Number(question.quesId));
        this._question.startOrResumeQuiz(Number(this.qid), questionIds).subscribe({
          next: (session) => this.loadSessionQuestions(session),
          error: (error) => {
            console.error('Unable to persist the test session', error);
            Swal.fire('Unable to start test', 'The test could not be saved. Check your connection and try again.', 'error');
          }
        });
      },
      (error)=>{
        console.error(error);
        Swal.fire("Error !!", "Error in loading questions of quiz", 'error');
      }
    );
  }

  private loadSessionQuestions(session: ActiveQuizSession): void {
    this._question.getActiveQuizQuestions(Number(this.qid)).subscribe({
      next: (questions) => {
        this.questions = questions;
        this.currentQuestionIndex = 0;
        const serverAnswers = session.answers || {};
        const cached = this.readLocalProgress(session.expiresAtEpochMs);
        const markedIds = new Set(cached?.markedQuestionIds || []);
        const visitedIds = new Set(cached?.visitedQuestionIds || []);
        const skippedIds = new Set(cached?.skippedQuestionIds || []);
        this.questions.forEach((question: any, index: number) => {
          const questionId = Number(question.quesId);
          question.givenAnswer = cached?.answers[questionId] ?? serverAnswers[questionId] ?? '';
          question.markedForReview = markedIds.has(questionId);
          question.visited = visitedIds.has(questionId) || index === 0
            || !!question.givenAnswer || question.markedForReview;
          question.skipped = skippedIds.has(questionId) && !question.givenAnswer && !question.markedForReview;
        });
        this.answersDirty = !!cached
          && JSON.stringify(cached.answers) !== JSON.stringify(serverAnswers);
        this.expiresAtEpochMs = session.expiresAtEpochMs;
        this.timer = Math.max(0, Math.ceil((this.expiresAtEpochMs - Date.now()) / 1000));
        this.persistLocalProgress();
        this.startTimer();
      },
      error: (error) => {
        console.error('Unable to load saved test questions', error);
        if (error.status === 410) {
          Swal.fire('Test time expired', 'This test can no longer be resumed because its time limit has passed.', 'warning')
            .then(() => this.router.navigate(['/user-dashboard/0']));
          return;
        }
        if (error.status === 404) {
          Swal.fire('Saved test unavailable', 'The saved session or one of its questions is no longer available. Return to quizzes and start a new test.', 'warning')
            .then(() => this.router.navigate(['/user-dashboard/0']));
          return;
        }
        const status = error.status ? ` (HTTP ${error.status})` : '';
        Swal.fire('Unable to resume test', `The saved questions could not be loaded. Reconnect and reload this page to retry.${status}`, 'error');
      }
    });
  }

  onAnswerChanged(): void {
    this.answersDirty = true;
    this.persistLocalProgress();
  }

  get currentQuestion(): any {
    return this.questions?.[this.currentQuestionIndex];
  }

  get currentQuestionOptions(): { label: string; value: string }[] {
    if (!this.currentQuestion) {
      return [];
    }
    return [
      this.currentQuestion.option1,
      this.currentQuestion.option2,
      this.currentQuestion.option3,
      this.currentQuestion.option4
    ].map((value, index) => ({
      label: String.fromCharCode(65 + index),
      value: value ?? ''
    }));
  }

  trackByOptionIndex(index: number): number {
    return index;
  }

  get isLastQuestion(): boolean {
    return !!this.questions?.length && this.currentQuestionIndex === this.questions.length - 1;
  }

  get isSavingAnswers(): boolean {
    return this.answerSaveInProgress || this.pendingSaveAction !== null;
  }

  get pointsPerQuestion(): number {
    const maxMarks = Number(this.quiz?.maxMarks);
    const questionCount = Number(this.quiz?.numberOfQuestions) || this.questions?.length || 0;
    return Number.isFinite(maxMarks) && questionCount > 0 ? maxMarks / questionCount : 0;
  }

  get answeredCount(): number {
    return (this.questions || []).filter((question: any) => !!question.givenAnswer).length;
  }

  get markedCount(): number {
    return (this.questions || []).filter((question: any) => !!question.markedForReview).length;
  }

  get skippedCount(): number {
    return (this.questions || []).filter((question: any) => question.skipped && !question.givenAnswer).length;
  }

  get answerProgressPercentage(): number {
    return this.questions?.length ? Math.round(this.answeredCount * 100 / this.questions.length) : 0;
  }

  get timeRemainingPercentage(): number {
    const questionCount = Number(this.quiz?.numberOfQuestions) || this.questions?.length || 0;
    const durationSeconds = questionCount > 0 ? questionCount * 2 * 60 : 0;
    if (typeof this.timer !== 'number' || !Number.isFinite(this.timer)
        || !Number.isFinite(durationSeconds) || durationSeconds <= 0) {
      return 0;
    }
    return Math.min(100, Math.max(0, this.timer * 100 / durationSeconds));
  }

  get isTimeRunningLow(): boolean {
    return typeof this.timer === 'number' && this.timer <= 60;
  }

  questionStatus(index: number): string {
    const question = this.questions?.[index];
    if (!question) {
      return 'not-visited';
    }
    if (question.markedForReview && question.givenAnswer) {
      return 'answered-marked';
    }
    if (question.markedForReview) {
      return 'marked';
    }
    if (question.givenAnswer) {
      return 'answered';
    }
    if (question.skipped) {
      return 'skipped';
    }
    return question.visited ? 'not-answered' : 'not-visited';
  }

  questionStatusLabel(index: number): string {
    return `Question ${index + 1}, ${this.questionStatus(index).replace('-', ' ')}`;
  }

  trackByQuestionIndex(index: number): number {
    return index;
  }

  goToQuestion(index: number): void {
    if (!this.questions?.[index] || index === this.currentQuestionIndex
        || this.pendingSaveAction || this.evaluationStarted || this.timer <= 0) {
      return;
    }
    this.leaveCurrentQuestion();
    this.saveAnswersToServer();
    this.currentQuestionIndex = index;
    this.enterCurrentQuestion();
  }

  toggleCurrentQuestionMarked(): void {
    const question = this.currentQuestion;
    if (!question || this.evaluationStarted || this.timer <= 0) {
      return;
    }
    question.markedForReview = !question.markedForReview;
    question.visited = true;
    question.skipped = false;
    this.persistLocalProgress();
  }

  clearCurrentAnswer(): void {
    const question = this.currentQuestion;
    if (!question?.givenAnswer || this.evaluationStarted || this.timer <= 0) {
      return;
    }
    question.givenAnswer = '';
    question.visited = true;
    question.skipped = false;
    this.onAnswerChanged();
  }

  previousQuestion(): void {
    if (this.currentQuestionIndex <= 0 || this.pendingSaveAction || this.evaluationStarted || this.timer <= 0) {
      return;
    }
    this.leaveCurrentQuestion();
    this.saveAnswersToServer();
    this.currentQuestionIndex--;
    this.enterCurrentQuestion();
  }

  saveAndNext(): void {
    this.saveBeforeNavigation('next');
  }

  saveAndSubmit(): void {
    this.saveBeforeNavigation('submit');
  }

  private saveBeforeNavigation(action: 'next' | 'submit'): void {
    if (!this.questions?.length || this.timer <= 0 || this.pendingSaveAction || this.evaluationStarted) {
      return;
    }
    this.pendingSaveAction = action;
    this.answersDirty = true;
    this.saveAnswersToServer();
  }

  private continueAfterSaving(action: 'next' | 'submit'): void {
    if (action === 'next') {
      this.leaveCurrentQuestion();
      this.currentQuestionIndex = Math.min(this.currentQuestionIndex + 1, this.questions.length - 1);
      this.enterCurrentQuestion();
      return;
    }
    this.submitQuiz();
  }

  private leaveCurrentQuestion(): void {
    if (!this.currentQuestion) {
      return;
    }
    this.currentQuestion.visited = true;
    this.currentQuestion.skipped = !this.currentQuestion.givenAnswer && !this.currentQuestion.markedForReview;
  }

  private enterCurrentQuestion(): void {
    if (!this.currentQuestion) {
      return;
    }
    this.currentQuestion.visited = true;
    this.currentQuestion.skipped = false;
    this.persistLocalProgress();
    this.scrollQuestionIntoView(this.currentQuestionIndex);
  }

  private scrollQuestionIntoView(index: number): void {
    const grid = this.questionGrid?.nativeElement;
    const button = grid?.querySelector(`[data-question-index="${index}"]`) as HTMLElement | null;
    if (!grid || !button) {
      return;
    }
    const gridBounds = grid.getBoundingClientRect();
    const buttonBounds = button.getBoundingClientRect();
    if (buttonBounds.top < gridBounds.top) {
      grid.scrollTop -= gridBounds.top - buttonBounds.top;
    } else if (buttonBounds.bottom > gridBounds.bottom) {
      grid.scrollTop += buttonBounds.bottom - gridBounds.bottom;
    }
  }

  selectAnswer(question: any, answer: string): void {
    if (!question || this.evaluationStarted || this.timer <= 0) {
      return;
    }
    question.givenAnswer = answer;
    question.visited = true;
    question.skipped = false;
    this.onAnswerChanged();
  }

  private currentAnswers(): { [questionId: number]: string } {
    const answers: { [questionId: number]: string } = {};
    (this.questions || []).forEach((question: any) => {
      if (question.givenAnswer) {
        answers[Number(question.quesId)] = question.givenAnswer;
      }
    });
    return answers;
  }

  private persistLocalProgress(): void {
    if (!this.questions?.length || !this.expiresAtEpochMs || this.testCompleted) {
      return;
    }
    try {
      localStorage.setItem(this.sessionKey, JSON.stringify({
        expiresAtEpochMs: this.expiresAtEpochMs,
        answers: this.currentAnswers(),
        markedQuestionIds: this.questions.filter((question: any) => question.markedForReview)
          .map((question: any) => Number(question.quesId)),
        visitedQuestionIds: this.questions.filter((question: any) => question.visited)
          .map((question: any) => Number(question.quesId)),
        skippedQuestionIds: this.questions.filter((question: any) => question.skipped)
          .map((question: any) => Number(question.quesId))
      }));
    } catch (error) {
      console.error('Unable to cache test answers in this browser', error);
    }
  }

  private readLocalProgress(expiresAtEpochMs: number): LocalQuizProgress | null {
    try {
      const saved = localStorage.getItem(this.sessionKey);
      if (!saved) {
        return null;
      }
      const progress = JSON.parse(saved);
      if (progress.expiresAtEpochMs !== expiresAtEpochMs) {
        return null;
      }
      return {
        answers: progress.answers || {},
        markedQuestionIds: Array.isArray(progress.markedQuestionIds) ? progress.markedQuestionIds : [],
        visitedQuestionIds: Array.isArray(progress.visitedQuestionIds) ? progress.visitedQuestionIds : [],
        skippedQuestionIds: Array.isArray(progress.skippedQuestionIds) ? progress.skippedQuestionIds : []
      };
    } catch (error) {
      console.error('Unable to read cached test answers', error);
      return null;
    }
  }

  private saveAnswersToServer(): void {
    if (this.answerSaveInProgress || !this.answersDirty || !this.questions?.length
        || !this.expiresAtEpochMs || this.timer <= 0) {
      return;
    }
    const answers = this.currentAnswers();
    const savedSnapshot = JSON.stringify(answers);
    this.answerSaveInProgress = true;
    this._question.saveActiveQuizAnswers(Number(this.qid), answers).subscribe({
      next: () => {
        this.answerSaveInProgress = false;
        const answersUnchanged = JSON.stringify(this.currentAnswers()) === savedSnapshot;
        this.answersDirty = !answersUnchanged;
        if (this.pendingSaveAction) {
          if (!answersUnchanged) {
            this.saveAnswersToServer();
            return;
          }
          const action = this.pendingSaveAction;
          this.pendingSaveAction = null;
          this.continueAfterSaving(action);
        }
      },
      error: (error) => {
        this.answerSaveInProgress = false;
        console.warn('Test progress remains cached locally; server sync will retry.', error);
        if (this.pendingSaveAction) {
          this.pendingSaveAction = null;
          Swal.fire(
            'Unable to save answer',
            'Your answer is stored on this device, but could not be saved to the server. Check your connection and try again.',
            'error'
          );
        }
      }
    });
  }

  public preventBackButton(){
    history.pushState(null, "null", window.location.href);
    this.locationSt.onPopState(()=>{
      history.pushState(null, "null", window.location.href);
    });

  }

  // submit quiz
  submitQuiz(){
    Swal.fire({
      title: 'Do you want to submit the quiz?',      
      showCancelButton: true,
      confirmButtonText: 'Submit',      
      icon: 'info',
    }).then((e)=>{
      if(e.isConfirmed){

        this.evalQuiz();        

      }
    });
  }

  startTimer(){
    clearInterval(this.timerInterval);
    this.timerInterval = window.setInterval(()=>{
      this.timer = Math.max(0, Math.ceil((this.expiresAtEpochMs - Date.now()) / 1000));
      if(this.timer <= 0){
        clearInterval(this.timerInterval);
        this.evalQuiz();
      }
    },1000);
  }

  // get formated timer
  getFormatedTime(){
    if (typeof this.timer !== 'number' || !Number.isFinite(this.timer)) {
      return 'Loading...';
    }
    const minutes = Math.floor(this.timer / 60);
    const seconds = this.timer % 60;
    return `${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`;
  }

  evalQuiz(){
    if (this.evaluationStarted || !this.questions?.length) {
      return;
    }
    this.pendingSaveAction = null;
    this.evaluationStarted = true;
    clearInterval(this.timerInterval);

    this._question.evalQuiz(this.questions).subscribe(
      (data:any)=>{
        this.testCompleted = true;
        try {
          localStorage.removeItem(this.sessionKey);
        } catch (error) {
          console.error('Unable to clear cached test answers', error);
        }
        this.marksGot = parseFloat(Number(data.marksGot).toFixed(2));
        this.totalMarks = Number(data.totalMarks ?? this.quiz?.maxMarks ?? 0);
        this.correctAnswers = data.correctAnswers;
        this.attempted = data.attemptedQuestions ?? data.attempted;
        this.unattempted = data.unattemptedQuestions ?? Math.max(0, this.questions.length - this.attempted);
        this.wrongAnswers = data.wrongAnswers ?? Math.max(0, this.attempted - this.correctAnswers);
        this.percentage = Number(data.percentage ?? (this.totalMarks > 0 ? this.marksGot * 100 / this.totalMarks : 0));
        const attemptId = data.attemptId == null ? null : Number(data.attemptId);
        const quizId = Number(this.quiz?.qId);
        if (attemptId === null || !Number.isSafeInteger(attemptId) || attemptId <= 0
            || !Number.isSafeInteger(quizId) || quizId <= 0) {
          this.evaluationStarted = false;
          Swal.fire('Feedback required', 'The exam result could not be linked to feedback. Please contact an administrator.', 'error');
          return;
        }

        this.attemptId = attemptId;
        const feedbackDialogData: ExamFeedbackDialogData = {
          attemptId,
          quizId,
          quizTitle: this.quiz?.title || 'Quiz'
        };
        this.dialog.open<ExamFeedbackDialogComponent, ExamFeedbackDialogData>(
          ExamFeedbackDialogComponent,
          {
            data: feedbackDialogData,
            disableClose: true,
            closeOnNavigation: false,
            ariaLabelledBy: 'required-exam-feedback-title'
          }
        ).afterClosed().subscribe(() => {
          this.isSubmit = true;
        });

      },
      (error)=>{
        this.evaluationStarted = false;
        Swal.fire('Unable to submit quiz', 'Please check your connection and submit again.', 'error');
      }
    );
  }

  get quiz(): any {
    return this.questions?.[0]?.quiz;
  }

  get subjectName(): string {
    return this.quiz?.category?.title || 'Subject not available';
  }

  get fullName(): string {
    return [this.user?.firstName, this.user?.lastName].filter(Boolean).join(' ') || this.user?.userName || 'Learner';
  }

  public printPage(){
    this.previousDocumentTitle = document.title;
    document.title = `Quiz Result - ${this.quiz?.title || 'Exam Portal'}`;
    document.body.classList.add('printing-quiz-result');
    window.addEventListener('afterprint', () => {
      document.body.classList.remove('printing-quiz-result');
      document.title = this.previousDocumentTitle;
    }, { once: true });
    window.print();
  }

  ngOnDestroy(): void {
    clearInterval(this.timerInterval);
    window.removeEventListener('online', this.handleOnline);
    this.persistLocalProgress();
    document.body.classList.remove('printing-quiz-result');
  }

  }

  

