import { stat, readFile } from 'node:fs/promises'
import { basename } from 'node:path'
import { ConfigStore } from '../stores/config-store'
import { CredentialsStore } from '../stores/credentials-store'
import { SkillHubClient } from '../clients/skillhub-client'
import { resolveRegistry, resolveToken } from '../services/registry-service'
import { CliError } from '../shared/errors'
import { EXIT } from '../shared/constants'
import { createZip, isZipFile } from '../platform/archive'

export interface PublishCommandOptions {
  namespace?: string
  visibility?: string
  registry?: string
  token?: string
  json?: boolean
  dryRun?: boolean
  force?: boolean
}

export async function publishCommand(path: string, options: PublishCommandOptions): Promise<string> {
  // Validate local path
  let pathStat: Awaited<ReturnType<typeof stat>>
  try {
    pathStat = await stat(path)
  } catch {
    throw new CliError(`path not found: ${path}`, EXIT.filesystem, { path })
  }

  const configStore = new ConfigStore()
  const credentialsStore = new CredentialsStore()
  const registry = resolveRegistry(options, process.env, await configStore.read())
  const token = resolveToken(options, process.env, await credentialsStore.getToken(registry))
  const visibility = options.visibility ?? 'public'

  if (!token) {
    throw new CliError('authentication required for publish', EXIT.auth, { next: 'run `skillhub login`' })
  }

  const client = new SkillHubClient(registry, token)

  // Resolve target namespace: an explicit --namespace always wins. Without it,
  // prefer the platform-configured default namespace, then the caller's first
  // membership, and finally fall back to "global" for compatibility with older
  // servers that do not expose /auth/namespaces.
  const explicitNamespace = options.namespace
  let namespace: string
  let inferredNamespace = false
  if (explicitNamespace) {
    namespace = explicitNamespace
  } else {
    namespace = await resolveDefaultNamespace(client)
    inferredNamespace = namespace !== 'global'
  }

  if (!options.json && inferredNamespace) {
    process.stderr.write(`No --namespace specified; publishing to "${namespace}".\n`)
  }

  // Create or read archive
  let archiveBlob: Blob
  let archiveName: string
  if (pathStat.isFile()) {
    if (await isZipFile(path)) {
      const buffer = await readFile(path)
      archiveBlob = new Blob([buffer], { type: 'application/zip' })
      archiveName = basename(path)
    } else {
      throw new CliError(`file must be a zip archive: ${path}`, EXIT.filesystem, { path })
    }
  } else if (pathStat.isDirectory()) {
    archiveBlob = await createZip(path)
    archiveName = `${basename(path)}.zip`
  } else {
    throw new CliError(`path must be a file or directory: ${path}`, EXIT.filesystem, { path })
  }

  if (options.dryRun) {
    const result = await client.validatePublish(namespace, archiveBlob, toServerVisibility(visibility), archiveName, options.force)

    if (options.json) {
      if (!result.valid) {
        process.stdout.write(JSON.stringify(result) + '\n')
        throw new CliError('validation failed', EXIT.validation)
      }
      return JSON.stringify(result)
    }

    const lines: string[] = []
    if (result.valid) {
      lines.push('Validation passed')
    } else {
      lines.push('Validation failed')
    }
    if (result.resolvedSlug) {
      lines.push(`  Slug: ${result.resolvedSlug}`)
    }
    if (result.resolvedVersion) {
      lines.push(`  Version: ${result.resolvedVersion}`)
    }
    if (result.errors.length > 0) {
      lines.push('Errors:')
      for (const error of result.errors) {
        lines.push(`  - ${error}`)
      }
    }
    if (result.warnings.length > 0) {
      lines.push('Warnings:')
      for (const warning of result.warnings) {
        lines.push(`  - ${warning}`)
      }
    }
    if (!result.valid) {
      process.stdout.write(lines.join('\n') + '\n')
      throw new CliError('validation failed', EXIT.validation)
    }
    return lines.join('\n')
  }

  const result = await client.publish(namespace, archiveBlob, toServerVisibility(visibility), archiveName, options.force)

  const detailUrl = `${registry}/space/${result.namespace}/${encodeURIComponent(result.slug)}`

  if (options.json) {
    return JSON.stringify({
      ok: true,
      namespace: result.namespace,
      slug: result.slug,
      version: result.version,
      visibility: result.visibility.toLowerCase(),
      detailUrl
    })
  }
  return `Published successfully: ${result.namespace}/${result.slug}@${result.version}\nDetail: ${detailUrl}`
}

/**
 * Resolve the namespace to publish to when the caller did not pass
 * --namespace. Queries the registry for the platform default namespace and
 * the caller's memberships. Returns "global" when the registry lacks the
 * /auth/namespaces endpoint (older servers return 403/404 for unknown API
 * routes) or when the caller has no memberships, preserving the previous
 * default behavior.
 */
async function resolveDefaultNamespace(client: SkillHubClient): Promise<string> {
  try {
    const info = await client.myNamespaces()
    if (info.defaultNamespace && info.namespaces.some(n => n.slug === info.defaultNamespace)) {
      return info.defaultNamespace
    }
    if (info.namespaces.length > 0) {
      return info.namespaces[0]!.slug
    }
    return 'global'
  } catch (err) {
    // Older servers without /auth/namespaces reject unknown API routes with
    // 403 (route policy) or 404. Fall back to "global" so the CLI stays
    // forward-compatible without breaking against legacy deployments.
    if (err instanceof CliError && (err.exitCode === EXIT.auth || err.message.includes('not found'))) {
      return 'global'
    }
    throw err
  }
}

/**
 * Convert kebab-case visibility to UPPER_SNAKE_CASE for server enum.
 */
function toServerVisibility(visibility: string): string {
  return visibility.toUpperCase().replace(/-/g, '_')
}
