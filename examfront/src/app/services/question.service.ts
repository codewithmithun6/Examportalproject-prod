import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import baseUrl from './helper';

export interface ActiveQuizSession {
  quizId: number;
  questionIds: number[];
  answers: { [questionId: number]: string };
  expiresAtEpochMs: number;
}

@Injectable({
  providedIn: 'root'
})
export class QuestionService {

  constructor(private _http:HttpClient) { }

  //get question
  public getQuestionsOfQuiz(qid:any){
    return this._http.get(`${baseUrl}/question/quiz/all/${qid}`);

  }

  //get question for test
  public getQuestionsOfQuizForTest(qid:any){
    return this._http.get(`${baseUrl}/question/quiz/${qid}`);

  }

  // add question 
  public addQuestion(question:any){
    return this._http.post(`${baseUrl}/question/`,question);

  }

  public importQuestions(quizId: number, file: File){
    const formData = new FormData();
    formData.append('file', file);
    return this._http.post<{ importedCount: number }>(`${baseUrl}/question/import/${quizId}`, formData);
  }
  //delete question

  public deleteQuestion(questionId:any){
    return this._http.delete(`${baseUrl}/question/${questionId}`);

  }

  // eval quiz
  public evalQuiz(questions:any){
    return this._http.post(`${baseUrl}/question/eval-quiz`,questions);

  }

  public getActiveQuizSession(quizId: number){
    return this._http.get<ActiveQuizSession>(`${baseUrl}/question/resume/${quizId}`);
  }

  public getActiveQuizSessions(){
    return this._http.get<ActiveQuizSession[]>(`${baseUrl}/question/resume`);
  }

  public getActiveQuizQuestions(quizId: number){
    return this._http.get<any[]>(`${baseUrl}/question/resume/${quizId}/questions`);
  }

  public startOrResumeQuiz(quizId: number, questionIds: number[]){
    return this._http.post<ActiveQuizSession>(`${baseUrl}/question/resume/${quizId}`, { questionIds });
  }

  public saveActiveQuizAnswers(quizId: number, answers: { [questionId: number]: string }){
    return this._http.put<ActiveQuizSession>(`${baseUrl}/question/resume/${quizId}`, { answers });
  }

  public getMyAttempts(){
    return this._http.get<any[]>(`${baseUrl}/question/attempts`);
  }

  public getAllAttempts(quizId?: number){
    const params = quizId == null ? undefined : { quizId: quizId.toString() };
    return this._http.get<any[]>(`${baseUrl}/question/attempts/all`, { params });
  }

  // update question
  public updateQuestion(question:any){
    return this._http.put(`${baseUrl}/question/`,question);

  }

  // get single question
  public getQuestion(quesId:any){
    return this._http.get(`${baseUrl}/question/${quesId}`);
  }
}
