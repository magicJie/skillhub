import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { adminApi } from '@/api/client'
import type { DefaultNamespaceSetting, DefaultNamespaceBackfillResult, Namespace } from '@/api/types'

async function getDefaultNamespace(): Promise<DefaultNamespaceSetting> {
  return adminApi.getDefaultNamespace()
}

async function listEligibleNamespaces(): Promise<Namespace[]> {
  return adminApi.listEligibleNamespaces()
}

async function updateDefaultNamespace(slug: string): Promise<DefaultNamespaceSetting> {
  return adminApi.updateDefaultNamespace(slug)
}

async function backfillDefaultNamespace(): Promise<DefaultNamespaceBackfillResult> {
  return adminApi.backfillDefaultNamespace()
}

export function useDefaultNamespaceSetting() {
  return useQuery({
    queryKey: ['admin', 'settings', 'default-namespace'],
    queryFn: getDefaultNamespace,
  })
}

export function useEligibleNamespaces() {
  return useQuery({
    queryKey: ['admin', 'settings', 'eligible-namespaces'],
    queryFn: listEligibleNamespaces,
  })
}

export function useUpdateDefaultNamespace() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: updateDefaultNamespace,
    onSuccess: (setting) => {
      queryClient.setQueryData<DefaultNamespaceSetting>(
        ['admin', 'settings', 'default-namespace'],
        setting,
      )
    },
  })
}

export function useBackfillDefaultNamespace() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: backfillDefaultNamespace,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['namespaces'] })
    },
  })
}
