import { Component, Inject } from '@angular/core';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';

export interface QuizDetailsData {
  qId: number;
  title: string;
  description?: string | null;
  maxMarks: number | string;
  numberOfQuestions: number | string;
  category?: { title?: string } | null;
}

@Component({
  selector: 'app-quiz-details-dialog',
  templateUrl: './quiz-details-dialog.component.html',
  styleUrls: ['./quiz-details-dialog.component.css']
})
export class QuizDetailsDialogComponent {
  constructor(
    @Inject(MAT_DIALOG_DATA) public data: QuizDetailsData,
    private dialogRef: MatDialogRef<QuizDetailsDialogComponent, 'start'>
  ) {}

  get timeLimitMinutes(): number {
    const numberOfQuestions = Number(this.data.numberOfQuestions);
    return Number.isFinite(numberOfQuestions) ? numberOfQuestions * 2 : 0;
  }

  startQuiz(): void {
    this.dialogRef.close('start');
  }
}
