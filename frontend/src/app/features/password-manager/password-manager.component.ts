import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, Validators, ReactiveFormsModule } from '@angular/forms';
import { Router, RouterModule } from '@angular/router';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatTableModule } from '@angular/material/table';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { MatToolbarModule } from '@angular/material/toolbar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { MatDividerModule } from '@angular/material/divider';
import { PasswordManagerService } from '../../core/services/password-manager.service';
import { PasswordEntry } from '../../core/models/password-entry.model';

@Component({
  selector: 'app-password-manager',
  standalone: true,
  imports: [
    CommonModule, ReactiveFormsModule, RouterModule,
    MatCardModule, MatFormFieldModule, MatInputModule, MatButtonModule,
    MatIconModule, MatTableModule, MatSnackBarModule, MatToolbarModule,
    MatTooltipModule, MatDividerModule
  ],
  template: `
    <mat-toolbar color="primary">
      <button mat-icon-button routerLink="/certificates">
        <mat-icon>arrow_back</mat-icon>
      </button>
      <span>Password Manager</span>
    </mat-toolbar>

    <div class="container">
      <!-- Key Management -->
      <mat-card class="section">
        <mat-card-header>
          <mat-card-title>Admin RSA Key Pair</mat-card-title>
        </mat-card-header>
        <mat-card-content>
          <p *ngIf="!publicKey" class="hint">
            No key pair found. Generate one to enable password encryption.
          </p>
          <p *ngIf="publicKey" class="hint success">
            Key pair active. Public key: {{ publicKey | slice:0:40 }}...
          </p>
          <button mat-raised-button color="accent" (click)="generateKeys()" [disabled]="!!publicKey">
            <mat-icon>vpn_key</mat-icon> Generate Key Pair
          </button>

          <div *ngIf="generatedPrivateKey" class="key-box warn-box">
            <strong>SAVE YOUR PRIVATE KEY NOW — it will not be shown again in production:</strong>
            <textarea rows="4" readonly [value]="generatedPrivateKey"></textarea>
            <button mat-stroked-button (click)="copyPrivateKey()">Copy</button>
          </div>
        </mat-card-content>
      </mat-card>

      <mat-divider></mat-divider>

      <!-- Add Entry -->
      <mat-card class="section">
        <mat-card-header>
          <mat-card-title>Add Password Entry</mat-card-title>
        </mat-card-header>
        <mat-card-content>
          <form [formGroup]="addForm" (ngSubmit)="addEntry()">
            <div class="grid-3">
              <mat-form-field appearance="outline">
                <mat-label>Site Name</mat-label>
                <input matInput formControlName="siteName" />
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Username</mat-label>
                <input matInput formControlName="username" />
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Password</mat-label>
                <input matInput formControlName="password" type="password" />
              </mat-form-field>
            </div>
            <button mat-raised-button color="primary" type="submit" [disabled]="!publicKey || addForm.invalid">
              Encrypt & Save
            </button>
          </form>
        </mat-card-content>
      </mat-card>

      <mat-divider></mat-divider>

      <!-- Entries List -->
      <mat-card class="section">
        <mat-card-header>
          <mat-card-title>Saved Entries ({{ entries.length }})</mat-card-title>
          <span class="spacer"></span>
          <button mat-button (click)="loadDecryptKey()">
            <mat-icon>lock_open</mat-icon> Load Private Key to Decrypt
          </button>
        </mat-card-header>
        <mat-card-content>
          <table mat-table [dataSource]="entries" *ngIf="entries.length > 0">
            <ng-container matColumnDef="site">
              <th mat-header-cell *matHeaderCellDef>Site</th>
              <td mat-cell *matCellDef="let e">{{ e.siteName }}</td>
            </ng-container>
            <ng-container matColumnDef="username">
              <th mat-header-cell *matHeaderCellDef>Username</th>
              <td mat-cell *matCellDef="let e">{{ e.username }}</td>
            </ng-container>
            <ng-container matColumnDef="password">
              <th mat-header-cell *matHeaderCellDef>Password</th>
              <td mat-cell *matCellDef="let e">
                <span *ngIf="decryptedPasswords[e.id]">{{ decryptedPasswords[e.id] }}</span>
                <span *ngIf="!decryptedPasswords[e.id]">••••••••</span>
                <button mat-icon-button (click)="decrypt(e)" [disabled]="!privateKey" matTooltip="Decrypt">
                  <mat-icon>visibility</mat-icon>
                </button>
              </td>
            </ng-container>
            <ng-container matColumnDef="actions">
              <th mat-header-cell *matHeaderCellDef>Actions</th>
              <td mat-cell *matCellDef="let e">
                <button mat-icon-button color="warn" (click)="deleteEntry(e)" matTooltip="Delete">
                  <mat-icon>delete</mat-icon>
                </button>
              </td>
            </ng-container>
            <tr mat-header-row *matHeaderRowDef="columns"></tr>
            <tr mat-row *matRowDef="let row; columns: columns"></tr>
          </table>
          <p *ngIf="entries.length === 0" class="empty">No entries saved.</p>
        </mat-card-content>
      </mat-card>
    </div>
  `,
  styles: [`
    .container { padding: 24px; max-width: 1000px; margin: 0 auto; }
    .section { margin-bottom: 24px; }
    .grid-3 { display: grid; grid-template-columns: 1fr 1fr 1fr; gap: 0 16px; }
    mat-form-field { width: 100%; }
    .hint { color: #666; margin-bottom: 12px; }
    .success { color: #388e3c; }
    .empty { text-align: center; padding: 16px; color: #999; }
    .spacer { flex: 1; }
    .key-box { margin-top: 16px; padding: 12px; border-radius: 4px; }
    .warn-box { background: #fff8e1; border: 1px solid #ffc107; }
    .warn-box textarea { width: 100%; font-family: monospace; font-size: 11px; margin: 8px 0; }
    table { width: 100%; }
  `]
})
export class PasswordManagerComponent implements OnInit {
  entries: PasswordEntry[] = [];
  publicKey = '';
  generatedPrivateKey = '';
  privateKey = '';
  decryptedPasswords: Record<number, string> = {};
  columns = ['site', 'username', 'password', 'actions'];

