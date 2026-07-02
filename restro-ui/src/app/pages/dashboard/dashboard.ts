import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../services/auth.service';

@Component({
  selector: 'app-dashboard',
  imports: [RouterLink],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.css'
})
export class Dashboard implements OnInit {
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);

  readonly currentUser = computed(() => this.authService.currentUser());
  readonly authState = computed(() => this.authService.state());

  loading = true;
  error = '';
  userName = signal<string>('');
  authorities = signal<string[]>([]);
  sessionId = signal<string | null>(null);
  accessToken = signal<string | null>(null);
  refreshToken = signal<string | null>(null);

  ngOnInit(): void {
    this.loadProfile();
  }

  loadProfile(): void {
    this.loading = true;
    this.error = '';

    this.authService.restoreSession().subscribe({
      next: (restored) => {
        if (!restored) {
          void this.router.navigateByUrl('/login');
          this.loading = false;
          return;
        }

        if (this.authService.isAuthenticated()) {
          const state = this.authService.state();
          this.userName.set(state.username ?? '');
          this.authorities.set(state.roles);
          this.sessionId.set(state.sessionId);
          this.accessToken.set(state.accessToken);
          this.refreshToken.set(state.refreshToken);
          this.loading = false;
          return;
        }

        this.authService.me().subscribe({
          next: (user) => {
            this.userName.set(user.username);
            this.authorities.set(user.authorities);
            this.sessionId.set(this.authService.state().sessionId);
            this.accessToken.set(this.authService.state().accessToken);
            this.refreshToken.set(this.authService.state().refreshToken);
            this.loading = false;
          },
          error: () => {
            this.error = 'Session expired. Please sign in again.';
            this.loading = false;
            void this.router.navigateByUrl('/login');
          }
        });
      },
      error: () => {
        this.error = 'Unable to load your dashboard.';
        this.loading = false;
      }
    });
  }

  logout(): void {
    this.authService.logout().subscribe({
      next: () => void this.router.navigateByUrl('/login'),
      error: () => void this.router.navigateByUrl('/login')
    });
  }
}
