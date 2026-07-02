export interface LoginRequest {
  username: string;
  password: string;
}

export interface RegisterRequest {
  username: string;
  email: string;
  password: string;
  role?: string | null;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  accessTokenExpiresIn: number;
  refreshTokenExpiresIn: number;
  sessionId?: string | null;
  username: string;
  roles: string[];
}

export interface CurrentUser {
  username: string;
  email?: string;
  authorities: string[];
  authenticated: boolean;
}

export interface AuthState {
  accessToken: string | null;
  refreshToken: string | null;
  sessionId: string | null;
  username: string | null;
  roles: string[];
  authenticated: boolean;
}
