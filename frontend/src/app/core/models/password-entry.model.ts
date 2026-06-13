export interface PasswordEntry {
  id: number;
  siteName: string;
  username: string;
  encryptedPassword: string;
  createdAt: string;
  updatedAt: string;
}

export interface PasswordEntryRequest {
  siteName: string;
  username: string;
  encryptedPassword: string;
}
