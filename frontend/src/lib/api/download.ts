import { apiClient } from './client';

export async function downloadCsv(
  path: string,
  filename: string,
  params?: Record<string, string | number | boolean | undefined>,
): Promise<void> {
  const cleanParams: Record<string, string | number | boolean> = { format: 'csv' };
  if (params) {
    for (const [key, value] of Object.entries(params)) {
      if (value !== undefined && value !== '') {
        cleanParams[key] = value;
      }
    }
  }

  const response = await apiClient.get<Blob>(path, {
    params: cleanParams,
    responseType: 'blob',
    headers: { Accept: 'text/csv' },
  });

  const blob = new Blob([response.data], { type: 'text/csv;charset=utf-8;' });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
}
