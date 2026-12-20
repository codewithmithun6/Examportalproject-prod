import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot } from '@angular/router';
import { AdminGuard } from './admin.guard';
import { LoginService } from './login.service';

describe('AdminGuard', () => {
  let guard: AdminGuard;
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
        AdminGuard,
        { provide: LoginService, useValue: loginService },
        { provide: Router, useValue: router }
      ]
    });
    guard = TestBed.inject(AdminGuard);
  });

  it('allows a logged-in administrator', () => {
    loginService.isLoggedIn.and.returnValue(true);
    loginService.getUserRole.and.returnValue('ADMIN');

    expect(guard.canActivate({} as ActivatedRouteSnapshot,
      {} as RouterStateSnapshot)).toBeTrue();
    expect(router.navigate).not.toHaveBeenCalled();
  });

  it('redirects users who are not administrators', () => {
    loginService.isLoggedIn.and.returnValue(true);
    loginService.getUserRole.and.returnValue('NORMAL');

    expect(guard.canActivate({} as ActivatedRouteSnapshot,
      {} as RouterStateSnapshot)).toBeFalse();
    expect(router.navigate).toHaveBeenCalledWith(['login']);
  });
});
