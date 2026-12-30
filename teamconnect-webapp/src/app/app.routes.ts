import { Routes } from '@angular/router';
import { authGuard, guestGuard } from './auth';
import { AuthPageComponent } from './pages/auth-page/auth-page.component';
import { RegisterComponent } from './register/register.component';
import { LoginComponent } from './login/login.component';
import { MessagesComponent } from './pages/messages/messages.component';
import { SettingsComponent } from './pages/settings/settings.component';

const page = (path: string) => ({
  path,
  component: AuthPageComponent,
  data: { mode: path },
});

export const routes: Routes = [
  { path: 'login', component: LoginComponent, canActivate: [guestGuard] },
  { path: 'register', component: RegisterComponent, canActivate: [guestGuard] },
  page('forgot-password'),
  page('reset-password'),
  { path: 'chat', component: MessagesComponent, canActivate: [authGuard] },
  { path: 'messages', redirectTo: 'chat' },
  { path: 'settings', component: SettingsComponent, canActivate: [authGuard] },
  { path: '**', redirectTo: 'chat' },
];
