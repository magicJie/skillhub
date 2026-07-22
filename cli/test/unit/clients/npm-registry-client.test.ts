import { describe, expect, test } from 'bun:test'
import {
  NpmRegistryClient,
  type NpmViewRunner
} from '../../../src/clients/npm-registry-client'

const npmUnavailable: NpmViewRunner = async () => ({
  success: false,
  stdout: '',
  stderr: 'npm not found',
  unavailable: true
})

function fallbackClient(fetchImpl: typeof fetch, env: NodeJS.ProcessEnv): NpmRegistryClient {
  return new NpmRegistryClient(fetchImpl, 10_000, env, npmUnavailable)
}

describe('NpmRegistryClient', () => {
  test('uses npm view so npm can resolve scoped .npmrc configuration', async () => {
    let capturedCommand: readonly string[] = []
    const npmView: NpmViewRunner = async (command) => {
      capturedCommand = command
      return { success: true, stdout: '"1.2.3"\n', stderr: '' }
    }
    const unexpectedFetch = (async () => {
      throw new Error('HTTP fallback must not run')
    }) as unknown as typeof fetch
    const client = new NpmRegistryClient(unexpectedFetch, 10_000, {}, npmView)

    await expect(client.latestVersion()).resolves.toBe('1.2.3')
    expect(capturedCommand.slice(1)).toEqual([
      'view',
      '@bestmes/skillhub@latest',
      'version',
      '--json'
    ])
    expect(capturedCommand).not.toContain('--registry')
  })

  test('passes the explicit SkillHub registry override to npm view', async () => {
    let capturedCommand: readonly string[] = []
    const npmView: NpmViewRunner = async (command) => {
      capturedCommand = command
      return { success: true, stdout: '"1.2.3"', stderr: '' }
    }
    const client = new NpmRegistryClient(fetch, 10_000, {
      SKILLHUB_NPM_REGISTRY: 'https://registry.example.test/npm/'
    }, npmView)

    await expect(client.latestVersion()).resolves.toBe('1.2.3')
    expect(capturedCommand.slice(-2)).toEqual([
      '--registry',
      'https://registry.example.test/npm/'
    ])
  })

  test('surfaces npm lookup failures without falling back to the public registry', async () => {
    let fetchCalls = 0
    const unexpectedFetch = (async () => {
      fetchCalls += 1
      return Response.json({ version: '9.9.9' })
    }) as unknown as typeof fetch
    const npmView: NpmViewRunner = async () => ({
      success: false,
      stdout: '',
      stderr: 'request failed for https://user:secret@registry.example.test; _authToken=top-secret'
    })
    const client = new NpmRegistryClient(unexpectedFetch, 10_000, {}, npmView)

    await expect(client.latestVersion()).rejects.toMatchObject({
      message: 'npm registry lookup failed',
      exitCode: 3,
      details: {
        cause: 'request failed for https://***:***@registry.example.test; _authToken=***',
        next: 'check .npmrc registry, authentication, proxy configuration, and retry'
      }
    })
    expect(fetchCalls).toBe(0)
  })

  test('reports malformed npm output as a registry response error', async () => {
    const npmView: NpmViewRunner = async () => ({
      success: true,
      stdout: '{"unexpected":true}',
      stderr: ''
    })
    const client = new NpmRegistryClient(fetch, 10_000, {}, npmView)

    await expect(client.latestVersion()).rejects.toMatchObject({
      message: 'npm registry response missing version',
      exitCode: 3
    })
  })

  test('uses npm_config_registry when checking the latest version', async () => {
    let requestedUrl = ''
    const successfulFetch = (async (input: RequestInfo | URL) => {
      requestedUrl = String(input)
      return Response.json({ version: '1.2.3' })
    }) as typeof fetch
    const client = fallbackClient(successfulFetch, {
      npm_config_registry: 'https://registry.npmmirror.com'
    })

    await expect(client.latestVersion()).resolves.toBe('1.2.3')
    expect(requestedUrl).toBe('https://registry.npmmirror.com/%40bestmes%2Fskillhub/latest')
  })

  test('uses SkillHub registry override before npm registry env vars', async () => {
    let requestedUrl = ''
    const successfulFetch = (async (input: RequestInfo | URL) => {
      requestedUrl = String(input)
      return Response.json({ version: '1.2.3' })
    }) as typeof fetch
    const client = fallbackClient(successfulFetch, {
      SKILLHUB_NPM_REGISTRY: 'https://skillhub-registry.example.test/npm/',
      npm_config_registry: 'https://lower-priority.example.test',
      NPM_CONFIG_REGISTRY: 'https://lowest-priority.example.test'
    })

    await expect(client.latestVersion()).resolves.toBe('1.2.3')
    expect(requestedUrl).toBe('https://skillhub-registry.example.test/npm/%40bestmes%2Fskillhub/latest')
  })

  test('resolves registry env names case-insensitively for Windows compatibility', async () => {
    let requestedUrl = ''
    const successfulFetch = (async (input: RequestInfo | URL) => {
      requestedUrl = String(input)
      return Response.json({ version: '1.2.3' })
    }) as typeof fetch
    const client = fallbackClient(successfulFetch, {
      skillhub_npm_registry: 'https://windows-env.example.test'
    })

    await expect(client.latestVersion()).resolves.toBe('1.2.3')
    expect(requestedUrl).toBe('https://windows-env.example.test/%40bestmes%2Fskillhub/latest')
  })

  test('ignores empty registry env values before falling back', async () => {
    let requestedUrl = ''
    const successfulFetch = (async (input: RequestInfo | URL) => {
      requestedUrl = String(input)
      return Response.json({ version: '1.2.3' })
    }) as typeof fetch
    const client = fallbackClient(successfulFetch, {
      SKILLHUB_NPM_REGISTRY: '   ',
      npm_config_registry: '',
      NPM_CONFIG_REGISTRY: 'https://registry.example.test'
    })

    await expect(client.latestVersion()).resolves.toBe('1.2.3')
    expect(requestedUrl).toBe('https://registry.example.test/%40bestmes%2Fskillhub/latest')
  })

  test('uses the default npm registry when no registry is configured', async () => {
    let requestedUrl = ''
    const successfulFetch = (async (input: RequestInfo | URL) => {
      requestedUrl = String(input)
      return Response.json({ version: '1.2.3' })
    }) as typeof fetch
    const client = fallbackClient(successfulFetch, {})

    await expect(client.latestVersion()).resolves.toBe('1.2.3')
    expect(requestedUrl).toBe('https://registry.npmjs.org/%40bestmes%2Fskillhub/latest')
  })

  test('classifies network failures as CLI errors', async () => {
    const failingFetch = (async () => {
      throw new TypeError('fetch failed')
    }) as unknown as typeof fetch
    const client = fallbackClient(failingFetch, {
      NPM_CONFIG_REGISTRY: 'https://registry.example.test'
    })

    await expect(client.latestVersion()).rejects.toMatchObject({
      message: 'npm registry unreachable',
      exitCode: 3,
      details: {
        registry: 'https://registry.example.test',
        cause: 'fetch failed',
        next: 'check npm registry/proxy configuration and retry'
      }
    })
  })

  test('reports registry context for non-2xx responses', async () => {
    const failingFetch = (async () => new Response('{}', { status: 503 })) as unknown as typeof fetch
    const client = fallbackClient(failingFetch, {
      SKILLHUB_NPM_REGISTRY: 'https://registry.example.test'
    })

    await expect(client.latestVersion()).rejects.toMatchObject({
      message: 'npm registry returned 503',
      exitCode: 3,
      details: {
        registry: 'https://registry.example.test'
      }
    })
  })

  test('rejects registry responses without a version', async () => {
    const failingFetch = (async () => Response.json({ name: '@bestmes/skillhub' })) as unknown as typeof fetch
    const client = fallbackClient(failingFetch, {
      npm_config_registry: 'https://registry.example.test'
    })

    await expect(client.latestVersion()).rejects.toMatchObject({
      message: 'npm registry response missing version',
      exitCode: 3,
      details: {
        registry: 'https://registry.example.test'
      }
    })
  })

  test('rejects invalid JSON registry responses', async () => {
    const failingFetch = (async () => new Response('<html>not json</html>')) as unknown as typeof fetch
    const client = fallbackClient(failingFetch, {
      npm_config_registry: 'https://registry.example.test'
    })

    await expect(client.latestVersion()).rejects.toMatchObject({
      message: 'npm registry response invalid',
      exitCode: 3,
      details: {
        registry: 'https://registry.example.test'
      }
    })
  })

  test('rejects invalid registry configuration', async () => {
    const client = fallbackClient(fetch, {
      npm_config_registry: 'https://['
    })

    await expect(client.latestVersion()).rejects.toMatchObject({
      message: 'invalid npm registry URL',
      exitCode: 5,
      details: {
        registry: 'https://[',
        next: 'check npm registry configuration and retry'
      }
    })
  })
})
