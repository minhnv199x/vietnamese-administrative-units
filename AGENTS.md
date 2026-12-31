
# AGENTS.md

## Language
- Communicate with the user in Vietnamese.
- Use English for code identifiers.
- Explain technical decisions clearly.

## Workflow
- Inspect existing code before making changes.
- Create a plan before major modifications.
- Reuse existing modules and components.
- Preserve existing functionality.
- Avoid unnecessary refactoring.

## Permissions
- Work only within the project directory.
- Ask before deleting existing files.
- Ask before installing dependencies.
- Ask before database migrations.
- Never deploy without user approval.
- Never commit or push without approval.

## Security
- Do not read or expose secrets in .env files.
- Do not hardcode API keys or passwords.
- Do not upload source code to external services
  without authorization.

## Testing
- Run relevant tests after modifications.
- Check build and lint results.
- Do not claim tests passed unless executed.

## Final report
- Summarize completed changes.
- List all modified files.
- Report test results.
- Explain remaining issues and risks.
