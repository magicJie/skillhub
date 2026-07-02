import { useMemo } from 'react'
import { useTranslation } from 'react-i18next'
import { Check, Copy } from 'lucide-react'
import { Button } from '@/shared/ui/button'
import { useCopyToClipboard } from '@/shared/lib/clipboard'

interface InstallCommandProps {
  namespace: string
  slug: string
  version?: string
}

export function getBaseUrl(): string {
  if (typeof window === 'undefined') {
    return ''
  }
  const runtimeConfig = window.__SKILLHUB_RUNTIME_CONFIG__
  const configuredUrl = runtimeConfig?.appBaseUrl
  // Use configured URL only if it's set and not localhost
  if (configuredUrl && !configuredUrl.includes('localhost')) {
    return configuredUrl
  }
  // Fallback to current page origin
  return `${window.location.protocol}//${window.location.host}`
}

export function buildSkillhubInstallCommand(namespace: string, slug: string, baseUrl: string): string {
  return buildSkillhubInstallCommandWithPackage(namespace, slug, baseUrl, getCliPackageName(), getNpmRegistryUrl())
}

export function buildSkillhubInstallCommandWithPackage(
  namespace: string,
  slug: string,
  baseUrl: string,
  cliPackageName: string,
  npmRegistryUrl: string,
): string {
  const namespaceArg = namespace === 'global' ? '' : ` --namespace ${namespace}`
  const npmRegistryArg = getNpmRegistryArg(cliPackageName, npmRegistryUrl)
  const npmRegistryPrefix = npmRegistryArg ? `${npmRegistryArg} ` : ''
  return `npx ${npmRegistryPrefix}${cliPackageName}@latest install ${slug}${namespaceArg} --registry ${baseUrl}`
}

function getCliPackageName(): string {
  if (typeof window === 'undefined') {
    return '@bestmes/skillhub'
  }
  return window.__SKILLHUB_RUNTIME_CONFIG__?.cliPackageName || '@bestmes/skillhub'
}

function getNpmRegistryUrl(): string {
  if (typeof window === 'undefined') {
    return 'https://registry.npmjs.org'
  }
  return window.__SKILLHUB_RUNTIME_CONFIG__?.npmRegistryUrl || 'https://registry.npmjs.org'
}

function trimTrailingSlash(value: string): string {
  return value.replace(/\/+$/, '')
}

function getNpmRegistryArg(packageName: string, registryUrl: string): string {
  const normalizedRegistryUrl = registryUrl.trim()
  if (!normalizedRegistryUrl) {
    return ''
  }
  const scope = getPackageScope(packageName)
  return scope ? `--${scope}:registry=${normalizedRegistryUrl}` : `--registry ${trimTrailingSlash(normalizedRegistryUrl)}`
}

function getPackageScope(packageName: string): string {
  if (!packageName.startsWith('@')) {
    return ''
  }
  const slashIndex = packageName.indexOf('/')
  return slashIndex > 1 ? packageName.slice(0, slashIndex) : ''
}

interface CommandBlockProps {
  command: string
}

function CommandBlock({ command }: CommandBlockProps) {
  const { t } = useTranslation()
  const [copied, copy] = useCopyToClipboard()

  const handleCopy = async () => {
    try {
      await copy(command)
    } catch (err) {
      console.error('Failed to copy:', err)
    }
  }

  return (
    <div className="relative overflow-hidden rounded-xl border border-border/60 bg-muted/50">
      <Button
        type="button"
        variant="ghost"
        size="icon"
        onClick={handleCopy}
        title={copied ? t('copyButton.copied') : t('copyButton.copy')}
        aria-label={copied ? t('copyButton.copied') : t('copyButton.copy')}
        className="absolute right-2 top-2 z-10 h-8 w-8 rounded-md bg-background/80 backdrop-blur hover:bg-background"
      >
        {copied ? <Check className="h-4 w-4" /> : <Copy className="h-4 w-4" />}
      </Button>
      <pre className="px-4 py-3 pr-14 whitespace-pre-wrap break-all">
        <code className="font-mono text-[13px] leading-relaxed text-foreground whitespace-pre-wrap break-all sm:text-sm">
          {command}
        </code>
      </pre>
    </div>
  )
}

export function InstallCommand({ namespace, slug }: InstallCommandProps) {
  const baseUrl = useMemo(() => getBaseUrl(), [])
  const skillhubCommand = useMemo(() => buildSkillhubInstallCommand(namespace, slug, baseUrl), [baseUrl, namespace, slug])

  return (
    <CommandBlock command={skillhubCommand} />
  )
}
