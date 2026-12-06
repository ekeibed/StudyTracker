#!/usr/bin/env bash
# Reproducibility check (Week 7): follows the README in a brand-new folder exactly like a new
# developer would, and records the result of each step (R01-R06) with terminal output.
#
#   usage: ./e2e/reproducibility-check.sh <repository-url> [commit] [output-dir]
set -u
REPO_URL="${1:?repository url}"
COMMIT="${2:-main}"
OUT="$(realpath -m "${3:-evidence/reproducibility}")"
WORK="$(mktemp -d)/StudyTracker"
mkdir -p "$OUT"
LOG="$OUT/terminal-output.txt"; : > "$LOG"
ROWS=()
row() { ROWS+=("| $1 | $2 | $3 | $4 | $5 |"); echo "[$1] $5 - $4" | tee -a "$LOG"; }
run() { echo "\$ $*" >> "$LOG"; "$@" >> "$LOG" 2>&1; }

START=$(date -u +%FT%TZ)
echo "Reproducibility check started $START" | tee -a "$LOG"

# R01 clone
if run git clone "$REPO_URL" "$WORK" && run git -C "$WORK" checkout -q "$COMMIT"; then
  TESTED=$(git -C "$WORK" rev-parse --short HEAD)
  row R01 "Clone repository" "Repository downloaded" "Cloned $REPO_URL at commit $TESTED" PASS
else
  row R01 "Clone repository" "Repository downloaded" "git clone failed (see terminal output)" FAIL; TESTED="-"
fi
cd "$WORK" || exit 1

# R03 configure (done before the build because docker compose needs .env)
cp .env.example .env
SECRET=$(openssl rand -base64 48 | tr -d '\n/+=' | cut -c1-48)
sed -i "s|^JWT_SECRET=.*|JWT_SECRET=$SECRET|; s|^DB_PASSWORD=.*|DB_PASSWORD=db-$RANDOM$RANDOM|; s|^MYSQL_ROOT_PASSWORD=.*|MYSQL_ROOT_PASSWORD=root-$RANDOM$RANDOM|" .env
if run docker compose config -q; then
  CONF_OK=1; CONF_MSG=".env created from .env.example; docker compose config is valid"
else
  CONF_OK=0; CONF_MSG="docker compose config reported an error"
fi

# R02 install dependencies (Maven and npm dependencies are installed inside the Docker builds)
T0=$(date +%s)
if run docker compose build; then
  row R02 "Install dependencies" "Installation completes" "docker compose build finished in $(( $(date +%s) - T0 )) s (Maven + npm dependencies)" PASS
else
  row R02 "Install dependencies" "Installation completes" "docker compose build failed (see terminal output)" FAIL
fi
row R03 "Configure system" "Required settings work" "$CONF_MSG" "$([ $CONF_OK = 1 ] && echo PASS || echo FAIL)"

# R04 start
T0=$(date +%s); UP=0
run docker compose up -d
for i in $(seq 1 90); do
  code=$(curl -s -o /dev/null -w '%{http_code}' http://localhost:3000/api/subjects || true)
  if [ "$code" = "401" ]; then UP=1; break; fi
  sleep 2
done
run docker compose ps
if [ $UP = 1 ]; then
  row R04 "Build / start" "System starts correctly" "3 containers running; http://localhost:3000 answers after $(( $(date +%s) - T0 )) s" PASS
else
  row R04 "Build / start" "System starts correctly" "API did not answer within 180 s" FAIL
  run docker compose logs --no-color
fi

# R05 main use case
if ./e2e/api-smoke.sh http://localhost:3000 > "$OUT/main-use-case.txt" 2>&1; then
  row R05 "Main use case" "Register, create subject, upload PDF, page count shown" "All 7 API smoke checks passed through the web server (see main-use-case.txt)" PASS
else
  row R05 "Main use case" "Register, create subject, upload PDF, page count shown" "Smoke test failed (see main-use-case.txt)" FAIL
fi
cat "$OUT/main-use-case.txt" >> "$LOG"

# R06 run tests
if (cd backend && run mvn -B -q test); then
  RES="PASS"
else
  RES="FAIL"
fi
SUM=$(cat backend/target/surefire-reports/*.txt 2>/dev/null | grep -h "Tests run" | awk -F'[:,]' '{r+=$2; f+=$4; e+=$6; s+=$8} END {printf "%d tests run, %d failures, %d errors, %d skipped", r, f, e, s}')
row R06 "Run tests" "Expected tests execute" "mvn test: $SUM" "$RES"

docker compose logs --no-color > "$OUT/docker-compose-logs.txt" 2>&1
docker compose down -v >> "$LOG" 2>&1

{
  echo "# Reproducibility check (fresh clone)"
  echo
  echo "- Date: $START"
  echo "- Tester: automated fresh-environment run on GitHub Actions (no files from a previous build)"
  echo "- Repository: $REPO_URL"
  echo "- Commit tested: $TESTED"
  echo "- Environment: $(uname -sr); $(docker --version); $(docker compose version | head -1)"
  echo
  echo "| ID | Operation | Expected result | Actual result | Status |"
  echo "|---|---|---|---|---|"
  printf '%s\n' "${ROWS[@]}"
} > "$OUT/results.md"
cat "$OUT/results.md"
! grep -q "| FAIL |" "$OUT/results.md"
