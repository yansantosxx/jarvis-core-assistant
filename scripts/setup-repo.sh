#!/usr/bin/env bash
# =============================================================================
# Cria o repositorio privado "jarvis-core-assistant" no GitHub, inicializa o Git
# local, cria a arvore DDD e faz o primeiro push.
#
# Uso (dentro da pasta do projeto):
#   export GITHUB_TOKEN="seu_token_aqui"      # PAT classico com escopo "repo"
#   bash scripts/setup-repo.sh
#
# O token e lido SOMENTE da variavel de ambiente e nunca e gravado em arquivo
# nem na URL do remote.
# =============================================================================
set -euo pipefail

REPO_NAME="jarvis-core-assistant"
BASE_PKG="src/main/java/com/jarvis"

# Se GITHUB_TOKEN nao estiver definido, pede o token digitando (entrada oculta).
if [[ -z "${GITHUB_TOKEN:-}" ]]; then
  read -r -s -p "Cole seu GitHub Personal Access Token (nao aparece na tela): " GITHUB_TOKEN
  echo
fi
if [[ -z "${GITHUB_TOKEN}" ]]; then
  echo "ERRO: token vazio." >&2
  exit 1
fi

# --- 1. Descobre o usuario dono do token -------------------------------------
USER_JSON="$(curl -sS -H "Authorization: Bearer ${GITHUB_TOKEN}" \
  -H "Accept: application/vnd.github+json" https://api.github.com/user)"
GH_USER="$(printf '%s' "$USER_JSON" | sed -n 's/.*"login": *"\([^"]*\)".*/\1/p' | head -n1)"
if [[ -z "$GH_USER" ]]; then
  echo "ERRO: token invalido ou sem permissao. Resposta da API:" >&2
  echo "$USER_JSON" >&2
  exit 1
fi
echo "Usuario GitHub: ${GH_USER}"

# --- 2. Cria o repositorio remoto privado ------------------------------------
HTTP_CODE="$(curl -sS -o /tmp/jarvis_repo_response.json -w '%{http_code}' \
  -X POST https://api.github.com/user/repos \
  -H "Authorization: Bearer ${GITHUB_TOKEN}" \
  -H "Accept: application/vnd.github+json" \
  -H "Content-Type: application/json" \
  -d "{\"name\":\"${REPO_NAME}\",\"description\":\"Assistente Jarvis multi-agente (Java/Spring Boot/JavaFX)\",\"private\":true,\"auto_init\":false}")"

case "$HTTP_CODE" in
  201) echo "Repositorio ${GH_USER}/${REPO_NAME} criado (privado)." ;;
  422) echo "Repositorio ja existe; seguindo com o existente." ;;
  *)   echo "ERRO ao criar repositorio (HTTP ${HTTP_CODE}):" >&2
       cat /tmp/jarvis_repo_response.json >&2
       exit 1 ;;
esac
rm -f /tmp/jarvis_repo_response.json

# --- 3. Arvore de pastas DDD -------------------------------------------------
mkdir -p \
  "${BASE_PKG}/application/ui" \
  "${BASE_PKG}/application/dto" \
  "${BASE_PKG}/domain/general" \
  "${BASE_PKG}/domain/demanda" \
  "${BASE_PKG}/domain/agenda" \
  "${BASE_PKG}/domain/voice" \
  "${BASE_PKG}/domain/github" \
  "${BASE_PKG}/infrastructure/config" \
  "${BASE_PKG}/infrastructure/tool" \
  "${BASE_PKG}/infrastructure/github" \
  "${BASE_PKG}/infrastructure/voice/audio" \
  "${BASE_PKG}/infrastructure/voice/whisper" \
  "${BASE_PKG}/infrastructure/voice/elevenlabs" \
  "${BASE_PKG}/infrastructure/persistence/json/dto" \
  "${BASE_PKG}/infrastructure/persistence/memory" \
  src/main/resources/fxml \
  src/main/resources/css \
  src/test/java/com/jarvis \
  data scripts

# Mantem pastas vazias versionadas
find src -type d -empty -exec touch {}/.gitkeep \;

# --- 4. .gitignore -----------------------------------------------------------
cat > .gitignore <<'EOF'
target/
.idea/
*.iml
.vscode/
.DS_Store
*.log
*.class
*.env
.env*
application-local.yml
*.tmp
jarvis-recording-*.wav
EOF

# --- 5. Git local + remote ---------------------------------------------------
if [[ ! -d .git ]]; then
  git init -b main
fi

REMOTE_URL="https://github.com/${GH_USER}/${REPO_NAME}.git"
if git remote get-url origin >/dev/null 2>&1; then
  git remote set-url origin "$REMOTE_URL"
else
  git remote add origin "$REMOTE_URL"
fi

git add -A
if ! git diff --cached --quiet; then
  git commit -m "chore: estrutura inicial DDD do jarvis-core-assistant"
fi

# --- 6. Push autenticando via header (token nao fica no remote nem no .git) ---
AUTH_B64="$(printf 'x-access-token:%s' "$GITHUB_TOKEN" | base64 | tr -d '\n')"
git -c http.extraheader="Authorization: Basic ${AUTH_B64}" push -u origin main

echo
echo "Pronto: https://github.com/${GH_USER}/${REPO_NAME}"
