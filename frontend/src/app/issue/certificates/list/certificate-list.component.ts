import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router, RouterModule } from '@angular/router';
import { MatTableModule } from '@angular/material/table';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatChipsModule } from '@angular/material/chips';
import { MatCardModule } from '@angular/material/card';
import { MatToolbarModule } from '@angular/material/toolbar';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { CertificateService } from '../../../core/services/certificate.service';
import { CertificateResponse } from '../../../core/models/certificate.model';
import { AuthService } from '../../../core/services/auth.service';

@Component({
  selector: 'app-certificate-list',
  standalone: true,
  imports: [
    CommonModule, RouterModule,
    MatTableModule, MatButtonModule, MatIconModule, MatChipsModule,
    MatCardModule, MatToolbarModule, MatDialogModule, MatSnackBarModule, MatTooltipModule
  ],
  template: `
    <mat-toolbar color="primary">
      <span>PKI Certificate Manager</span>
      <span class="spacer"></span>
      <button mat-button routerLink="/certificates/issue">
        <mat-icon>add</mat-icon> Issue Certificate
      </button>
      <button mat-button routerLink="/password-manager">
        <mat-icon>lock</mat-icon> Password Manager
      </button>
      <button mat-icon-button (click)="logout()" matTooltip="Logout">
        <mat-icon>logout</mat-icon>
      </button>
    </mat-toolbar>

    <div class="container">
      <mat-card>
        <mat-card-header>
          <mat-card-title>Certificates ({{ certs.length }})</mat-card-title>
        </mat-card-header>
        <mat-card-content>
          <table mat-table [dataSource]="certs" class="full-width">
            <ng-container matColumnDef="type">
              <th mat-header-cell *matHeaderCellDef>Type</th>
              <td mat-cell *matCellDef="let c">
                <mat-chip [color]="typeColor(c.type)" highlighted>{{ c.type }}</mat-chip>
              </td>
            </ng-container>
            <ng-container matColumnDef="commonName">
              <th mat-header-cell *matHeaderCellDef>Common Name</th>
              <td mat-cell *matCellDef="let c">{{ c.commonName }}</td>
            </ng-container>
            <ng-container matColumnDef="issuer">
              <th mat-header-cell *matHeaderCellDef>Issuer</th>
              <td mat-cell *matCellDef="let c">{{ c.issuerCommonName || 'Self-signed' }}</td>
            </ng-container>
            <ng-container matColumnDef="validity">
              <th mat-header-cell *matHeaderCellDef>Valid Until</th>
              <td mat-cell *matCellDef="let c">{{ c.validTo | date:'dd.MM.yyyy' }}</td>
            </ng-container>
            <ng-container matColumnDef="status">
              <th mat-header-cell *matHeaderCellDef>Status</th>
              <td mat-cell *matCellDef="let c">
                <mat-chip [color]="c.revoked ? 'warn' : 'primary'" highlighted>
                  {{ c.revoked ? 'REVOKED' : 'VALID' }}
                </mat-chip>
              </td>
            </ng-container>
            <ng-container matColumnDef="actions">
              <th mat-header-cell *matHeaderCellDef>Actions</th>
              <td mat-cell *matCellDef="let c">
                <button mat-icon-button (click)="download(c)" matTooltip="Download PEM">
                  <mat-icon>download</mat-icon>
                </button>
                <button mat-icon-button color="warn" (click)="revoke(c)"
                        [disabled]="c.revoked" matTooltip="Revoke">
                  <mat-icon>cancel</mat-icon>
                </button>
              </td>
            </ng-container>
            <tr mat-header-row *matHeaderRowDef="columns"></tr>
            <tr mat-row *matRowDef="let row; columns: columns"></tr>
          </table>
          <p *ngIf="certs.length === 0" class="empty">No certificates found.</p>
        </mat-card-content>
      </mat-card>
    </div>
  `,
  styles: [`
    .spacer { flex: 1; }
    .container { padding: 24px; }
    .full-width { width: 100%; }
    .empty { text-align: center; padding: 24px; color: #999; }
  `]
})
export class CertificateListComponent implements OnInit {
  certs: CertificateResponse[] = [];
  columns = ['type', 'commonName', 'issuer', 'validity', 'status', 'actions'];

  constructor(
    private certService: CertificateService,
    private auth: AuthService,
    private router: Router,
    private snack: MatSnackBar
  ) {}

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.certService.getAll().subscribe({
      next: (data) => (this.certs = data),
      error: () => this.snack.open('Failed to load certificates', 'Close', { duration: 3000 })
    });
  }

  typeColor(type: string): string {
    if (type === 'ROOT') return 'accent';
    if (type === 'INTERMEDIATE') return 'primary';
    return '';
  }

  download(cert: CertificateResponse): void {
    this.certService.downloadPem(cert.id).subscribe(blob => {
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `${cert.commonName}-${cert.serialNumber}.pem`;
      a.click();
      URL.revokeObjectURL(url);
    });
  }

  revoke(cert: CertificateResponse): void {
    const reason = prompt('Revocation reason (e.g. keyCompromise, cessationOfOperation):');
    if (!reason) return;

    this.certService.revoke(cert.id, reason).subscribe({
      next: () => {
        this.snack.open('Certificate revoked', 'Close', { duration: 3000 });
        this.load();
      },
      error: (err) => this.snack.open(err.error?.error || 'Revocation failed', 'Close', { duration: 3000 })
    });
  }

  logout(): void {
    this.auth.logout();
    this.router.navigate(['/login']);
  }
}
