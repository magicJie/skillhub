import { describe, expect, test } from 'bun:test'
import { startFakeRegistry } from '../helpers/fake-registry'
import { createTempHome } from '../helpers/temp-env'
import { runCli } from '../helpers/run-cli'

describe('config command', () => {
  test.each(['-h', '--help'])('shows the supported syntax and examples with %s', async helpFlag => {
    const result = await runCli(['config', helpFlag])

    expect(result.exitCode).toBe(0)
    expect(result.stdout).toContain('Usage:')
    expect(result.stdout).toContain('skillhub config set registry <url> [--json]')
    expect(result.stdout).toContain('Examples:')
    expect(result.stdout).toContain('skillhub config set registry https://skillhub.example.com')
    expect(result.stdout).not.toContain('<action> <key> <value>')
  })

  test('sets the default registry used by later commands', async () => {
    const env = await createTempHome()
    const processEnv = { HOME: env.home, USERPROFILE: env.home }
    const registry = await startFakeRegistry({
      searchItems: [{
        namespace: 'global',
        slug: 'pdf-parser',
        latestVersion: '1.2.3',
        summary: 'Parse PDF files'
      }]
    })

    try {
      const result = await runCli([
        'config',
        'set',
        'registry',
        `${registry.url}/`
      ], processEnv)

      expect(result.exitCode).toBe(0)
      expect(result.stdout).toBe(`Set registry to ${registry.url}`)
      expect(await Bun.file(`${env.home}/.skillhub/config.json`).json()).toMatchObject({
        registry: registry.url
      })

      // A separate CLI process has no --registry flag or environment override.
      // Its successful response proves it read config.json and sent the request
      // to the persisted registry URL.
      const search = await runCli(['search', 'pdf'], processEnv)
      expect(search.exitCode).toBe(0)
      expect(search.stdout).toContain('global/pdf-parser  1.2.3  Parse PDF files')
    } finally {
      registry.stop()
    }
  })

  test('supports JSON output', async () => {
    const env = await createTempHome()
    const result = await runCli([
      'config',
      'set',
      'registry',
      'https://skillhub.example.com',
      '--json'
    ], { HOME: env.home, USERPROFILE: env.home })

    expect(result.exitCode).toBe(0)
    expect(JSON.parse(result.stdout)).toEqual({
      ok: true,
      key: 'registry',
      value: 'https://skillhub.example.com'
    })
  })

  test('rejects unsupported keys without writing config', async () => {
    const env = await createTempHome()
    const result = await runCli([
      'config',
      'set',
      'token',
      'secret'
    ], { HOME: env.home, USERPROFILE: env.home })

    expect(result.exitCode).toBe(5)
    expect(result.stderr).toContain('unsupported config key: token')
    expect(await Bun.file(`${env.home}/.skillhub/config.json`).exists()).toBe(false)
  })

  test('rejects unsupported actions without writing config', async () => {
    const env = await createTempHome()
    const result = await runCli([
      'config',
      'get',
      'registry',
      'unused'
    ], { HOME: env.home, USERPROFILE: env.home })

    expect(result.exitCode).toBe(5)
    expect(result.stderr).toContain('unsupported config action: get')
    expect(await Bun.file(`${env.home}/.skillhub/config.json`).exists()).toBe(false)
  })

  test('rejects non-HTTP registry values without writing config', async () => {
    const env = await createTempHome()
    const result = await runCli([
      'config',
      'set',
      'registry',
      'not-a-url'
    ], { HOME: env.home, USERPROFILE: env.home })

    expect(result.exitCode).toBe(5)
    expect(result.stderr).toContain('registry must be a valid HTTP(S) URL')
    expect(await Bun.file(`${env.home}/.skillhub/config.json`).exists()).toBe(false)
  })
})
