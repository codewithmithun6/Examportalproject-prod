import { NgModule } from '@angular/core';
import { RouterModule, Routes } from '@angular/router';
import { SignupComponent } from './pages/signup/signup.component';
import { LoginComponent } from './pages/login/login.component';
import { HomeComponent } from './pages/home/home.component';
import { DashboardComponent } from './pages/admin/dashboard/dashboard.component';
import { UserDashboardComponent } from './pages/user/user-dashboard/user-dashboard.component';
import { AdminGuard } from './services/admin.guard';
import { NormalGuard } from './services/normal.guard';
import { ProfileComponent } from './pages/profile/profile.component';
import { WelcomeComponent } from './pages/admin/welcome/welcome.component';
import { ViewCategoriesComponent } from './pages/admin/view-categories/view-categories.component';
import { AddCategoriesComponent } from './pages/admin/add-categories/add-categories.component';
import { ViewQuizzesComponent } from './pages/admin/view-quizzes/view-quizzes.component';
import { AddQuizComponent } from './pages/admin/add-quiz/add-quiz.component';
import { UpdateQuizComponent } from './pages/admin/update-quiz/update-quiz.component';
import { ViewQuizQuestionsComponent } from './pages/admin/view-quiz-questions/view-quiz-questions.component';
import { AddQuestionComponent } from './pages/admin/add-question/add-question.component';
import { LoadQuizComponent } from './pages/user/load-quiz/load-quiz.component';
import { InstructionsComponent } from './pages/user/instructions/instructions.component';
import { StartComponent } from './pages/user/start/start.component';
import { UpdateQuestionComponent } from './pages/admin/update-question/update-question.component';
import { UserProfileComponent } from './pages/user/user-profile/user-profile.component';
import { UpdateUserProfileComponent } from './pages/user/update-user-profile/update-user-profile.component';
import { ChangePasswordComponent } from './pages/user/change-password/change-password.component';
import { ForgetPasswordComponent } from './pages/forget-password/forget-password.component';
import { VerifyOtpComponent } from './pages/verify-otp/verify-otp.component';
import { ResetPasswordComponent } from './pages/reset-password/reset-password.component';
import { AttemptHistoryComponent } from './pages/user/attempt-history/attempt-history.component';
import { AdminAttemptHistoryComponent } from './pages/admin/attempt-history/admin-attempt-history.component';
import { AdminFeedbackComponent } from './pages/admin/feedback/admin-feedback.component';
import { UserFeedbackComponent } from './pages/user/feedback/user-feedback.component';

const routes: Routes = [
  {
    path: 'signup',
    component: SignupComponent,
    pathMatch: 'full',
  },
  {
    path: '',
    component: HomeComponent,
    pathMatch: 'full'

  },
  {
    path: 'login',
    component: LoginComponent,
    pathMatch: 'full',
  },

  {
    path: 'forget-password',
    component: ForgetPasswordComponent,
    pathMatch: 'full',
  },
  {
    path: 'verify-otp',
    component: VerifyOtpComponent,
    pathMatch: 'full',
  },
  {
    path: 'reset-password',
    component: ResetPasswordComponent,
    pathMatch: 'full',
  },


  {
    path: 'change-password',
    component: ChangePasswordComponent,
    pathMatch: 'full',
  },
  

  {
    path: 'admin',
    component: DashboardComponent,
    // pathMatch: 'full',
    canActivate: [AdminGuard],
    children: [
      {
        path: '',
        component: WelcomeComponent,
      },
      {
        path: 'change-password',
        component: ChangePasswordComponent,
      },
      {
        path: 'profile',
        component: ProfileComponent,
      },
      {
        path: 'update-profile',
        component: UpdateUserProfileComponent,
        data: { profileReturnUrl: '/admin/profile' },
      },
      {
        path: 'attempts',
        component: AdminAttemptHistoryComponent,
      },
      {
        path: 'feedback',
        component: AdminFeedbackComponent,
      },
      {
        path: 'categories',
        component: ViewCategoriesComponent,
      },

      {
        path: 'add-category',
        component: AddCategoriesComponent,
      },
      {
        path: 'quizzes',
        component: ViewQuizzesComponent,
      },

      {
        path: 'add-quiz',
        component: AddQuizComponent,
      },

      {
        path: 'quiz/:qid',
        component: UpdateQuizComponent,
      },

      {
        path: 'view-questions/:qid/:title',
        component: ViewQuizQuestionsComponent,
      },

      {
        path: 'add-question/:qid/:title',
        component: AddQuestionComponent,
      },
      {
        path: 'question/:quesid',
        component: UpdateQuestionComponent
      },

      
      
    ]
  },

  {
    path: 'user-dashboard',
    component: UserDashboardComponent,    
    canActivate: [NormalGuard],
    children:[

      {
        path: 'user-profile',
        component:UserProfileComponent
      },
      {
        path: 'attempts',
        component: AttemptHistoryComponent
      },
      {
        path: 'feedback',
        component: UserFeedbackComponent
      },

      {
        path: 'change-password/:userName',
        component: ChangePasswordComponent
        
      },

      {
        path: 'update-user-profile/:id',
        component:UpdateUserProfileComponent,
        data: { profileReturnUrl: '/user-dashboard/user-profile' }
      },
      
      {
        path:':catId',
        component:LoadQuizComponent
      },

      {
        path:'instructions/:qid',
        component:InstructionsComponent
      },

      
      
      
      
    ]
  },

  {
    path: 'start/:qid',
    component:StartComponent,
    canActivate: [NormalGuard]
  },
];

@NgModule({
  imports: [RouterModule.forRoot(routes)],
  exports: [RouterModule]
})
export class AppRoutingModule { }
