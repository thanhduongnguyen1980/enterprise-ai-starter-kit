#!/usr/bin/env bash
set -euo pipefail

PROJECT_NAME="${1:-}"
PROJECT_CODE="${2:-}"

if [[ -z "$PROJECT_NAME" || -z "$PROJECT_CODE" ]]; then
  echo "Usage: ./scripts/init-project.sh <ProjectName> <PROJECT_CODE>"
  echo "Example: ./scripts/init-project.sh "Treasury FX Engine" "TFX""
  exit 1
fi

PROJECT_CODE_LOWER="$(echo "$PROJECT_CODE" | tr '[:upper:]' '[:lower:]' | tr -cd 'a-z0-9')"

if [[ -f "project-profile.yaml" ]]; then
  sed -i.bak     -e "s/{{PROJECT_NAME}}/${PROJECT_NAME}/g"     -e "s/{{PROJECT_CODE}}/${PROJECT_CODE}/g"     -e "s/{{PROJECT_CODE_LOWER}}/${PROJECT_CODE_LOWER}/g"     project-profile.yaml
  rm -f project-profile.yaml.bak
  echo "[OK] Updated project-profile.yaml (base_package: com.enterprise.${PROJECT_CODE_LOWER})"
fi

if [[ ! -f ".agents/local-env.md" && -f ".agents/local-env.example.md" ]]; then
  cp .agents/local-env.example.md .agents/local-env.md
  echo "[OK] Created gitignored .agents/local-env.md (edit to match your workstation)"
fi

echo "[DONE] Project '${PROJECT_NAME}' (${PROJECT_CODE}) initialized."
