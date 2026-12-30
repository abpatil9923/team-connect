import { HttpErrorResponse } from '@angular/common/http';
import {
  Component,
  computed,
  inject,
  input,
  OnInit,
  signal,
} from '@angular/core';
import {
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  Validators as V,
} from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ApiService, SessionService } from '../../auth';

type Mode = 'login' | 'register' | 'forgot-password' | 'reset-password';
const COPY = {
  login: [
    'Welcome back',
    'Log in',
    'Log in',
    'Pick up right where you left off.',
  ],
  register: [
    'Join us today',
    'Create account',
    'Create account',
    'Set up your account and get started.',
  ],
  'forgot-password': [
    'Forgot your password?',
    'Forgot password',
    'Send reset link',
    'We’ll help you get back in.',
  ],
  'reset-password': [
    'Set a new password',
    'Reset password',
    'Reset password',
    'Choose one you haven’t used before.',
  ],
};
const FIELDS: Record<Mode, string[]> = {
  login: ['email', 'password'],
  register: ['firstName', 'lastName', 'email', 'password', 'policyChecked'],
  'forgot-password': ['email'],
  'reset-password': ['token', 'newPassword'],
};
const META: Record<string, { label: string; type: string; hint: string }> = {
  firstName: {
    label: 'First name',
    type: 'text',
    hint: 'Use letters only, up to 100 characters.',
  },
  lastName: {
    label: 'Last name',
    type: 'text',
    hint: 'Use letters only, up to 100 characters.',
  },
  email: {
    label: 'Email',
    type: 'email',
    hint: 'Enter a valid email address.',
  },
  password: {
    label: 'Password',
    type: 'password',
    hint: 'Use 8–72 characters.',
  },
  token: {
    label: 'Reset token',
    type: 'text',
    hint: 'Open the link in your email, or paste the token.',
  },
  policyChecked: {
    label: 'I agree to the Terms and Privacy Policy',
    type: 'checkbox',
    hint: 'Please accept the policy.',
  },
  newPassword: {
    label: 'New password',
    type: 'password',
    hint: 'Use 8–72 characters.',
  },
};

@Component({
  selector: 'app-auth-page',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './auth-page.component.html',
  styleUrl: './auth-page.component.css',
})
export class AuthPageComponent implements OnInit {
  mode = input.required<Mode>();
  token = input<string>();
  private api = inject(ApiService);
  private session = inject(SessionService);
  private router = inject(Router);
  meta = META;
  copy = computed(() => COPY[this.mode()]);
  fields = computed(() => FIELDS[this.mode()]);
  busy = signal(false);
  error = signal('');
  done = signal('');
  form = new FormGroup<Record<string, FormControl<string | boolean>>>({});

  ngOnInit() {
    for (const f of this.fields()) {
      const rules = [V.required];
      if (f === 'email')
        rules.push(
          V.maxLength(255),
          V.pattern(
            /^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?(?:\.[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?)+$/,
          ),
        );
      if (f === 'firstName' || f === 'lastName')
        rules.push(V.maxLength(100), V.pattern(/^[A-Za-z]+$/));
      if (f === 'password' || f === 'newPassword')
        rules.push(V.minLength(8), V.maxLength(72));
      const box = f === 'policyChecked';
      const start = box ? false : f === 'token' ? (this.token() ?? '') : '';
      this.form.addControl(
        f,
        new FormControl(start, {
          nonNullable: true,
          validators: box ? [V.requiredTrue] : rules,
        }),
      );
    }
  }

  validationMessage(field: string) {
    const control = this.form.get(field);
    if (control?.hasError('required') || control?.hasError('requiredTrue'))
      return `${META[field].label} is required.`;
    return META[field].hint;
  }

  submit() {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.busy()) return;
    const mode = this.mode();
    const body = this.form.getRawValue();
    this.busy.set(true);
    this.error.set('');
    const fail = (e: HttpErrorResponse) => {
      this.busy.set(false);
      this.error.set(
        e.status === 0
          ? 'Can’t reach the server. Please try again.'
          : (e.error?.message ?? 'Something went wrong. Please try again.'),
      );
    };
    if (mode === 'forgot-password') {
      this.api
        .forgot(body)
        .subscribe({ next: (r) => this.done.set(r.message), error: fail });
    } else {
      this.api
        .reset(body)
        .subscribe({
          next: () => this.done.set('Password has been reset successfully.'),
          error: fail,
        });
    }
  }
}
