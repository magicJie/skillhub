import { spawn } from 'node:child_process'
import { EXIT, CLI_PACKAGE_NAME } from '../shared/constants'
import { CliError } from '../shared/errors'

const DEFAULT_NPM_REGISTRY = 'https://registry.npmjs.org'

export interface NpmViewRunResult {
  success: boolean
  stdout: string
  stderr: string
  unavailable?: boolean
  timedOut?: boolean
}

export type NpmViewRunner = (
  command: readonly string[],
  timeoutMs: number
) => Promise<NpmViewRunResult>

function readEnv(env: NodeJS.ProcessEnv, name: string): string | undefined {
  const exactValue = env[name]?.trim()
  if (exactValue) {
    return exactValue
  }

  const lowerName = name.toLowerCase()
  for (const [key, value] of Object.entries(env)) {
    const normalizedValue = value?.trim()
    if (key.toLowerCase() === lowerName && normalizedValue) {
      return normalizedValue
    }
  }
  return undefined
}

function resolveRegistry(env: NodeJS.ProcessEnv): string {
  return readEnv(env, 'SKILLHUB_NPM_REGISTRY')
    ?? readEnv(env, 'npm_config_registry')
    ?? readEnv(env, 'NPM_CONFIG_REGISTRY')
    ?? DEFAULT_NPM_REGISTRY
}

function buildLatestUrl(registry: string, packageName: string): string {
  try {
    const base = registry.endsWith('/') ? registry : `${registry}/`
    return new URL(`${encodeURIComponent(packageName)}/latest`, base).toString()
  } catch {
    throw new CliError('invalid npm registry URL', EXIT.usage, {
      registry,
      next: 'check npm registry configuration and retry'
    })
  }
}

function sanitizeNpmOutput(output: string): string {
  return output
    .replace(/(https?:\/\/)[^\s/:@]+:[^\s/@]+@/gi, '$1***:***@')
    .replace(/((?:_authToken|_password|token)\s*[=:]\s*)\S+/gi, '$1***')
    .replace(/(authorization\s*:\s*(?:bearer|basic)\s+)\S+/gi, '$1***')
    .trim()
}

function parseNpmVersion(output: string): string {
  try {
    const parsed: unknown = JSON.parse(output)
    if (typeof parsed === 'string' && parsed.trim()) {
      return parsed.trim()
    }
  } catch {
    // Report one consistent error for malformed and unexpected npm output.
  }
  throw new CliError('npm registry response missing version', EXIT.network, {
    next: 'check npm registry configuration and retry'
  })
}

async function runNpmView(command: readonly string[], timeoutMs: number): Promise<NpmViewRunResult> {
  const [program, ...args] = command
  if (!program) {
    return { success: false, stdout: '', stderr: 'empty npm command', unavailable: true }
  }

  return await new Promise<NpmViewRunResult>((resolve) => {
    const proc = spawn(program, args, {
      stdio: ['ignore', 'pipe', 'pipe'],
      ...(process.platform === 'win32' && { shell: true })
    })
    const stdout: Buffer[] = []
    const stderr: Buffer[] = []
    let settled = false

    const finish = (result: NpmViewRunResult) => {
      if (settled) return
      settled = true
      clearTimeout(timer)
      resolve(result)
    }

    proc.stdout.on('data', (chunk: Buffer) => stdout.push(Buffer.from(chunk)))
    proc.stderr.on('data', (chunk: Buffer) => stderr.push(Buffer.from(chunk)))
    proc.on('error', (error: NodeJS.ErrnoException) => finish({
      success: false,
      stdout: Buffer.concat(stdout).toString('utf-8'),
      stderr: error.message,
      unavailable: error.code === 'ENOENT'
    }))
    proc.on('close', (code: number | null) => finish({
      success: code === 0,
      stdout: Buffer.concat(stdout).toString('utf-8'),
      stderr: Buffer.concat(stderr).toString('utf-8')
    }))

    const timer = setTimeout(() => {
      proc.kill()
      finish({
        success: false,
        stdout: Buffer.concat(stdout).toString('utf-8'),
        stderr: 'npm view timed out',
        timedOut: true
      })
    }, timeoutMs)
  })
}

export class NpmRegistryClient {
  constructor(
    private readonly fetchImpl: typeof fetch = fetch,
    private readonly timeoutMs = 10_000,
    private readonly env: NodeJS.ProcessEnv = process.env,
    private readonly npmViewRunner: NpmViewRunner = runNpmView
  ) {}

  async latestVersion(packageName = CLI_PACKAGE_NAME): Promise<string> {
    const command = ['npm', 'view', `${packageName}@latest`, 'version', '--json']
    const registryOverride = readEnv(this.env, 'SKILLHUB_NPM_REGISTRY')
    if (registryOverride) {
      command.push('--registry', registryOverride)
    }

    const result = await this.npmViewRunner(command, this.timeoutMs)
    if (result.success) {
      return parseNpmVersion(result.stdout)
    }
    if (!result.unavailable) {
      const cause = sanitizeNpmOutput(result.stderr) || 'npm view failed'
      throw new CliError(
        result.timedOut ? 'npm registry lookup timed out' : 'npm registry lookup failed',
        EXIT.network,
        {
          cause,
          next: 'check .npmrc registry, authentication, proxy configuration, and retry'
        }
      )
    }

    return await this.latestVersionViaHttp(packageName)
  }

  private async latestVersionViaHttp(packageName: string): Promise<string> {
    const registry = resolveRegistry(this.env)
    const url = buildLatestUrl(registry, packageName)
    const controller = new AbortController()
    const timer = setTimeout(() => controller.abort(), this.timeoutMs)
    try {
      let response: Response
      try {
        response = await this.fetchImpl(url, {
          signal: controller.signal
        })
      } catch (error) {
        const isTimeout = error instanceof Error && error.name === 'AbortError'
        throw new CliError('npm registry unreachable', EXIT.network, {
          registry,
          cause: error instanceof Error ? error.message : String(error),
          next: isTimeout
            ? 'check npm registry connectivity or proxy settings and retry'
            : 'check npm registry/proxy configuration and retry'
        })
      }
      if (!response.ok) {
        throw new CliError(`npm registry returned ${response.status}`, EXIT.network, { registry })
      }
      let body: unknown
      try {
        body = await response.json()
      } catch (error) {
        throw new CliError('npm registry response invalid', EXIT.network, {
          registry,
          cause: error instanceof Error ? error.message : String(error)
        })
      }
      if (typeof body !== 'object' || body === null || !('version' in body) || typeof body.version !== 'string') {
        throw new CliError('npm registry response missing version', EXIT.network, { registry })
      }
      return body.version
    } finally {
      clearTimeout(timer)
    }
  }
}
