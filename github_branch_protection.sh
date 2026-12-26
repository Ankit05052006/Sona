#!/bin/sh
# Manual GitHub setup helper for main branch protection on the Sona repo.
#
# This file documents the intended rule. It is not an automated setup.
# Run it only after you set GITHUB_TOKEN and confirm you have admin access.
#
# Repository: https://github.com/Ankit05052006/Sona
# Branch: main
#
# Intended protection:
# - Require a pull request before merging
# - No approval requirement right now, one-person repo
# - Dismiss stale pull request approvals when new commits are pushed
# - Block force pushes
# - Block branch deletion
# - Enforce the rule for administrators too
#
# If you want approvals later, set required_approving_review_count to 1 or more.

OWNER="Ankit05052006"
REPO="Sona"
BRANCH="main"
TOKEN="${GITHUB_TOKEN}"

if [ -z "${GITHUB_TOKEN}" ]; then
  echo "ERROR: set GITHUB_TOKEN"
  exit 1
fi

BODY='{
  "required_status_checks": null,
  "enforce_admins": true,
  "required_pull_request_reviews": {
    "dismiss_stale_reviews": true,
    "required_approving_review_count": 0,
    "require_last_push_approval": false
  },
  "restrictions": null,
  "allow_force_pushes": false,
  "allow_deletions": false,
  "required_linear_history": false,
  "required_conversation_resolution": false
}'

curl -s -o /tmp/github_branch_protection_response.json \
  -w "%{http_code}\n" \
  -X PUT \
  -H "Authorization: Bearer ${GITHUB_TOKEN}" \
  -H "Accept: application/vnd.github+json" \
  -H "X-GitHub-Api-Version: 2022-11-28" \
  -H "Content-Type: application/json" \
  -d "${BODY}" \
  "https://api.github.com/repos/${OWNER}/${REPO}/branches/${BRANCH}/protection"
