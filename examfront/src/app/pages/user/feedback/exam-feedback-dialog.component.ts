import { Component, Inject } from '@angular/core';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { FeedbackService } from 'src/app/services/feedback.service';

export interface ExamFeedbackDialogData {
  attemptId: number;
  quizId: number;
  quizTitle: string;
}

@Component({
  selector: 'app-exam-feedback-dialog',
  templateUrl: './exam-feedback-dialog.component.html',
  styleUrls: ['./exam-feedback-dialog.component.css']
})
export class ExamFeedbackDialogComponent {
  rating: number | null = null;
  message = '';
  submitting = false;
  errorMessage = '';

  constructor(
    @Inject(MAT_DIALOG_DATA) public data: ExamFeedbackDialogData,
    private feedbackService: FeedbackService,
    private dialogRef: MatDialogRef<ExamFeedbackDialogComponent>
  ) {}

  submitFeedback(): void {
    const rating = this.rating;
    const message = this.message.trim();
    if (this.submitting || rating === null || rating < 1 || rating > 5
        || message.length < 10 || message.length > 2000) {
      return;
    }

    this.submitting = true;
    this.errorMessage = '';
    this.feedbackService.submitFeedback({
      category: 'EXAM_EXPERIENCE',
      rating,
      message,
      attemptId: this.data.attemptId
    }).subscribe({
      next: () => {
        this.submitting = false;
        this.dialogRef.close();
      },
      error: (error) => {
        this.submitting = false;
        this.errorMessage = typeof error.error === 'string'
          ? error.error
          : 'Unable to submit feedback. Check your connection and try again.';
      }
    });
  }
}
