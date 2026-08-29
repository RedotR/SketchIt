import { api } from './client';
import type { AuthResponse } from './types';

export const authApi = {
  register: (username: string, password: string): Promise<AuthResponse> =>
    api.post<AuthResponse>('/api/auth/register', { username, password }),

  login: (username: string, password: string): Promise<AuthResponse> =>
    api.post<AuthResponse>('/api/auth/login', { username, password }),
};
