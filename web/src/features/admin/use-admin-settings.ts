import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { adminApi } from '@/api/client'
import type { DefaultNamespaceSetting, DefaultNamespaceBackfillResult, Namespace, PublishReviewSetting } from '@/api/types'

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

async function getPublishReviewSetting(): Promise<PublishReviewSetting> {
  return adminApi.getPublishReviewSetting()
}

async function updatePublishReviewSetting(reviewRequired: boolean): Promise<PublishReviewSetting> {
  return adminApi.updatePublishReviewSetting(reviewRequired)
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

export function usePublishReviewSetting() {
  return useQuery({
    queryKey: ['admin', 'settings', 'publish-review'],
    queryFn: getPublishReviewSetting,
  })
}

export function useUpdatePublishReviewSetting() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: updatePublishReviewSetting,
    onSuccess: (setting) => {
      queryClient.setQueryData<PublishReviewSetting>(
        ['admin', 'settings', 'publish-review'],
        setting,
      )
    },
  })
}
