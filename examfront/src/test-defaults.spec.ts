import { CommonModule } from '@angular/common';
import { HttpClientTestingModule } from '@angular/common/http/testing';
import { NO_ERRORS_SCHEMA } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { FormsModule, ReactiveFormsModule } from '@angular/forms';
import { MAT_DIALOG_DATA, MatDialog, MatDialogRef } from '@angular/material/dialog';
import { MatSnackBar } from '@angular/material/snack-bar';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { ActivatedRoute } from '@angular/router';
import { RouterTestingModule } from '@angular/router/testing';
import { of } from 'rxjs';

beforeEach(() => {
  TestBed.configureTestingModule({
    imports: [
      CommonModule,
      FormsModule,
      ReactiveFormsModule,
      HttpClientTestingModule,
      NoopAnimationsModule,
      RouterTestingModule
    ],
    providers: [
      {
        provide: ActivatedRoute,
        useValue: {
          snapshot: { params: {}, queryParams: {} },
          params: of({}),
          queryParams: of({}),
          data: of({})
        }
      },
      {
        provide: MatDialog,
        useValue: { open: () => ({ afterClosed: () => of(undefined) }) }
      },
      { provide: MatDialogRef, useValue: { close: () => undefined } },
      { provide: MAT_DIALOG_DATA, useValue: {} },
      { provide: MatSnackBar, useValue: { open: () => undefined } }
    ],
    schemas: [NO_ERRORS_SCHEMA]
  });
});
