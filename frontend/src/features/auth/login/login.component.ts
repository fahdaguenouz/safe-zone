import { Component, OnInit } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '../../../services/auth.service';
import { TokenStorageService } from '../../../services/token-storage.service';
import { ToasterService } from '../../../shared/components/Toaster/toast';
import { UserService } from '../../../services/user.service';
import { catchError, finalize, of, switchMap } from 'rxjs';

@Component({
  standalone: false,
  selector: 'app-login',
  templateUrl: './login.component.html',
  styleUrls: ['./login.component.scss'],
})
export class LoginComponent implements OnInit {
  loginForm!: FormGroup;
  errorMessage = '';
  hidePassword = true;
  isLoading = false;

  constructor(
    private fb: FormBuilder,
    private authService: AuthService,
    private userService: UserService,
    private tokenStorage: TokenStorageService,
    private router: Router,
    private toast: ToasterService
  ) {}

  ngOnInit(): void {
    this.loginForm = this.fb.group({
      username: ['', [Validators.required]],
      password: ['', [Validators.required, Validators.minLength(6)]],
    });
  }

  onSubmit(): void {
    if (this.loginForm.invalid) return;

    this.isLoading = true;
    this.errorMessage = '';

    this.authService.login(this.loginForm.value).pipe(
      switchMap((data) => {
        this.tokenStorage.saveToken(data.token);
        // The token has no avatar or names, so load the full profile.
        // If that fails, the login is still valid: fall back to the token's data.
        return this.userService.getProfile().pipe(
          catchError(() => of(this.tokenStorage.getUser())),
        );
      }),
      finalize(() => (this.isLoading = false)),
    ).subscribe({
      next: (user) => {
        if (user) {
          this.authService.setLoggedInUser(user);
          this.toast.showSuccess('Login successful!');
          void this.router.navigate(['/products']);
        }
      },
      error: (err) => {
        const errorMsg = err.error?.message || 'Invalid username or password.';
        this.errorMessage = errorMsg;
        this.toast.showError(errorMsg);
      },
    });
  }
}
