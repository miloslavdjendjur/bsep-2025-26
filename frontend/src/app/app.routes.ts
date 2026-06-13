import { Routes } from '@angular/router';
import { authGuard } from './core/guards/auth.guard';

export const routes: Routes = [
  { path: '', redirectTo: 'certificates', pathMatch: 'full' },
  {
    path: 'login',
    loadComponent: () =>
      import('./features/auth/login/login.component').then(m => m.LoginComponent)
  },
  {
    path: 'certificates',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/certificates/list/certificate-list.component').then(m => m.CertificateListComponent)
  },
  {
    path: 'certificates/issue',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/certificates/issue/certificate-issue.component').then(m => m.CertificateIssueComponent)
  },
  {
    path: 'password-manager',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/password-manager/password-manager.component').then(m => m.PasswordManagerComponent)
  },
  { path: '**', redirectTo: 'login' }
];
