import { MatDialogRef } from '@angular/material/dialog';
import { QuizDetailsData, QuizDetailsDialogComponent } from './quiz-details-dialog.component';

describe('QuizDetailsDialogComponent', () => {
  let component: QuizDetailsDialogComponent;
  let dialogRef: jasmine.SpyObj<MatDialogRef<QuizDetailsDialogComponent, 'start'>>;

  beforeEach(() => {
    const data: QuizDetailsData = {
      qId: 7,
      title: 'Sample quiz',
      maxMarks: 20,
      numberOfQuestions: '10'
    };
    dialogRef = jasmine.createSpyObj<MatDialogRef<QuizDetailsDialogComponent, 'start'>>(
      'MatDialogRef',
      ['close']
    );
    component = new QuizDetailsDialogComponent(data, dialogRef);
  });

  it('calculates the time limit at two minutes per question', () => {
    expect(component.timeLimitMinutes).toBe(20);
  });

  it('closes with the start action when the learner continues', () => {
    component.startQuiz();

    expect(dialogRef.close).toHaveBeenCalledWith('start');
  });
});
