import { create } from 'zustand';
import type { Profile, UserRole } from '@/types';
import { endpoints } from '@/lib/endpoints';
import { getToken, setToken } from '@/lib/api';

/**
 * Local auth state. The source of truth is the bearer token in localStorage plus the
 * profile fetched from the API; there is no Supabase client anymore.
 */

interface AuthState {
  profile: Profile | null;
  role: UserRole | null;
  loading: boolean;
  login: (email: string, password: string) => Promise<void>;
  restore: () => Promise<void>;
  setProfile: (profile: Profile) => void;
  logout: () => void;
  refreshProfile: () => Promise<void>;
}

export const useAuthStore = create<AuthState>((set) => ({
  profile: null,
  role: null,
  loading: true,

  login: async (email, password) => {
    const { token, profile } = await endpoints.auth.login(email, password);
    setToken(token);
    set({ profile, role: profile.role, loading: false });
  },

  /** Called once on app start: validates the stored token against /auth/me. */
  restore: async () => {
    if (!getToken()) {
      set({ profile: null, role: null, loading: false });
      return;
    }
    try {
      const profile = await endpoints.auth.me();
      set({ profile, role: profile.role, loading: false });
    } catch {
      setToken(null);
      set({ profile: null, role: null, loading: false });
    }
  },

  setProfile: (profile) => set({ profile, role: profile.role, loading: false }),

  logout: () => {
    setToken(null);
    set({ profile: null, role: null, loading: false });
  },

  refreshProfile: async () => {
    try {
      const profile = await endpoints.auth.me();
      set({ profile, role: profile.role });
    } catch {
      /* keep the last known profile; the next API call will surface auth errors */
    }
  },
}));
