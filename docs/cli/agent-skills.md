---
title: Agent skills
description: Install the Wanaku agent skills that teach coding agents to use the Wanaku CLI, deploy with the operator, and build service catalogs.
---

# Agent Skills

Wanaku ships a set of [agent skills](https://github.com/wanaku-ai/wanaku-barn/tree/main/apps/wanaku-cli/src/main/resources/skills/) that teach coding agents how to use Wanaku.
Each skill is a self-contained guide written for coding agents, following the common
`SKILL.md` format: a directory with a `SKILL.md` file whose YAML frontmatter declares the
skill `name` and a `description` of when to use it.

## Available skills

| Skill | Description |
|-------|-------------|
| [`wanaku-mcp-basics`](https://github.com/wanaku-ai/wanaku-barn/blob/main/apps/wanaku-cli/src/main/resources/skills/wanaku-mcp-basics/SKILL.md) | Connecting agents to Wanaku, discovering tools, resources and prompts, forwarding external MCP servers, data stores and namespaces |
| [`wanaku-service-catalogs`](https://github.com/wanaku-ai/wanaku-barn/blob/main/apps/wanaku-cli/src/main/resources/skills/wanaku-service-catalogs/SKILL.md) | Creating, packaging and deploying service catalogs; instantiating service templates |
| [`wanaku-operator`](https://github.com/wanaku-ai/wanaku-barn/blob/main/apps/wanaku-cli/src/main/resources/skills/wanaku-operator/SKILL.md) | Installing the operator and running Wanaku on Kubernetes or OpenShift |

## Using the skills

### Claude Code

Install all bundled skills into your home directory to make them available everywhere:

```shell
wanaku skill install --claude
```

For a specific project, use `wanaku skill install --to .claude/skills`.
Claude Code discovers the `SKILL.md` files
automatically and loads them when their description matches the task.

To connect Claude Code to the local Wanaku MCP endpoint:

```shell
claude mcp add wanaku --transport http http://localhost:8081/default/mcp
```

### Codex and custom destinations

```shell
wanaku skill install --codex                 # ~/.codex/skills/
wanaku skill install --to /path/to/skills     # overrides --codex and --claude
```

Without `--to`, specify exactly one agent flag. Existing skill directories are not
overwritten; installation fails before copying if any bundled skill already exists.
To install the skills again, for example after upgrading the CLI, first remove the directories
that the error message lists.
Other skills in the destination are preserved. If copying fails or is interrupted with Ctrl+C,
the command removes the files and directories that it created, so you can run it again once the
cause is fixed.

### Documentation links in installed skills

The installed skills link to the documentation that matches the CLI that installed them:

| CLI version | Links point to |
|-------------|----------------|
| Stable release, such as `0.3.1` | The release tag, `wanaku-0.3.1` |
| Pre-release, such as `0.4.0-SNAPSHOT` or an early-access build | The `main` branch |

The links are absolute, so they resolve from any destination, including a custom `--to`
directory. Links between skills stay relative, because the skills are installed side by side.

### Other agents

Any coding agent that can read markdown instructions can use these skills directly: point the
agent at the `SKILL.md` file that matches the task, or paste its contents into the agent's
instructions. Each skill is self-contained and references the relevant pages under `docs/`
for further detail.

## Contributing a new skill

1. Create a directory under `apps/wanaku-cli/src/main/resources/skills/` named after the skill (lowercase, hyphen-separated).
2. Add a `SKILL.md` with YAML frontmatter declaring at least `name` and `description` (the
   description should state when the skill applies, so agents can select it).
3. Keep the body concise and actionable, and ground every command in the CLI or the
   documentation under `docs/`.
4. Add the skill files to `apps/wanaku-cli/src/main/resources/skills/index.txt` so the CLI
   can discover them from its packaged resources.
5. Add the new skill to the table above and link related skills from the body.

### Version-aware references

Write every link to a file in this repository, such as a documentation page or a CRD schema,
as an absolute GitHub URL on `main`:

```markdown
[Operator guide](https://github.com/wanaku-ai/wanaku-barn/blob/main/docs/operate/operator.md)
```

Nothing else is needed. `wanaku skill install` replaces `main` with the release tag when the
CLI is a stable release, and leaves it alone for a pre-release. It does this for the
`blob/main/`, `tree/main/` and `raw/main/` forms and for `raw.githubusercontent.com` URLs,
with or without `refs/heads/` before `main`, in the Markdown files of a skill; other files
are copied as they are.

Do not use paths relative to the repository, such as `../../docs/...`: they stop resolving
once the skill is installed. Link to another skill with a relative path, such as
`../wanaku-operator/SKILL.md`.

The tag name, `wanaku-<version>`, is set in `.github/workflows/release.yml`. If the tag
scheme changes there, update `SkillInstall` to match.
