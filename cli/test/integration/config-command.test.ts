import { describe, expect, test } from 'bun:test'
import { createTempHome } from '../helpers/temp-env'
import { runCli } from '../helpers/run-cli'

describe('config command', () => {
  test('sets the default registry used by later commands', async () => {
    const env = await createTempHome()
    const processEnv = { HOME: env.home, USERPROFILE: env.home }

    const result = await runCli([
      'config',
      'set',
      'registry',
      'https://skillhub.example.com/'
    ], processEnv)

    expect(result.exitCode).toBe(0)
    expect(result.stdout).toBe('Set registry to https://skillhub.example.com')
    expect(await Bun.file(`${env.home}/.skillhub/config.json`).json()).toMatchObject({
      registry: 'https://skillhub.example.com'
    })

    const search = await runCli(['search', 'pdf'], processEnv)
    expect(search.exitCode).toBe(3)
    expect(search.stderr).toContain('Context: registry https://skillhub.example.com')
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
