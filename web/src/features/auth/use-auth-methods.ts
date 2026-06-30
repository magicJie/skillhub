import { useQuery } from '@tanstack/react-query'
import { authApi } from '@/api/client'
import type { AuthMethod } from '@/api/types'

/**
 * Loads the backend-advertised authentication methods for the current entry point.
 */
export function useAuthMethods(returnTo?: string, adminEntry = false) {
  return useQuery<AuthMethod[]>({
    queryKey: ['auth', 'methods', returnTo ?? '', adminEntry],
    queryFn: () => authApi.getMethods(returnTo, adminEntry),
  })
}
