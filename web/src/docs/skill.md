---
name: skillhub-registry
description: Use this when you need to search, inspect, install, or publish agent skills against a SkillHub registry. Use the native `skillhub` CLI for registry operations.
---

# SkillHub Registry

Use this skill when you need to work with a SkillHub registry: search skills, inspect metadata, install a package, or publish a new version.

> Important: Use the native `skillhub` CLI for registry workflows. It understands SkillHub namespaces, install scopes, install directories, and agent profiles. Only fall back to raw HTTP when debugging the server itself.

## What SkillHub Is

SkillHub is an enterprise-oriented skill registry. It stores versioned skill packages, supports namespace-based skill management, and keeps `SKILL.md` compatibility with OpenSkills-style packages.

Key facts:

- Internal coordinates use `@{namespace}/{skill_slug}`.
- Native SkillHub CLI commands use `--namespace {namespace_slug}` for non-global namespaces.
- `latest` always means the latest published version, never draft or pending review.
- Public skills in `@global` can be downloaded anonymously.
- If no namespace is specified, it defaults to `@global`.
- Team namespace skills and non-public skills require authentication.

## Configure The CLI

Point `skillhub` at the SkillHub base URL:

```bash
export SKILLHUB_REGISTRY=https://skillhub.your-company.com
```

Alternatively, use the `--registry` parameter every time, for example:

```bash
npx @astron-team/skillhub@latest install my-skill --registry https://skillhub.your-company.com
```


If you need authenticated access, provide an API token:

```bash
skillhub login --registry https://skillhub.your-company.com --token sk_your_api_token_here
```

## Coordinate Rules - IMPORTANT

SkillHub uses namespace-aware coordinates:

| SkillHub coordinate | Native `skillhub` CLI |
|---|---|
| `@global/my-skill` | `my-skill` |
| `@team-name/my-skill` | `my-skill --namespace team-name` |

Rules:

- `skillhub` defaults to `@global` unless `--namespace` is provided.
- `latest` resolves to the latest published version only.

Examples:

```bash
npx @astron-team/skillhub@latest install my-skill
npx @astron-team/skillhub@latest install my-skill --version 1.2.0
npx @astron-team/skillhub@latest install my-skill --namespace team-name
```

## Common Workflows

### Search

```bash
npx @astron-team/skillhub@latest search email
```

Use an empty query when you want a broad listing:

```bash
npx @astron-team/skillhub@latest search ""
```

### Inspect A Skill

```bash
npx @astron-team/skillhub@latest search my-skill
```

Open the skill detail page in SkillHub when you need complete metadata, files, ratings, and install commands.

### Install

```bash
npx @astron-team/skillhub@latest install my-skill
npx @astron-team/skillhub@latest install my-skill --version 1.2.0
npx @astron-team/skillhub@latest install my-skill --namespace team-name --agent codex
```

### Publish

Prepare a skill package directory, then publish it:

```bash
npx @astron-team/skillhub@latest publish ./my-skill --namespace team-name
```

Publishing requires authentication and sufficient permissions in the target namespace.

## Authentication And Visibility

Download and search permissions depend on namespace and visibility:

- `@global` + `PUBLIC`: anonymous search, inspect, and download are allowed.
- Team namespace + `PUBLIC`: authentication required for download.
- `NAMESPACE_ONLY`: authenticated namespace members only.
- `PRIVATE`: owner or explicitly authorized users only.
- Publish, star, and other write operations always require authentication.

If a request fails with `403`, check:

- whether the skill belongs to a team namespace,
- whether the skill is `NAMESPACE_ONLY` or `PRIVATE`,
- whether your token is valid,
- whether you have namespace publish permissions.

## Skill Package Contract

SkillHub expects OpenSkills-style packages with `SKILL.md` as the entry point.

## Publishing Guidance

Just need to follow the OpenSkills-style standards.
