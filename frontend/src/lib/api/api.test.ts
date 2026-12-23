import { describe, expect, it } from 'vitest';
import { AxiosError, type AxiosResponse } from 'axios';
import { clearAccessToken, getAccessToken, setAccessToken } from './tokenStore';
import { ApiClientError, parseApiError } from './errors';

describe('tokenStore', () => {
  it('stores and clears JWT strictly in memory without localStorage', () => {
    localStorage.clear();
    setAccessToken('jwt-abc', '2099-01-01T00:00:00Z');
    expect(getAccessToken()).toBe('jwt-abc');
    expect(localStorage.length).toBe(0);

    clearAccessToken();
    expect(getAccessToken()).toBeNull();
  });
});

describe('parseApiError', () => {
  it('parses structured backend ApiErrorResponse including fieldErrors', () => {
    const response = {
      status: 400,
      data: {
        success: false,
        status: 400,
        errorCode: 'VALIDATION_ERROR',
        message: 'Request validation failed',
        fieldErrors: [{ field: 'sku', message: 'SKU is required' }],
      },
    } as AxiosResponse;
    const err = new AxiosError('Bad Request', '400', undefined, undefined, response);

    const parsed = parseApiError(err);
    expect(parsed).toBeInstanceOf(ApiClientError);
    expect(parsed.status).toBe(400);
    expect(parsed.errorCode).toBe('VALIDATION_ERROR');
    expect(parsed.fieldErrors).toHaveLength(1);
    expect(parsed.fieldErrors[0].field).toBe('sku');
  });

  it('handles network errors gracefully', () => {
    const err = new AxiosError('Network Error');
    const parsed = parseApiError(err);
    expect(parsed.isNetworkError).toBe(true);
    expect(parsed.errorCode).toBe('NETWORK_ERROR');
  });
});
