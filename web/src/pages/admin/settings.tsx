import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { toast } from '@/shared/lib/toast'
import { Card } from '@/shared/ui/card'
import { Button } from '@/shared/ui/button'
import { Label } from '@/shared/ui/label'
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/shared/ui/dialog'
import {
  useDefaultNamespaceSetting,
  useEligibleNamespaces,
  useUpdateDefaultNamespace,
  useBackfillDefaultNamespace,
  usePublishReviewSetting,
  useUpdatePublishReviewSetting,
} from '@/features/admin/use-admin-settings'
import type { DefaultNamespaceBackfillResult } from '@/api/types'

export function AdminSettingsPage() {
  const { t } = useTranslation()
  const { data: setting, isLoading, error: settingError } = useDefaultNamespaceSetting()
  const { data: namespaces } = useEligibleNamespaces()
  const updateMutation = useUpdateDefaultNamespace()
  const backfillMutation = useBackfillDefaultNamespace()
  const { data: publishReviewSetting, isLoading: reviewLoading } = usePublishReviewSetting()
  const updateReviewMutation = useUpdatePublishReviewSetting()

  const [selectedSlug, setSelectedSlug] = useState('')
  const [backfillDialogOpen, setBackfillDialogOpen] = useState(false)
  const [backfillResult, setBackfillResult] = useState<DefaultNamespaceBackfillResult | null>(null)
  const [resultDialogOpen, setResultDialogOpen] = useState(false)

  const currentSlug = setting?.slug ?? ''
  const effectiveSelected = selectedSlug || currentSlug

  const handleSave = async () => {
    const slug = effectiveSelected.trim()
    if (!slug) {
      return
    }
    try {
      await updateMutation.mutateAsync(slug)
      setSelectedSlug('')
      toast.success(t('adminSettings.saveSuccessTitle'), t('adminSettings.saveSuccessDescription'))
    } catch (error) {
      toast.error(
        t('adminSettings.saveErrorTitle'),
        error instanceof Error ? error.message : t('adminSettings.saveErrorTitle'),
      )
    }
  }

  const handleBackfill = async () => {
    setBackfillDialogOpen(false)
    try {
      const result = await backfillMutation.mutateAsync()
      setBackfillResult(result)
      setResultDialogOpen(true)
    } catch (error) {
      toast.error(
        t('adminSettings.backfillErrorTitle'),
        error instanceof Error ? error.message : t('adminSettings.backfillErrorTitle'),
      )
    }
  }

  const handleToggleReview = async () => {
    const next = !publishReviewSetting?.reviewRequired
    try {
      await updateReviewMutation.mutateAsync(next)
      toast.success(
        t('adminSettings.publishReviewSaveSuccessTitle'),
        next
          ? t('adminSettings.publishReviewEnabledDesc')
          : t('adminSettings.publishReviewDisabledDesc'),
      )
    } catch (error) {
      toast.error(
        t('adminSettings.publishReviewErrorTitle'),
        error instanceof Error ? error.message : t('adminSettings.publishReviewErrorTitle'),
      )
    }
  }

  const statusBadge = (status?: string) => {
    if (!status) return null
    const cls =
      status === 'ACTIVE'
        ? 'bg-green-100 text-green-700'
        : status === 'FROZEN'
          ? 'bg-blue-100 text-blue-700'
          : status === 'ARCHIVED'
            ? 'bg-gray-100 text-gray-700'
            : 'bg-muted text-muted-foreground'
    const text =
      status === 'ACTIVE'
        ? t('adminSettings.statusActive')
        : status === 'FROZEN'
          ? t('adminSettings.statusFrozen')
          : status === 'ARCHIVED'
            ? t('adminSettings.statusArchived')
            : status
    return (
      <span className={`inline-flex items-center rounded-md px-2 py-0.5 text-xs font-medium ${cls}`}>
        {text}
      </span>
    )
  }

  if (isLoading) {
    return (
      <div className="space-y-8 animate-fade-up">
        <div>
          <h1 className="mb-2 text-4xl font-bold font-heading">{t('adminSettings.title')}</h1>
          <p className="text-lg text-muted-foreground">{t('adminSettings.subtitle')}</p>
        </div>
        <Card className="p-5">
          <div className="h-20 animate-shimmer rounded-lg" />
        </Card>
      </div>
    )
  }

  return (
    <div className="space-y-8 animate-fade-up">
      <div>
        <h1 className="mb-2 text-4xl font-bold font-heading">{t('adminSettings.title')}</h1>
        <p className="text-lg text-muted-foreground">{t('adminSettings.subtitle')}</p>
      </div>

      <Card className="p-6 space-y-4">
        <div>
          <h2 className="text-xl font-semibold">{t('adminSettings.publishReviewTitle')}</h2>
          <p className="mt-1 text-sm text-muted-foreground">
            {t('adminSettings.publishReviewDescription')}
          </p>
        </div>

        <div className="flex items-center justify-between">
          <div className="space-y-0.5">
            <label htmlFor="publish-review-toggle" className="text-sm font-medium cursor-pointer">
              {t('adminSettings.publishReviewToggleLabel')}
            </label>
            <p className="text-xs text-muted-foreground">
              {publishReviewSetting?.reviewRequired
                ? t('adminSettings.publishReviewEnabledDesc')
                : t('adminSettings.publishReviewDisabledDesc')}
            </p>
          </div>

          <button
            id="publish-review-toggle"
            type="button"
            role="switch"
            aria-checked={publishReviewSetting?.reviewRequired ?? false}
            disabled={reviewLoading || updateReviewMutation.isPending}
            onClick={handleToggleReview}
            className={[
              'relative inline-flex h-6 w-11 shrink-0 cursor-pointer rounded-full border-2 border-transparent',
              'transition-colors duration-200 ease-in-out focus-visible:outline-none focus-visible:ring-2',
              'focus-visible:ring-ring focus-visible:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-50',
              publishReviewSetting?.reviewRequired ? 'bg-primary' : 'bg-input',
            ].join(' ')}
          >
            <span
              aria-hidden="true"
              className={[
                'pointer-events-none inline-block h-5 w-5 rounded-full bg-background shadow-lg',
                'ring-0 transition duration-200 ease-in-out',
                publishReviewSetting?.reviewRequired ? 'translate-x-5' : 'translate-x-0',
              ].join(' ')}
            />
          </button>
        </div>
      </Card>

      <Card className="p-6 space-y-4">
        <div>
          <h2 className="text-xl font-semibold">{t('adminSettings.defaultNamespaceTitle')}</h2>
          <p className="mt-1 text-sm text-muted-foreground">
            {t('adminSettings.defaultNamespaceDescription')}
          </p>
        </div>

        <div className="space-y-2">
          <Label htmlFor="default-namespace-select">{t('adminSettings.selectLabel')}</Label>
          {(namespaces ?? []).length === 0 ? (
            <p className="text-sm text-muted-foreground">{t('adminSettings.noNamespaces')}</p>
          ) : (
            <select
              id="default-namespace-select"
              className="flex h-10 w-full rounded-md border border-input bg-background px-3 py-2 text-sm ring-offset-background focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
              value={effectiveSelected}
              onChange={(e) => setSelectedSlug(e.target.value)}
            >
              <option value="" disabled>
                {t('adminSettings.selectPlaceholder')}
              </option>
              {(namespaces ?? []).map((ns) => (
                <option key={ns.slug} value={ns.slug}>
                  @{ns.slug} — {ns.displayName}
                </option>
              ))}
            </select>
          )}
        </div>

        {setting ? (
          <div className="flex items-center gap-3 rounded-md bg-muted/50 px-4 py-3">
            <span className="text-sm text-muted-foreground">{t('adminSettings.currentLabel')}:</span>
            <span className="font-mono text-sm font-semibold">
              @{setting.slug}
            </span>
            {statusBadge(setting.status)}
          </div>
        ) : settingError ? (
          <div className="rounded-md bg-amber-50 border border-amber-200 px-4 py-3 text-sm text-amber-800">
            {t('adminSettings.notConfigured')}
          </div>
        ) : null}

        <div className="flex justify-end">
          <Button
            type="button"
            onClick={handleSave}
            disabled={updateMutation.isPending || !effectiveSelected || effectiveSelected === currentSlug}
          >
            {t('adminSettings.saveAction')}
          </Button>
        </div>
      </Card>

      <Card className="p-6 space-y-4">
        <div>
          <h2 className="text-xl font-semibold">{t('adminSettings.backfillTitle')}</h2>
          <p className="mt-1 text-sm text-muted-foreground">
            {t('adminSettings.backfillDescription')}
          </p>
        </div>
        <div className="flex justify-end">
          <Button
            type="button"
            variant="secondary"
            onClick={() => setBackfillDialogOpen(true)}
            disabled={backfillMutation.isPending || !setting}
          >
            {t('adminSettings.backfillAction')}
          </Button>
        </div>
      </Card>

      <Dialog open={backfillDialogOpen} onOpenChange={setBackfillDialogOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>{t('adminSettings.backfillConfirmTitle')}</DialogTitle>
            <DialogDescription>
              {t('adminSettings.backfillConfirmDescription', { slug: currentSlug })}
            </DialogDescription>
          </DialogHeader>
          <DialogFooter>
            <Button variant="outline" onClick={() => setBackfillDialogOpen(false)}>
              {t('adminSettings.cancelAction')}
            </Button>
            <Button onClick={handleBackfill} disabled={backfillMutation.isPending}>
              {t('adminSettings.backfillConfirmAction')}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={resultDialogOpen} onOpenChange={setResultDialogOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>{t('adminSettings.backfillResultTitle')}</DialogTitle>
            <DialogDescription>
              {backfillResult
                ? t('adminSettings.backfillResultDescription', {
                    created: backfillResult.createdCount,
                    existing: backfillResult.existingCount,
                    total: backfillResult.totalProcessed,
                  })
                : ''}
            </DialogDescription>
          </DialogHeader>
          <DialogFooter>
            <Button onClick={() => setResultDialogOpen(false)}>{t('adminSettings.saveAction')}</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  )
}
