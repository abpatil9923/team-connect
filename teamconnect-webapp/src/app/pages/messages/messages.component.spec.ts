import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MessagesComponent } from './messages.component';

describe('MessagesComponent', () => {
  let fixture: ComponentFixture<MessagesComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [MessagesComponent] }).compileComponents();
    fixture = TestBed.createComponent(MessagesComponent);
    fixture.detectChanges();
  });

  it('shows the sample conversation list', () => {
    expect(fixture.nativeElement.textContent).toContain('Design Team');
    expect(fixture.nativeElement.textContent).toContain('Direct messages');
  });
});
