import { Injectable } from '@angular/core';
import Swal from 'sweetalert2';

export interface ShareableProfile {
  firstName?: string;
  lastName?: string;
  email?: string;
  phone?: string;
}

@Injectable({
  providedIn: 'root'
})
export class ProfileSharingService {
  share(user: ShareableProfile): void {
    const text = [
      `${user.firstName || ''} ${user.lastName || ''}`.trim(),
      `Email: ${user.email || ''}`,
      `Mobile: ${user.phone || ''}`
    ].join('\n');

    if (navigator.share) {
      navigator.share({ title: 'My profile', text }).catch(() => undefined);
      return;
    }

    if (!navigator.clipboard?.writeText) {
      Swal.fire('Unable to share', 'Clipboard access is unavailable in this browser.', 'error');
      return;
    }

    navigator.clipboard.writeText(text).then(
      () => Swal.fire('Copied', 'Profile details copied to clipboard.', 'success'),
      () => Swal.fire('Unable to share', 'Clipboard access is unavailable in this browser.', 'error')
    );
  }
}
