#!/usr/bin/env bash
# API smoke test: runs one complete request flow against a running backend and prints
# each request and response. Used as Week 4 prototype evidence.
#   usage: ./api-smoke.sh [base-url]      (default http://localhost:8080)
set -u
BASE="${1:-http://localhost:8080}"
DIR="$(cd "$(dirname "$0")" && pwd)"
EMAIL="demo.$(date +%s)@example.com"
EXAM=$(date -d "+10 days" +%F)
PAST=$(date -d "-1 day" +%F)
FAILED=0

show() { echo; echo "=== $1"; }
expect() { # expect <actual> <expected> <label>
  if [ "$1" = "$2" ]; then echo "RESULT: PASS ($3 = $1)"; else echo "RESULT: FAIL ($3 = $1, expected $2)"; FAILED=1; fi
}

show "P01 Register  POST /api/auth/register"
R=$(curl -s -w '\n%{http_code}' -X POST "$BASE/api/auth/register" -H 'Content-Type: application/json' \
  -d "{\"name\":\"Demo Student\",\"email\":\"$EMAIL\",\"password\":\"password123\"}")
CODE=$(echo "$R" | tail -1); BODY=$(echo "$R" | head -n -1)
TOKEN=$(echo "$BODY" | jq -r .token)
echo "$BODY" | jq '.token |= (.[0:16] + "... (shortened)")'
expect "$CODE" 201 "HTTP status"

show "P02 Create subject  POST /api/subjects  (exam $EXAM)"
R=$(curl -s -w '\n%{http_code}' -X POST "$BASE/api/subjects" -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d "{\"name\":\"Bioinformatics\",\"examDate\":\"$EXAM\"}")
CODE=$(echo "$R" | tail -1); BODY=$(echo "$R" | head -n -1); echo "$BODY" | jq .
SUBJECT=$(echo "$BODY" | jq -r .id)
expect "$CODE" 201 "HTTP status"

show "P03 Upload a 42-page PDF  POST /api/subjects/$SUBJECT/documents"
R=$(curl -s -w '\n%{http_code}' -X POST "$BASE/api/subjects/$SUBJECT/documents" -H "Authorization: Bearer $TOKEN" \
  -F "file=@$DIR/samples/lecture-42-pages.pdf;type=application/pdf")
CODE=$(echo "$R" | tail -1); BODY=$(echo "$R" | head -n -1); echo "$BODY" | jq .
expect "$(echo "$BODY" | jq -r .pageCount)" 42 "pageCount"

show "P04 Upload a Word file (invalid input)"
R=$(curl -s -w '\n%{http_code}' -X POST "$BASE/api/subjects/$SUBJECT/documents" -H "Authorization: Bearer $TOKEN" \
  -F "file=@$DIR/samples/not-a-pdf.docx")
CODE=$(echo "$R" | tail -1); BODY=$(echo "$R" | head -n -1); echo "$BODY" | jq .
expect "$CODE" 400 "HTTP status"

show "P05 Exam date in the past (invalid input)  POST /api/subjects"
R=$(curl -s -w '\n%{http_code}' -X POST "$BASE/api/subjects" -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d "{\"name\":\"Old exam\",\"examDate\":\"$PAST\"}")
CODE=$(echo "$R" | tail -1); BODY=$(echo "$R" | head -n -1); echo "$BODY" | jq .
expect "$CODE" 400 "HTTP status"

show "P06 Read the subject back  GET /api/subjects/$SUBJECT"
BODY=$(curl -s "$BASE/api/subjects/$SUBJECT" -H "Authorization: Bearer $TOKEN"); echo "$BODY" | jq .
expect "$(echo "$BODY" | jq -r '.totalPages // .goal.totalPages')" 42 "totalPages"

show "P07 No token  GET /api/subjects"
CODE=$(curl -s -o /dev/null -w '%{http_code}' "$BASE/api/subjects")
expect "$CODE" 401 "HTTP status"

echo
if [ $FAILED -eq 0 ]; then echo "ALL CHECKS PASSED"; else echo "SOME CHECKS FAILED"; fi
exit $FAILED
