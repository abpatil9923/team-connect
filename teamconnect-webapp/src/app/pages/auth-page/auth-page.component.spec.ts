import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthPageComponent } from './auth-page.component';

describe('AuthPageComponent', () => {
  let fixture: ComponentFixture<AuthPageComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [AuthPageComponent], providers: [provideRouter([])] }).compileComponents();
    fixture = TestBed.createComponent(AuthPageComponent);
    fixture.componentRef.setInput('mode', 'forgot-password');
    fixture.detectChanges();
  });

  it('creates the forgot-password form from the selected mode', () => {
    expect(fixture.componentInstance.form.contains('email')).toBeTrue();
    expect(fixture.componentInstance.form.contains('password')).toBeFalse();
  });
});
