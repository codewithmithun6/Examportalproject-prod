import { Component, OnDestroy, OnInit } from '@angular/core';
import { NavigationEnd, Router } from '@angular/router';
import { LoginService } from 'src/app/services/login.service';
import { Subscription, filter } from 'rxjs';

@Component({
  selector: 'app-navbar',
  templateUrl: './navbar.component.html',
  styleUrls: ['./navbar.component.css']
})
export class NavbarComponent implements OnInit, OnDestroy{

  isLoggedIn = false;
  user:any = null;
  isNormalUser = false;
  isAdmin = false;
  isTakingTest = false;
  private routerSubscription?: Subscription;

  constructor(public login:LoginService, private router: Router){}

  ngOnInit(): void {
    this.refreshAuthState();
    this.login.loginStatusSubject.asObservable().subscribe(
      () => this.refreshAuthState()
    );
    this.updateTestView(this.router.url);
    this.routerSubscription = this.router.events.pipe(
      filter((event): event is NavigationEnd => event instanceof NavigationEnd)
    ).subscribe(event => this.updateTestView(event.urlAfterRedirects));
  }

  ngOnDestroy(): void {
    this.routerSubscription?.unsubscribe();
  }

  private updateTestView(url: string): void {
    this.isTakingTest = /^\/start\/[^/?]+/.test(url);
  }

  private refreshAuthState(): void {
    this.isLoggedIn = this.login.isLoggedIn();
    this.user = this.isLoggedIn ? this.login.getUser() : null;
    this.isNormalUser = this.user?.authorities?.some(
      (authority: { authority: string }) => authority.authority === 'NORMAL'
    ) ?? false;
    this.isAdmin = this.user?.authorities?.some(
      (authority: { authority: string }) => authority.authority === 'ADMIN'
    ) ?? false;
  }

  public logout(){
    this.login.logout();    
    window.location.reload();
    
  }

}
