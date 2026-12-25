#!/bin/sh
set -e

OWNER="Ankit05052006"
REPO="Sona"
BRANCH="main"
TOKEN="${GITHUB_TOKEN}"

if [ -z "$TOKEN" ]; then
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
  -H "Authorization: Bearer $TOKEN" \
  -H "Accept: application/vnd.github+json" \
  -H "X-GitHub-Api-Version: 2022-11-28" \
  -H "Content-Type: application/json" \
  -d "$BODY" \
  "https://api.github.com/repos/$OWNER/$REPO/branches/$BRANCH/protection"
