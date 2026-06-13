import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { CertificateRequest, CertificateResponse } from '../models/certificate.model';
import { environment } from '../../../environments/environment';

@Injectable({ providedIn: 'root' })
export class CertificateService {
  private readonly base = `${environment.apiUrl}/certificates`;

  constructor(private http: HttpClient) {}

  getAll(): Observable<CertificateResponse[]> {
    return this.http.get<CertificateResponse[]>(this.base);
  }

  getById(id: number): Observable<CertificateResponse> {
    return this.http.get<CertificateResponse>(`${this.base}/${id}`);
  }

  issue(req: CertificateRequest): Observable<CertificateResponse> {
    return this.http.post<CertificateResponse>(this.base, req);
  }

  revoke(id: number, reason: string): Observable<void> {
    return this.http.post<void>(`${this.base}/${id}/revoke`, { reason });
  }

  downloadPem(id: number): Observable<Blob> {
    return this.http.get(`${this.base}/${id}/download`, { responseType: 'blob' });
  }
}
