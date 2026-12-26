# Branch rule for main

Main should only change through reviewed pushes.

- Open a pull request for every change to main.
- Do not push directly to main.
- Do not force-push to main.
- Do not delete main.

If you set up branch protection on GitHub, use these settings:

- Protect branch: main
- Require a pull request before merging
- Keep “Allow force pushes” off
- Keep “Allow deletions” off
- Turn on “Dismiss stale pull request approvals when new commits are pushed”
- If there is a second reviewer, also require approvals
- If you want the rule to apply to admins too, enable “Do not allow bypassing the above settings”

For a one-person repo, requiring approvals can block all work. In that case, keep “Require a pull request before merging” on, but leave approvals off. The change still goes through a pull request, and no second person is needed.

Source: GitHub docs, Managing a branch protection rule.
