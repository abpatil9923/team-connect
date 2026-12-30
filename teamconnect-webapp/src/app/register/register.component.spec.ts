import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RegisterComponent } from './register.component';

describe('RegisterComponent', () => {
  let fixture: ComponentFixture<RegisterComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [RegisterComponent], providers: [provideRouter([])] }).compileComponents();
    fixture = TestBed.createComponent(RegisterComponent);
    fixture.detectChanges();
  });

  it('shows validation errors only after a field is touched', () => {
    const component = fixture.componentInstance;
    expect(component.form.controls.email.touched).toBeFalse();
    component.form.controls.email.markAsTouched();
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Email is required.');
  });

  it('rejects invalid email addresses and names containing non letters', () => {
    const component = fixture.componentInstance;
    component.form.controls.email.setValue('not-an-email');
    component.form.controls.firstName.setValue('Alex1');
    expect(component.form.controls.email.invalid).toBeTrue();
    expect(component.form.controls.firstName.invalid).toBeTrue();
    component.form.controls.email.setValue('alex@example.com');
    component.form.controls.firstName.setValue('Alex');
    expect(component.form.controls.email.valid).toBeTrue();
    expect(component.form.controls.firstName.valid).toBeTrue();
  });
});
