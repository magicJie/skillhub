import { describe, expect, it } from 'vitest'
import en from './locales/en.json'
import zh from './locales/zh.json'

describe('landing quick start locales', () => {
  it('uses localized agent setup prompts for chinese and english', () => {
    expect(zh.landing.quickStart.agent.command).toBe('阅读 https://www.example.com/registry/skill.md，并按照说明安装公司定制的 SkillHub 包、完成 SkillHub Skills Registry 配置')
    expect(en.landing.quickStart.agent.command).toBe('Read https://www.example.com/registry/skill.md and follow the instructions to install the company-customized SkillHub package and set up SkillHub Skills Registry')
  })

  it('provides command templates with url placeholder for dynamic rendering', () => {
    expect(zh.landing.quickStart.agent.commandTemplate).toBe('阅读 {{url}}，并按照说明安装公司定制的 SkillHub 包、完成 SkillHub Skills Registry 配置')
    expect(en.landing.quickStart.agent.commandTemplate).toBe('Read {{url}} and follow the instructions to install the company-customized SkillHub package and set up SkillHub Skills Registry')
  })

  it('uses SkillHub CLI install command for human users', () => {
    expect(zh.landing.quickStart.human.command).toBe('npm i -g @bestmes/skillhub --registry https://registry.npmjs.org')
    expect(zh.landing.quickStart.human.description).toBe('安装 SkillHub CLI 到本地，后续可运行 skillhub install 安装技能')
    expect(en.landing.quickStart.human.command).toBe('npm i -g @bestmes/skillhub --registry https://registry.npmjs.org')
    expect(en.landing.quickStart.human.description).toBe('Install the SkillHub CLI locally to run skillhub install for skills.')
  })
})
