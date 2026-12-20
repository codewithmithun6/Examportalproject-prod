import { Component, OnInit } from '@angular/core';
import { LoginService } from 'src/app/services/login.service';
import baseUrl from 'src/app/services/helper';
import { ProfileSharingService } from 'src/app/services/profile-sharing.service';

@Component({
  selector: 'app-user-profile',
  templateUrl: './user-profile.component.html',
  styleUrls: ['./user-profile.component.css']
})
export class UserProfileComponent implements OnInit{

  user: any = null;
  profileImage = '../../../assets/logo.jpg';
  constructor(
    private login: LoginService,
    private profileSharing: ProfileSharingService
  ){}
  ngOnInit(): void {
    this.login.getCurrentUser().subscribe({
      next: (user: any) => {
        this.user = user;
        this.login.setUser(user);
        this.profileImage = user.profile && user.profile !== 'default.png'
          ? (user.profile.startsWith('http') ? user.profile : `${baseUrl}${user.profile}`)
          : '../../../assets/logo.jpg';
      },
      error: () => this.user = this.login.getUser()
    });
  }

  shareProfile(): void {
    if (this.user) {
      this.profileSharing.share(this.user);
    }
  }

}
