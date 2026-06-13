import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, Validators, ReactiveFormsModule } from '@angular/forms';
import { Router, RouterModule } from '@angular/router';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatNativeDateModule } from '@angular/material/core';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { MatToolbarModule } from '@angular/material/toolbar';
import { MatIconModule } from '@angular/material/icon';
import { CertificateService } from '../../../core/services/certificate.service';
import { CertificateResponse } from '../../../core/models/certificate.model';

const KEY_USAGE_OPTIONS = [
  'digitalSignature', 'nonRepudiation', 'keyEncipherment',
  'dataEncipherment', 'keyAgreement', 'keyCertSign', 'cRLSign'
];

@Component({
  selector: 'app-certificate-issue',
  standalone: true,
  imports: [
    CommonModule, ReactiveFormsModule, RouterModule,
    MatCardModule, MatFormFieldModule, MatInputModule, MatSelectModule,
    MatButtonModule, MatCheckboxModule, MatDatepickerModule, MatNativeDateModule,
    MatSnackBarModule, MatToolbarModule, MatIconModule
  ],
  template: `
    <mat-toolbar color="primary">
      <button mat-icon-button routerLink="/certificates">
        <mat-icon>arrow_back</mat-icon>
      </button>
      <span>Issue New Certificate</span>
    </mat-toolbar>

    <div class="container">
      <mat-card>
        <mat-card-content>
          <form [formGroup]="form" (ngSubmit)="onSubmit()">

            <h3>Certificate Type & Issuer</h3>
            <mat-form-field appearance="outline">
              <mat-label>Certificate Type</mat-label>
              <mat-select formControlName="type" (selectionChange)="onTypeChange()">
                <mat-option value="ROOT">Root (Self-signed)</mat-option>
                <mat-option value="INTERMEDIATE">Intermediate CA</mat-option>
                <mat-option value="END_ENTITY">End-Entity</mat-option>
              </mat-select>
            </mat-form-field>

            <mat-form-field appearance="outline" *ngIf="needsIssuer">
              <mat-label>Issuer Certificate</mat-label>
              <mat-select formControlName="issuerId">
                <mat-option *ngFor="let ca of caCerts" [value]="ca.id">
                  {{ ca.commonName }} ({{ ca.type }}) — valid until {{ ca.validTo | date:'dd.MM.yyyy' }}
                </mat-option>
              </mat-select>
            </mat-form-field>

            <h3>Subject (X.500 Distinguished Name)</h3>
            <div class="grid-2">
              <mat-form-field appearance="outline">
                <mat-label>Common Name (CN) *</mat-label>
                <input matInput formControlName="commonName" />
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Organization (O)</mat-label>
                <input matInput formControlName="organization" />
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Organizational Unit (OU)</mat-label>
                <input matInput formControlName="organizationalUnit" />
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Country (C, 2 letters)</mat-label>
                <input matInput formControlName="country" maxlength="2" />
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>State (ST)</mat-label>
                <input matInput formControlName="state" />
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Email</mat-label>
                <input matInput formControlName="email" type="email" />
              </mat-form-field>
            </div>

            <h3>Validity Period</h3>
            <div class="grid-2">
              <mat-form-field appearance="outline">
                <mat-label>Valid From</mat-label>
                <input matInput [matDatepicker]="fromPicker" formControlName="validFrom" />
                <mat-datepicker-toggle matSuffix [for]="fromPicker"></mat-datepicker-toggle>
                <mat-datepicker #fromPicker></mat-datepicker>
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Valid To</mat-label>
                <input matInput [matDatepicker]="toPicker" formControlName="validTo" />
                <mat-datepicker-toggle matSuffix [for]="toPicker"></mat-datepicker-toggle>
                <mat-datepicker #toPicker></mat-datepicker>
              </mat-form-field>
            </div>

            <h3>Key Usage</h3>
            <mat-form-field appearance="outline" class="full-width">
              <mat-label>Key Usage Extensions</mat-label>
              <mat-select formControlName="keyUsage" multiple>
                <mat-option *ngFor="let ku of keyUsageOptions" [value]="ku">{{ ku }}</mat-option>
              </mat-select>
            </mat-form-field>

            <div class="error-msg" *ngIf="errorMsg">{{ errorMsg }}</div>

            <div class="actions">
              <button mat-stroked-button type="button" routerLink="/certificates">Cancel</button>
              <button mat-raised-button color="primary" type="submit" [disabled]="loading">
                {{ loading ? 'Issuing...' : 'Issue Certificate' }}
              </button>
            </div>
          </form>
        </mat-card-content>
      </mat-card>
    </div>
  `,
  styles: [`
    .container { padding: 24px; max-width: 900px; margin: 0 auto; }
    .grid-2 { display: grid; grid-template-columns: 1fr 1fr; gap: 0 16px; }
    mat-form-field { width: 100%; }
    .full-width { width: 100%; }
    h3 { color: #555; margin: 16px 0 8px; }
    .actions { display: flex; gap: 12px; justify-content: flex-end; margin-top: 16px; }
    .error-msg { color: #f44336; margin-bottom: 12px; }
  `]
})
export class CertificateIssueComponent implements OnInit {
  form: FormGroup;
  caCerts: CertificateResponse[] = [];
  keyUsageOptions = KEY_USAGE_OPTIONS;
  loading = false;
  errorMsg = '';

  get needsIssuer(): boolean {
    const t = this.form.get('type')?.value;
    return t === 'INTERMEDIATE' || t === 'END_ENTITY';
  }

  constructor(
    private fb: FormBuilder,
    private certService: CertificateService,
    private router: Router,
    private snack: MatSnackBar
  ) {
    const now = new Date();
    const nextYear = new Date();
    nextYear.setFullYear(nextYear.getFullYear() + 1);

    this.form = this.fb.group({
      type: ['ROOT', Validators.required],
      issuerId: [null],
      commonName: ['', Validators.required],
      organization: [''],
      organizationalUnit: [''],
      country: ['', [Validators.maxLength(2)]],
      state: [''],
      locality: [''],
      email: ['', Validators.email],
      validFrom: [now, Validators.required],
      validTo: [nextYear, Validators.required],
      keyUsage: [[]]
    });
  }

  ngOnInit(): void {
    this.certService.getAll().subscribe(certs => {
      this.caCerts = certs.filter(c => c.caCertificate && !c.revoked);
    });
  }

  onTypeChange(): void {
    const type = this.form.get('type')?.value;
    const issuerCtrl = this.form.get('issuerId');
    if (type === 'ROOT') {
      issuerCtrl?.clearValidators();
    } else {
      issuerCtrl?.setValidators(Validators.required);
    }
    issuerCtrl?.updateValueAndValidity();
  }

  onSubmit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.loading = true;
    this.errorMsg = '';

    const val = this.form.value;
    const req = {
      ...val,
      validFrom: val.validFrom instanceof Date ? val.validFrom.toISOString() : val.validFrom,
      validTo: val.validTo instanceof Date ? val.validTo.toISOString() : val.validTo,
    };

    this.certService.issue(req).subscribe({
      next: () => {
        this.snack.open('Certificate issued successfully', 'Close', { duration: 3000 });
        this.router.navigate(['/certificates']);
      },
      error: (err) => {
        this.errorMsg = err.error?.error || 'Failed to issue certificate';
        this.loading = false;
      }
    });
  }
}
