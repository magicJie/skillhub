import { Github, Gitlab, KeyRound, LockKeyhole, ShieldCheck } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { Button } from '@/shared/ui/button'
import { useAuthMethods } from './use-auth-methods'

interface LoginButtonProps {
  returnTo?: string
  adminEntry?: boolean
}

/**
 * Returns the appropriate icon for a given OAuth provider.
 */
function OAuthIcon({ provider, icon }: { provider: string, icon?: string }) {
  const normalizedIcon = (icon || provider).toLowerCase()
  const className = 'w-5 h-5 mr-3 shrink-0'

  if (normalizedIcon === 'github') {
    return <Github aria-hidden="true" className={className} />
  }
  if (normalizedIcon === 'gitlab') {
    return <Gitlab aria-hidden="true" className={className} />
  }
  if (normalizedIcon === 'key' || normalizedIcon === 'keycloak') {
    return <KeyRound aria-hidden="true" className={className} />
  }
  if (normalizedIcon === 'lock' || normalizedIcon === 'password') {
    return <LockKeyhole aria-hidden="true" className={className} />
  }
  return <ShieldCheck aria-hidden="true" className={className} />
}

/**
 * Renders OAuth login buttons from the auth-method catalog returned by the backend.
 */
export function LoginButton({ returnTo, adminEntry = false }: LoginButtonProps) {
  const { t } = useTranslation()
  const { data, isLoading } = useAuthMethods(returnTo, adminEntry)

  const providers = (data ?? [])
    .filter((method) => method.methodType === 'OAUTH_REDIRECT')
    .sort((left, right) => Number(Boolean(right.primary)) - Number(Boolean(left.primary)))

  if (isLoading) {
    return (
      <div className="space-y-3">
        <Button className="w-full h-12" disabled>
          <div className="w-5 h-5 rounded-full animate-shimmer mr-3" />
          {t('loginButton.loading')}
        </Button>
      </div>
    )
  }

  return (
    <div className="space-y-3">
      {providers.map((provider) => (
        <Button
          key={provider.id}
          className="w-full h-12 text-base"
          variant={provider.primary ? 'default' : 'outline'}
          onClick={() => {
            window.location.href = provider.actionUrl
          }}
        >
          <OAuthIcon provider={provider.provider} icon={provider.icon} />
          {t('loginButton.loginWith', { name: provider.displayName })}
        </Button>
      ))}
    </div>
  )
}
