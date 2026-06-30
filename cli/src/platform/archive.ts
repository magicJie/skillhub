import { mkdir, readdir, readFile, writeFile } from 'node:fs/promises'
import { dirname, isAbsolute, join, relative, resolve } from 'node:path'
import { zipSync, unzipSync } from 'fflate'

interface IgnoreRule {
  basePath: string
  pattern: string
  negated: boolean
  directoryOnly: boolean
  anchored: boolean
}

/**
 * Extract a zip archive buffer into the target directory.
 * Pure JS implementation using fflate — no system commands needed.
 */
export async function extractZip(buffer: ArrayBuffer, targetDir: string): Promise<void> {
  await mkdir(targetDir, { recursive: true })
  const files = unzipSync(new Uint8Array(buffer))
  for (const [name, data] of Object.entries(files)) {
    const filePath = safeJoin(targetDir, name)
    if (name.endsWith('/')) {
      await mkdir(filePath, { recursive: true })
      continue
    }
    await mkdir(dirname(filePath), { recursive: true })
    await writeFile(filePath, data)
  }
}

/**
 * Create a zip archive from a directory.
 * Returns the archive as a Blob.
 * Pure JS implementation using fflate — no system commands needed.
 */
export async function createZip(dirPath: string): Promise<Blob> {
  const entries: Record<string, Uint8Array> = {}
  await collectFiles(dirPath, dirPath, entries, [])
  const zipped = zipSync(entries, { level: 6 })
  return new Blob([zipped.buffer as ArrayBuffer], { type: 'application/zip' })
}

async function collectFiles(basePath: string, currentPath: string, entries: Record<string, Uint8Array>, inheritedRules: IgnoreRule[]): Promise<void> {
  const rules = await readIgnoreRules(currentPath, inheritedRules)
  const items = await readdir(currentPath, { withFileTypes: true })
  for (const item of items) {
    if (item.name === '.git') {
      continue
    }
    const fullPath = join(currentPath, item.name)
    const relPath = relative(basePath, fullPath)
    if (isIgnored(fullPath, item.isDirectory(), rules)) {
      continue
    }
    if (item.isDirectory()) {
      entries[relPath + '/'] = new Uint8Array(0)
      await collectFiles(basePath, fullPath, entries, rules)
    } else if (item.isFile()) {
      entries[relPath] = new Uint8Array(await readFile(fullPath))
    }
  }
}

async function readIgnoreRules(currentPath: string, inheritedRules: IgnoreRule[]): Promise<IgnoreRule[]> {
  try {
    const content = await readFile(join(currentPath, '.gitignore'), 'utf-8')
    const localRules = content
      .split(/\r?\n/)
      .map(line => line.trim())
      .filter(line => line.length > 0 && !line.startsWith('#'))
      .map(line => toIgnoreRule(currentPath, line))
    return [...inheritedRules, ...localRules]
  } catch {
    return inheritedRules
  }
}

function toIgnoreRule(basePath: string, line: string): IgnoreRule {
  const negated = line.startsWith('!')
  let pattern = negated ? line.slice(1) : line
  const directoryOnly = pattern.endsWith('/')
  if (directoryOnly) pattern = pattern.slice(0, -1)
  const anchored = pattern.startsWith('/') || pattern.includes('/')
  if (pattern.startsWith('/')) pattern = pattern.slice(1)
  return { basePath, pattern, negated, directoryOnly, anchored }
}

function isIgnored(fullPath: string, isDirectory: boolean, rules: IgnoreRule[]): boolean {
  let ignored = false
  for (const rule of rules) {
    if (rule.directoryOnly && !isDirectory) continue
    if (!matchesRule(fullPath, rule)) continue
    ignored = !rule.negated
  }
  return ignored
}

function matchesRule(fullPath: string, rule: IgnoreRule): boolean {
  const rel = toPosixPath(relative(rule.basePath, fullPath))
  if (rel === '' || rel.startsWith('../')) return false
  const pattern = toPosixPath(rule.pattern)
  if (rule.anchored) {
    return matchesPattern(rel, pattern) || rel.startsWith(`${pattern}/`)
  }
  return rel.split('/').some((part, index, parts) => {
    const suffix = parts.slice(index).join('/')
    return matchesPattern(part, pattern) || suffix === pattern || suffix.startsWith(`${pattern}/`)
  })
}

function matchesPattern(value: string, pattern: string): boolean {
  if (pattern === value) return true
  const escaped = pattern.replace(/[.+^${}()|[\]\\]/g, '\\$&').replace(/\*/g, '[^/]*').replace(/\?/g, '[^/]')
  return new RegExp(`^${escaped}$`).test(value)
}

function toPosixPath(path: string): string {
  return path.replace(/\\/g, '/')
}

/**
 * Detect whether a path is a zip file by checking magic bytes.
 */
export async function isZipFile(filePath: string): Promise<boolean> {
  try {
    const buf = new Uint8Array(await readFile(filePath))
    return buf.length >= 4 && buf[0] === 0x50 && buf[1] === 0x4B && buf[2] === 0x03 && buf[3] === 0x04
  } catch {
    return false
  }
}

function safeJoin(targetDir: string, entryName: string): string {
  if (isAbsolute(entryName)) {
    throw new Error(`unsafe zip entry path: ${entryName}`)
  }

  const root = resolve(targetDir)
  const target = resolve(root, entryName)
  const rel = relative(root, target)
  if (rel === '' || rel.startsWith('..') || isAbsolute(rel)) {
    throw new Error(`unsafe zip entry path: ${entryName}`)
  }
  return target
}
