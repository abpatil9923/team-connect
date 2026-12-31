import { HttpClient } from '@angular/common/http';
import {
  Directive,
  ElementRef,
  inject,
  Input,
  OnChanges,
  OnDestroy,
} from '@angular/core';
import { Subscription } from 'rxjs';
import { environment } from '../../environments/environment';

@Directive({ selector: 'img[appAuthSrc]', standalone: true })
export class AuthSrcDirective implements OnChanges, OnDestroy {
  @Input({ required: true }) appAuthSrc!: string;

  private http = inject(HttpClient);
  private img = inject<ElementRef<HTMLImageElement>>(ElementRef).nativeElement;
  private sub?: Subscription;
  private objectUrl = '';

  ngOnChanges() {
    this.clear();
    this.sub = this.http
      .get(`${environment.apiBaseUrl}${this.appAuthSrc}`, {
        responseType: 'blob',
      })
      .subscribe({
        next: (blob) => {
          this.objectUrl = URL.createObjectURL(blob);
          this.img.src = this.objectUrl;
        },
        error: () => this.img.removeAttribute('src'),
      });
  }

  ngOnDestroy() {
    this.clear();
  }

  private clear() {
    this.sub?.unsubscribe();
    if (this.objectUrl) URL.revokeObjectURL(this.objectUrl);
    this.objectUrl = '';
    this.img.removeAttribute('src');
  }
}
