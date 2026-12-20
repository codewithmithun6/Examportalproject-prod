import { Component, OnInit } from '@angular/core';
import {
  FeedbackCategory,
  FeedbackRecord,
  FeedbackService,
  FeedbackSubmission
} from 'src/app/services/feedback.service';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-user-feedback',
  templateUrl: './user-feedback.component.html',
  styleUrls: ['./user-feedback.component.css']
})
export class UserFeedbackComponent implements OnInit {
  readonly categories: { value: FeedbackCategory; label: string }[] = [
    { value: 'GENERAL', label: 'General feedback' },
    { value: 'BUG_REPORT', label: 'Report a problem' },
    { value: 'SUGGESTION', label: 'Suggest an improvement' }
  ];

  form: FeedbackSubmission = {
    category: 'GENERAL',
    rating: 5,
    message: ''
  };
  feedback: FeedbackRecord[] = [];
  loading = true;
  loadError = false;
  submitting = false;

  constructor(private feedbackService: FeedbackService) {}

  ngOnInit(): void {
    this.loadFeedback();
  }

  submitFeedback(): void {
    const message = this.form.message.trim();
    if (this.submitting || message.length < 10 || message.length > 2000) {
      return;
    }

    this.submitting = true;
    this.feedbackService.submitFeedback({ ...this.form, message }).subscribe({
      next: () => {
        this.submitting = false;
        this.form.message = '';
        Swal.fire('Thank you', 'Your feedback has been submitted.', 'success');
        this.loadFeedback();
      },
      error: (error) => {
        this.submitting = false;
        const messageText = typeof error.error === 'string'
          ? error.error
          : 'Unable to submit feedback. Please try again.';
        Swal.fire('Submission failed', messageText, 'error');
      }
    });
  }

  categoryLabel(category: FeedbackCategory): string {
    if (category === 'EXAM_EXPERIENCE') {
      return 'Exam experience';
    }
    return this.categories.find((item) => item.value === category)?.label || 'Feedback';
  }

  private loadFeedback(): void {
    this.loading = true;
    this.loadError = false;
    this.feedbackService.getMyFeedback().subscribe({
      next: (feedback) => {
        this.feedback = feedback;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
        this.loadError = true;
      }
    });
  }
}
