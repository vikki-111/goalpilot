import { useEffect } from 'react';
import { useAuthStore } from '@/store/authStore';

/**
 * Reads auth state from the store and restores the session once on mount by validating
 * the stored bearer token against the API.
 */
export function useAuth() {
  const { profile, role, loading, restore } = useAuthStore();

  useEffect(() => {
    if (loading) restore();
  }, [loading, restore]);

  return { profile, role, loading };
}
