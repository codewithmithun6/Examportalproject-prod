import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import baseUrl from './helper';

export type FeedbackCategory = 'GENERAL' | 'BUG_REPORT' | 'SUGGESTION' | 'EXAM_EXPERIENCE';
export type FeedbackStatus = 'NEW' | 'REVIEWED';

export interface FeedbackSubmission {
  category: FeedbackCategory;
  rating: number;
  message: string;
  attemptId?: number | null;
}

export interface FeedbackRecord extends FeedbackSubmission {
  feedbackId: number;
  userId: number;
  userName: string;
  fullName: string;
  userEmail: string;
  attemptId: number | null;
  quizId: number | null;
  quizTitle: string | null;
  status: FeedbackStatus;
  submittedAt: string;
}

@Injectable({
  providedIn: 'root'
})
export class FeedbackService {
  constructor(private http: HttpClient) {}

  submitFeedback(feedback: FeedbackSubmission) {
    return this.http.post<FeedbackRecord>(`${baseUrl}/feedback`, feedback);
  }

  getMyFeedback() {
    return this.http.get<FeedbackRecord[]>(`${baseUrl}/feedback/mine`);
  }

  getAllFeedback() {
    return this.http.get<FeedbackRecord[]>(`${baseUrl}/feedback/admin`);
  }

  updateStatus(feedbackId: number, status: FeedbackStatus) {
    return this.http.patch<FeedbackRecord>(
      `${baseUrl}/feedback/admin/${feedbackId}/status`,
      { status }
    );
  }
}
