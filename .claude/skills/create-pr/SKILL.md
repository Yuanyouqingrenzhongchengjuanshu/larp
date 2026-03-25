---
name: create-pr
description: Create well-structured pull requests by analyzing git diffs, determining appropriate PR metadata, and using the GitHub CLI. Use when the user wants to create a pull request from current branch changes, compose a PR description, or streamline PR creation.
---
# Create PR

## Workflow
1. Confirm `gh` is installed and authenticated.
2. Inspect branch state, commits, and diff.
3. Check for unpushed commits and ask before pushing.
4. Classify the PR type, title, and breaking changes.
5. Draft a PR description with summary, changes, testing, and context.
6. Confirm the draft with the user.
7. Create the PR with `gh pr create`.

## Best Practices
- Keep the title concise and imperative.
- Explain why the change is needed.
- Group related changes together.
- Include testing steps and screenshots when relevant.
- Keep PRs focused on one concern.

## Error Handling
- No remote tracking: set upstream first.
- Authentication failed: run `gh auth login`.
- PR already exists: check `gh pr list`.
- Merge conflicts: resolve locally before creating the PR.

## References
- `references/pr-best-practices.md`
