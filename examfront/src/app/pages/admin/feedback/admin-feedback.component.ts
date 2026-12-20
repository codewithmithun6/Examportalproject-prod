import { Component, OnInit } from '@angular/core';
import {
  FeedbackRecord,
  FeedbackService,
  FeedbackStatus
} from 'src/app/services/feedback.service';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-admin-feedback',
  templateUrl: './admin-feedback.component.html',
  styleUrls: ['./admin-feedback.component.css']
})
export class AdminFeedbackComponent implements OnInit {
  feedback: FeedbackRecord[] = [];
  loading = true;
  loadError = false;
  statusFilter: 'ALL' | FeedbackStatus = 'ALL';
  updatingIds = new Set<number>();

  constructor(private feedbackService: FeedbackService) {}

  ngOnInit(): void {
    this.loadFeedback();
  }

  get filteredFeedback(): FeedbackRecord[] {
    return this.statusFilter === 'ALL'
      ? this.feedback
      : this.feedback.filter((item) => item.status === this.statusFilter);
  }

  categoryLabel(category: FeedbackRecord['category']): string {
    const labels: Record<FeedbackRecord['category'], string> = {
      GENERAL: 'General feedback',
      BUG_REPORT: 'Report a problem',
      SUGGESTION: 'Suggest an improvement',
      EXAM_EXPERIENCE: 'Exam experience'
    };
    return labels[category];
  }

  updateStatus(item: FeedbackRecord): void {
    const status: FeedbackStatus = item.status === 'NEW' ? 'REVIEWED' : 'NEW';
    this.updatingIds.add(item.feedbackId);
    this.feedbackService.updateStatus(item.feedbackId, status).subscribe({
      next: (updated) => {
        this.feedback = this.feedback.map((record) =>
          record.feedbackId === updated.feedbackId ? updated : record
        );
        this.updatingIds.delete(item.feedbackId);
      },
      error: () => {
        this.updatingIds.delete(item.feedbackId);
        Swal.fire('Unable to update feedback', 'Please try again.', 'error');
      }
    });
  }

  private loadFeedback(): void {
    this.feedbackService.getAllFeedback().subscribe({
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
