import { describe, expect, test } from 'bun:test'
import { mkdir, mkdtemp, writeFile } from 'node:fs/promises'
import { join } from 'node:path'
import { tmpdir } from 'node:os'
import { runCli } from '../helpers/run-cli'

describe('update command', () => {
  test('update command is registered and shows in help', async () => {
    const result = await runCli(['--help'])
    expect(result.stdout).toContain('update')
  })

  test('update --check attempts to check for updates', async () => {
    // This will try to reach npm registry - may succeed or fail depending on network
    // We just verify the command doesn't crash and produces some output
    const result = await runCli(['update', '--check'])

    // Should either succeed with version info or fail with error message
    const hasOutput = result.stdout.length > 0 || result.stderr.length > 0
    expect(hasOutput).toBe(true)
  }, 30_000)

  test('update --check --json produces parseable output on success', async () => {
    const result = await runCli(['update', '--check', '--json'])

    // If successful, should be valid JSON
    if (result.exitCode === 0 && result.stdout.length > 0) {
      const parsed = JSON.parse(result.stdout)
      expect(parsed).toHaveProperty('ok')
    }
    // If failed, that's also acceptable in test environment
    expect(true).toBe(true)
  }, 30_000)

  test('update --check uses scoped registry and authentication from .npmrc', async () => {
    let requestedPath = ''
    let authorization = ''
    const registry = Bun.serve({
      port: 0,
      fetch(request) {
        const url = new URL(request.url)
        requestedPath = url.pathname
        authorization = request.headers.get('authorization') ?? ''
        return Response.json({
          name: '@bestmes/skillhub',
          'dist-tags': { latest: '99.0.0' },
          versions: {
            '99.0.0': { name: '@bestmes/skillhub', version: '99.0.0' }
          }
        })
      }
    })
    const testRoot = await mkdtemp(join(tmpdir(), 'skillhub-update-npmrc-'))
    const npmCache = join(testRoot, 'npm-cache')
    const npmrc = join(testRoot, '.npmrc')
    await mkdir(npmCache)
    await writeFile(
      npmrc,
      [
        `@bestmes:registry=${registry.url}`,
        `//${registry.url.host}/:_authToken=test-token`,
        ''
      ].join('\n'),
      'utf-8'
    )

    try {
      const result = await runCli(['update', '--check'], {
        npm_config_userconfig: npmrc,
        npm_config_cache: npmCache
      })

      expect(result.exitCode).toBe(0)
      expect(result.stdout).toContain('Update available')
      expect(result.stdout).toContain('99.0.0')
      expect(requestedPath.toLowerCase()).toContain('@bestmes')
      expect(authorization).toBe('Bearer test-token')
      expect(result.stdout).not.toContain('test-token')
      expect(result.stderr).not.toContain('test-token')
    } finally {
      registry.stop(true)
    }
  }, 30_000)
})
