import { ConfigStore } from '../stores/config-store'
import { EXIT } from '../shared/constants'
import { CliError } from '../shared/errors'

export interface ConfigSetCommandOptions {
  json?: boolean
}

function normalizeRegistry(value: string): string {
  let url: URL
  try {
    url = new URL(value)
  } catch {
    throw new CliError('registry must be a valid HTTP(S) URL', EXIT.usage)
  }

  if (url.protocol !== 'http:' && url.protocol !== 'https:') {
    throw new CliError('registry must be a valid HTTP(S) URL', EXIT.usage)
  }

  return value.replace(/\/+$/, '')
}

export async function configSetCommand(
  action: string,
  key: string,
  value: string,
  options: ConfigSetCommandOptions
): Promise<string> {
  if (action !== 'set') {
    throw new CliError(`unsupported config action: ${action}`, EXIT.usage, {
      next: 'supported actions: set'
    })
  }

  if (key !== 'registry') {
    throw new CliError(`unsupported config key: ${key}`, EXIT.usage, {
      next: 'supported keys: registry'
    })
  }

  const registry = normalizeRegistry(value)
  await new ConfigStore().setRegistry(registry)

  return options.json
    ? JSON.stringify({ ok: true, key, value: registry })
    : `Set registry to ${registry}`
}
