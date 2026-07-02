import { createElement } from 'react'
import { renderToStaticMarkup } from 'react-dom/server'
import { afterEach, describe, expect, it, vi } from 'vitest'
import {
  InstallCommand,
  buildSkillhubInstallCommand,
  buildSkillhubInstallCommandWithPackage,
  getBaseUrl,
} from './install-command'

vi.mock('react-i18next', () => ({
  useTranslation: () => ({
    t: (key: string) => key,
  }),
}))

describe('install-command', () => {
  const originalWindow = globalThis.window

  function setMockWindow(appBaseUrl?: string, cliPackageName = '@bestmes/skillhub', npmRegistryUrl = 'https://registry.npmjs.org') {
    const location = {
      protocol: 'https:',
      host: 'fallback.example.com',
    } satisfies Pick<Location, 'protocol' | 'host'>

    Object.defineProperty(globalThis, 'window', {
      configurable: true,
      writable: true,
      value: {
        __SKILLHUB_RUNTIME_CONFIG__: {
          appBaseUrl,
          cliPackageName,
          npmRegistryUrl,
        },
        location,
      } satisfies {
        location: Pick<Location, 'protocol' | 'host'>
      } & {
        __SKILLHUB_RUNTIME_CONFIG__: {
          appBaseUrl?: string
          cliPackageName?: string
          npmRegistryUrl?: string
        }
      },
    })
  }

  afterEach(() => {
    if (originalWindow) {
      Object.defineProperty(globalThis, 'window', {
        configurable: true,
        writable: true,
        value: originalWindow,
      })
      return
    }
    Reflect.deleteProperty(globalThis, 'window')
  })

  it('builds a one-line SkillHub npx command for the global namespace', () => {
    expect(buildSkillhubInstallCommand('global', 'my-skill', 'https://skill.xfyun.cn')).toBe(
      'npx --@bestmes:registry=https://registry.npmjs.org @bestmes/skillhub@latest install my-skill --registry https://skill.xfyun.cn',
    )
  })

  it('builds a one-line SkillHub npx command with namespace for team skills', () => {
    expect(buildSkillhubInstallCommand('team-alpha', 'my-skill', 'https://skill.xfyun.cn')).toBe(
      'npx --@bestmes:registry=https://registry.npmjs.org @bestmes/skillhub@latest install my-skill --namespace team-alpha --registry https://skill.xfyun.cn',
    )
  })

  it('builds commands with configured npm registry and package name', () => {
    expect(buildSkillhubInstallCommandWithPackage(
      'global',
      'my-skill',
      'https://skills.example.test',
      '@scope/private-skillhub',
      'https://npm.example.test/repository/npm-private/',
    )).toBe(
      'npx --@scope:registry=https://npm.example.test/repository/npm-private/ @scope/private-skillhub@latest install my-skill --registry https://skills.example.test',
    )
  })

  it('uses global npm registry only for unscoped package names', () => {
    expect(buildSkillhubInstallCommandWithPackage(
      'global',
      'my-skill',
      'https://skills.example.test',
      'skillhub',
      'https://npm.example.test/repository/npm-private/',
    )).toBe(
      'npx --registry https://npm.example.test/repository/npm-private skillhub@latest install my-skill --registry https://skills.example.test',
    )
  })

  it('uses the runtime app base url when available', () => {
    setMockWindow('https://app.example.com')

    expect(getBaseUrl()).toBe('https://app.example.com')
  })

  it('falls back to the browser origin when the app base url is missing', () => {
    setMockWindow()
    expect(getBaseUrl()).toBe('https://fallback.example.com')
  })

  it('falls back to browser origin when app base url is localhost', () => {
    setMockWindow('http://localhost')
    expect(getBaseUrl()).toBe('https://fallback.example.com')
  })

  it('falls back to browser origin when app base url contains localhost', () => {
    setMockWindow('http://localhost:8080')
    expect(getBaseUrl()).toBe('https://fallback.example.com')
  })

  it('renders the install command in a more compact code block', () => {
    setMockWindow('http://localhost:3000')

    const html = renderToStaticMarkup(createElement(InstallCommand, { namespace: 'global', slug: 'meeting-minutes-generator' }))

    expect(html).toContain('px-4 py-3')
    expect(html).toContain('leading-relaxed')
    expect(html).toContain('break-all')
  })

  it('renders only the SkillHub CLI install command', () => {
    setMockWindow('https://app.example.com')

    const html = renderToStaticMarkup(createElement(InstallCommand, {
      namespace: 'team-alpha',
      slug: 'meeting-minutes-generator',
    }))

    expect(html).toContain('npx --@bestmes:registry=https://registry.npmjs.org @bestmes/skillhub@latest install meeting-minutes-generator --namespace team-alpha --registry https://app.example.com')
    expect(html).not.toContain('skillDetail.installMethodClawhub')
  })

  it('renders the install command with runtime package metadata', () => {
    setMockWindow('https://app.example.com', '@company/skillhub', 'https://npm.company.test/')

    const html = renderToStaticMarkup(createElement(InstallCommand, {
      namespace: 'global',
      slug: 'meeting-minutes-generator',
    }))

    expect(html).toContain('npx --@company:registry=https://npm.company.test/ @company/skillhub@latest install meeting-minutes-generator --registry https://app.example.com')
  })
})
