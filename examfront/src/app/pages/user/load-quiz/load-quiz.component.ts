import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { MatDialog } from '@angular/material/dialog';
import { QuizService } from 'src/app/services/quiz.service';
import { QuestionService } from 'src/app/services/question.service';
import { QuizDetailsData, QuizDetailsDialogComponent } from '../quiz-details-dialog/quiz-details-dialog.component';

@Component({
  selector: 'app-load-quiz',
  templateUrl: './load-quiz.component.html',
  styleUrls: ['./load-quiz.component.css']
})
export class LoadQuizComponent implements OnInit{

  catId:any;
  quizzes:any;
  params: any;
  activeQuizIds = new Set<number>();
  constructor(
    private _route: ActivatedRoute,
    private _quiz: QuizService,
    private _question: QuestionService,
    private dialog: MatDialog,
    private router: Router
  ){}
  ngOnInit(): void {
    

    this._route.params.subscribe(
      (params)=>{
        // this.catId = this._route.snapshot.params['catId'];
        this.catId = params['catId'];

        // console.log(this.catId);
    if(this.catId==0){
      console.log('Load all quiz');


      this._quiz.getActiveQuizzes().subscribe(
        (data:any)=>{
          this.quizzes = data;
            this.loadActiveQuizSessions();
          console.log(this.quizzes);
        },
        (error)=>{
          console.log(error);
          alert('error in loading all quizzes')
        }
      );

    }else{
      console.log('Load specific quiz');
      this._quiz.getActiveQuizzesOfCategory(this.catId).subscribe(
        (data:any)=>{
          this.quizzes = data;
            this.loadActiveQuizSessions();
        },
        (error)=>{
          alert('error in loading quiz data');
        }
      );
    }
      }
    );

    
    
    
  }

  private loadActiveQuizSessions(): void {
    this._question.getActiveQuizSessions().subscribe({
      next: (sessions) => {
        this.activeQuizIds = new Set(sessions.map(session => Number(session.quizId)));
      },
      error: (error) => console.error('Unable to load resumable quizzes', error)
    });
  }

  isQuizResumable(quizId: number): boolean {
    return this.activeQuizIds.has(Number(quizId));
  }

  startQuiz(quizId: number): void {
    if (this.isQuizResumable(quizId)) {
      this.router.navigate(['/start', quizId]);
      return;
    }
    this.router.navigate(['/user-dashboard/instructions', quizId]);
  }

  viewQuiz(quiz: QuizDetailsData): void {
    this.dialog.open<QuizDetailsDialogComponent, QuizDetailsData, 'start'>(
      QuizDetailsDialogComponent,
      {
        data: quiz,
        ariaLabelledBy: 'quiz-details-title'
      }
    ).afterClosed().subscribe((result) => {
      if (result === 'start') {
      this.startQuiz(quiz.qId);
      }
    });
  }

}
