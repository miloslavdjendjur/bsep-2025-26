import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { PasswordEntry, PasswordEntryRequest } from '../models/password-entry.model';
import { environment } from '../../../environments/environment';

@Injectable({ providedIn: 'root' })
export class PasswordManagerService {
  private readonly base = `${environment.apiUrl}/password-manager`;

  constructor(private http: HttpClient) {}

  generateKeys(): Observable<{ publicKey: string; privateKey: string }> {
    return this.http.post<{ publicKey: string; privateKey: string }>(`${this.base}/keys/generate`, {});
  }

  getPublicKey(): Observable<{ publicKey: string }> {
    return this.http.get<{ publicKey: string }>(`${this.base}/keys/public`);
  }

  getEntries(): Observable<PasswordEntry[]> {
    return this.http.get<PasswordEntry[]>(`${this.base}/entries`);
  }

  saveEntry(req: PasswordEntryRequest): Observable<PasswordEntry> {
    return this.http.post<PasswordEntry>(`${this.base}/entries`, req);
  }

  deleteEntry(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/entries/${id}`);
  }

  /** Encrypt plaintext password with RSA public key using WebCrypto API */
  async encryptPassword(plaintext: string, publicKeyBase64: string): Promise<string> {
    const binaryDer = this.base64ToArrayBuffer(publicKeyBase64);
    const cryptoKey = await crypto.subtle.importKey(
      'spki',
      binaryDer,
      { name: 'RSA-OAEP', hash: 'SHA-256' },
      false,
      ['encrypt']
    );
    const encoder = new TextEncoder();
    const encrypted = await crypto.subtle.encrypt(
      { name: 'RSA-OAEP' },
      cryptoKey,
      encoder.encode(plaintext)
    );
    return this.arrayBufferToBase64(encrypted);
  }

  /** Decrypt ciphertext with RSA private key using WebCrypto API */
  async decryptPassword(encryptedBase64: string, privateKeyBase64: string): Promise<string> {
    const binaryDer = this.base64ToArrayBuffer(privateKeyBase64);
    const cryptoKey = await crypto.subtle.importKey(
      'pkcs8',
      binaryDer,
      { name: 'RSA-OAEP', hash: 'SHA-256' },
      false,
      ['decrypt']
    );
    const ciphertext = this.base64ToArrayBuffer(encryptedBase64);
    const decrypted = await crypto.subtle.decrypt({ name: 'RSA-OAEP' }, cryptoKey, ciphertext);
    return new TextDecoder().decode(decrypted);
  }

  private base64ToArrayBuffer(base64: string): ArrayBuffer {
    const binary = atob(base64);
    const bytes = new Uint8Array(binary.length);
    for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
    return bytes.buffer;
  }

  private arrayBufferToBase64(buffer: ArrayBuffer): string {
    const bytes = new Uint8Array(buffer);
    let binary = '';
    bytes.forEach(b => (binary += String.fromCharCode(b)));
    return btoa(binary);
  }
}
