export type { SessionBody } from './schema';

/** Dạng lỗi duy nhất của API (SDS 4.6). */
export interface ApiError {
  code: string;
  message: string;
  fields: Record<string, string> | null;
  data: Record<string, unknown> | null;
  traceId: string | null;
}
