import { EXIT } from './constants'
import { CliError } from './errors'

export interface ParsedSkillName {
  namespace: string
  slug: string
}

export function parseSkillName(skillName: string, defaultNamespace = 'global'): ParsedSkillName {
  const separatorIndex = skillName.indexOf('--')

  if (separatorIndex > 0 && separatorIndex !== skillName.length - 2) {
    return {
      namespace: skillName.slice(0, separatorIndex),
      slug: skillName.slice(separatorIndex + 2)
    }
  }

  if (separatorIndex >= 0) {
    return {
      namespace: defaultNamespace,
      slug: separatorIndex === 0 ? skillName.slice(2) : skillName.slice(0, -2)
    }
  }

  const slashIndex = skillName.indexOf('/')
  if (slashIndex >= 0) {
    if (
      slashIndex === 0 ||
      slashIndex === skillName.length - 1 ||
      slashIndex !== skillName.lastIndexOf('/')
    ) {
      throw new CliError(
        `invalid skill identifier "${skillName}": expected <namespace>/<slug>`,
        EXIT.usage,
        { next: 'use exactly one slash between a non-empty namespace and skill slug' }
      )
    }

    return {
      namespace: skillName.slice(0, slashIndex),
      slug: skillName.slice(slashIndex + 1)
    }
  }

  return {
    namespace: defaultNamespace,
    slug: skillName
  }
}