  addForm: FormGroup;

  constructor(
    private fb: FormBuilder,
    private pmService: PasswordManagerService,
    private snackBar: MatSnackBar,
    private router: Router
  ) {
    this.addForm = this.fb.group({
      siteName: ['', Validators.required],
      username: ['', Validators.required],
      password: ['', Validators.required]
    });
  }

  ngOnInit(): void {
    this.pmService.getPublicKey().subscribe({
      next: (r) => (this.publicKey = r.publicKey),
      error: () => {}
    });
    this.loadEntries();
  }

  generateKeys(): void {
    this.pmService.generateKeys().subscribe({
      next: (r) => {
        this.publicKey = r.publicKey;
        this.generatedPrivateKey = r.privateKey;
        this.snackBar.open('Key pair generated! Save your private key.', 'Close', { duration: 6000 });
      },
      error: (err) => this.snackBar.open(err.error?.error || 'Failed to generate keys', 'Close', { duration: 3000 })
    });
  }

  copyPrivateKey(): void {
    navigator.clipboard.writeText(this.generatedPrivateKey);
    this.snackBar.open('Private key copied to clipboard', 'Close', { duration: 2000 });
  }

  async addEntry(): Promise<void> {
    if (this.addForm.invalid || !this.publicKey) return;
    const val = this.addForm.value;
    try {
      const encrypted = await this.pmService.encryptPassword(val.password, this.publicKey);
      this.pmService.saveEntry({ siteName: val.siteName, username: val.username, encryptedPassword: encrypted }).subscribe({
        next: () => {
          this.snackBar.open('Entry saved', 'Close', { duration: 2000 });
          this.addForm.reset();
          this.loadEntries();
        },
        error: (err) => this.snackBar.open(err.error?.error || 'Save failed', 'Close', { duration: 3000 })
      });
    } catch (e) {
      this.snackBar.open('Encryption failed', 'Close', { duration: 3000 });
    }
  }

  loadDecryptKey(): void {
    const key = prompt('Paste your private key (Base64 PKCS8):');
    if (key) {
      this.privateKey = key.trim();
      this.snackBar.open('Private key loaded (session only)', 'Close', { duration: 3000 });
    }
  }

  async decrypt(entry: PasswordEntry): Promise<void> {
    if (!this.privateKey) return;
    try {
      const plain = await this.pmService.decryptPassword(entry.encryptedPassword, this.privateKey);
      this.decryptedPasswords[entry.id] = plain;
    } catch {
      this.snackBar.open('Decryption failed — wrong private key?', 'Close', { duration: 3000 });
    }
  }

  deleteEntry(entry: PasswordEntry): void {
    if (!confirm(`Delete entry for ${entry.siteName}?`)) return;
    this.pmService.deleteEntry(entry.id).subscribe({
      next: () => {
        this.snackBar.open('Entry deleted', 'Close', { duration: 2000 });
        this.loadEntries();
      }
    });
  }

  loadEntries(): void {
    this.pmService.getEntries().subscribe({
      next: (data) => (this.entries = data),
      error: () => {}
    });
  }
}
