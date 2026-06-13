export interface CertificateRequest {
  type: 'ROOT' | 'INTERMEDIATE' | 'END_ENTITY';
  commonName: string;
  organization?: string;
  organizationalUnit?: string;
  country?: string;
  state?: string;
  locality?: string;
  email?: string;
  validFrom: string;
  validTo: string;
  issuerId?: number;
  keyUsage?: string[];
  extendedKeyUsage?: string[];
  basicConstraintsCa?: boolean;
}

export interface CertificateResponse {
  id: number;
  serialNumber: string;
  type: string;
  commonName: string;
  organization?: string;
  organizationalUnit?: string;
  country?: string;
  email?: string;
  validFrom: string;
  validTo: string;
  revoked: boolean;
  revocationReason?: string;
  revokedAt?: string;
  keyUsage?: string;
  extendedKeyUsage?: string;
  caCertificate: boolean;
  issuerId?: number;
  issuerCommonName?: string;
  createdAt: string;
}
