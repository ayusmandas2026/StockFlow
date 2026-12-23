// Strictly in-memory JWT access token store.
// Tokens are intentionally NEVER written to localStorage or sessionStorage.
let accessToken: string | null = null;
let expiresAt: string | null = null;

export function getAccessToken(): string | null {
  return accessToken;
}

export function getTokenExpiresAt(): string | null {
  return expiresAt;
}

export function setAccessToken(token: string | null, tokenExpiresAt: string | null = null): void {
  accessToken = token;
  expiresAt = tokenExpiresAt;
}

export function clearAccessToken(): void {
  accessToken = null;
  expiresAt = null;
}

export function isTokenExpired(): boolean {
  if (!accessToken || !expiresAt) {
    return true;
  }
  return Date.now() >= new Date(expiresAt).getTime();
}
