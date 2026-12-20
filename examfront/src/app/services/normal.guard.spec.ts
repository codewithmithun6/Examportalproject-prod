import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot } from '@angular/router';
import { NormalGuard } from './normal.guard';
import { LoginService } from './login.service';

describe('NormalGuard', () => {
  let guard: NormalGuard;
  let loginService: jasmine.SpyObj<LoginService>;
  let router: jasmine.SpyObj<Router>;

  beforeEach(() => {
    loginService = jasmine.createSpyObj<LoginService>('LoginService', [
      'isLoggedIn',
      'getUserRole'
    ]);
    router = jasmine.createSpyObj<Router>('Router', ['navigate']);
    TestBed.configureTestingModule({
      providers: [
        NormalGuard,
        { provide: LoginService, useValue: loginService },
        { provide: Router, useValue: router }
      ]
    });
    guard = TestBed.inject(NormalGuard);
  });

  it('allows a logged-in learner', () => {
    loginService.isLoggedIn.and.returnValue(true);
    loginService.getUserRole.and.returnValue('NORMAL');

    expect(guard.canActivate({} as ActivatedRouteSnapshot,
      {} as RouterStateSnapshot)).toBeTrue();
    expect(router.navigate).not.toHaveBeenCalled();
  });

  it('redirects users who are not learners', () => {
    loginService.isLoggedIn.and.returnValue(true);
    loginService.getUserRole.and.returnValue('ADMIN');

    expect(guard.canActivate({} as ActivatedRouteSnapshot,
      {} as RouterStateSnapshot)).toBeFalse();
    expect(router.navigate).toHaveBeenCalledWith(['login']);
  });
});
