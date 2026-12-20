import { Component, OnInit } from '@angular/core';
import { LoginService } from 'src/app/services/login.service';
import { ProfileSharingService } from 'src/app/services/profile-sharing.service';
import baseUrl from 'src/app/services/helper';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-profile',
  templateUrl: './profile.component.html',
  styleUrls: ['./profile.component.css']
})
export class ProfileComponent implements OnInit{

  user:any = null;
  profileImage = '../../../assets/logo.jpg';

  constructor(
    private login: LoginService,
    private profileSharing: ProfileSharingService
  ){}

  ngOnInit(): void {
    this.login.getCurrentUser().subscribe({
      next: (user: any) => this.setUser(user),
      error: () => {
        const cachedUser = this.login.getUser();
        if (cachedUser) {
          this.setUser(cachedUser);
          Swal.fire('Profile refresh failed', 'Showing the saved profile details.', 'warning');
          return;
        }
        Swal.fire('Unable to load profile', 'Please refresh and try again.', 'error');
      }
    });
  }

  shareProfile(): void {
    if (this.user) {
      this.profileSharing.share(this.user);
    }
  }

  private setUser(user: any): void {
    this.user = user;
    this.login.setUser(user);
    this.profileImage = user.profile && user.profile !== 'default.png'
      ? (user.profile.startsWith('http') ? user.profile : `${baseUrl}${user.profile}`)
      : '../../../assets/logo.jpg';
  }

}
