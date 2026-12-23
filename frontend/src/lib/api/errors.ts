import axios from 'axios';
import type { ApiErrorResponse, FieldErrorDetail } from '../../types/api';

export class ApiClientError extends Error {
  public readonly status: number;
  public readonly errorCode: string;
  public readonly fieldErrors: FieldErrorDetail[];
  public readonly isNetworkError: boolean;

  constructor(
    message: string,
    status = 0,
    errorCode = 'UNKNOWN_ERROR',
    fieldErrors: FieldErrorDetail[] = [],
    isNetworkError = false,
  ) {
    super(message);
    this.name = 'ApiClientError';
    this.status = status;
    this.errorCode = errorCode;
    this.fieldErrors = fieldErrors;
    this.isNetworkError = isNetworkError;
  }
}

export function parseApiError(error: unknown): ApiClientError {
  if (error instanceof ApiClientError) {
    return error;
  }

  if (axios.isAxiosError(error)) {
    if (!error.response) {
      return new ApiClientError(
        'Network error. Please verify the backend server is reachable.',
        0,
        'NETWORK_ERROR',
        [],
        true,
      );
    }

    const { status, data } = error.response;
    const payload = data as Partial<ApiErrorResponse> | undefined;

    if (payload && typeof payload === 'object' && payload.message) {
      return new ApiClientError(
        payload.message,
        payload.status ?? status,
        payload.errorCode ?? `HTTP_${status}`,
        payload.fieldErrors ?? [],
      );
    }

    return new ApiClientError(
      error.message || `Request failed with status ${status}`,
      status,
      `HTTP_${status}`,
    );
  }

  if (error instanceof Error) {
    return new ApiClientError(error.message);
  }

  return new ApiClientError('An unexpected error occurred.');
}
