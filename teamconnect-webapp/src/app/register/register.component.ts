import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators as V } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ApiService, SessionService } from '../auth';

@Component({
  selector: 'app-register',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './register.component.html',
  styleUrl: './register.component.css',
})
export class RegisterComponent {
  private api = inject(ApiService);
  private session = inject(SessionService);
  private router = inject(Router);
  busy = signal(false);
  error = signal('');
  form = new FormGroup({
    firstName: new FormControl('', { nonNullable: true, validators: [V.required, V.maxLength(100), V.pattern(/^[A-Za-z]+$/)] }),
    lastName: new FormControl('', { nonNullable: true, validators: [V.required, V.maxLength(100), V.pattern(/^[A-Za-z]+$/)] }),
    email: new FormControl('', { nonNullable: true, validators: [V.required, V.maxLength(255), V.pattern(/^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?(?:\.[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?)+$/)] }),
    password: new FormControl('', { nonNullable: true, validators: [V.required, V.minLength(8), V.maxLength(72)] }),
    policyChecked: new FormControl(false, { nonNullable: true, validators: [V.requiredTrue] }),
  });

  submit() {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.busy()) return;
    this.busy.set(true);
    this.error.set('');
    this.api.register(this.form.getRawValue()).subscribe({
      next: response => { this.session.start(response); this.router.navigateByUrl('/chat'); },
      error: (e: HttpErrorResponse) => {
        this.busy.set(false);
        this.error.set(e.status === 0 ? 'Can’t reach the server. Please try again.' : e.error?.message ?? 'Something went wrong. Please try again.');
      },
    });
  }
}
