import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { LoginComponent } from './login.component';

describe('LoginComponent', () => {
  let fixture: ComponentFixture<LoginComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [LoginComponent], providers: [provideRouter([])] }).compileComponents();
    fixture = TestBed.createComponent(LoginComponent);
    fixture.detectChanges();
  });

  it('shows required messages after a field is touched', () => {
    const component = fixture.componentInstance;
    expect(fixture.nativeElement.textContent).not.toContain('Email is required.');
    component.form.controls.email.markAsTouched();
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Email is required.');
  });

  it('requires a valid email and a password from 8 to 72 characters', () => {
    const component = fixture.componentInstance;
    component.form.controls.email.setValue('invalid');
    component.form.controls.password.setValue('short');
    expect(component.form.invalid).toBeTrue();
    component.form.controls.email.setValue('user@example.com');
    component.form.controls.password.setValue('secure-pass');
    expect(component.form.valid).toBeTrue();
  });
});
