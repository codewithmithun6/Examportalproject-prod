import { Component, OnInit } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { QuestionService } from 'src/app/services/question.service';
import { of } from 'rxjs';
import { catchError, distinctUntilChanged, map, switchMap, tap } from 'rxjs/operators';

@Component({
  selector: 'app-admin-attempt-history',
  templateUrl: './admin-attempt-history.component.html',
  styleUrls: ['./admin-attempt-history.component.css']
})
export class AdminAttemptHistoryComponent implements OnInit {
  attempts: any[] = [];
  loading = true;
  loadError = false;
  quizId: number | null = null;

  constructor(
    private questionService: QuestionService,
    private route: ActivatedRoute
  ) {}

  ngOnInit(): void {
    this.route.queryParamMap.pipe(
      map((params) => params.get('quizId')),
      distinctUntilChanged(),
      tap(() => {
        this.loading = true;
        this.loadError = false;
      }),
      switchMap((quizIdValue) => {
        if (quizIdValue === null) {
          this.quizId = null;
          return this.loadAttempts();
        }

        const quizId = Number(quizIdValue);
        if (!Number.isSafeInteger(quizId) || quizId <= 0) {
          this.quizId = null;
          this.loadError = true;
          return of([]);
        }

        this.quizId = quizId;
        return this.loadAttempts(quizId);
      })
    ).subscribe((attempts) => {
      this.attempts = attempts;
      this.loading = false;
    });
  }

  private loadAttempts(quizId?: number) {
    return this.questionService.getAllAttempts(quizId).pipe(
      catchError(() => {
        this.loadError = true;
        return of([]);
      })
    );
  }
}