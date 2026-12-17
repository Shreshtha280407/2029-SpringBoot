#!/usr/bin/env bash
set -euo pipefail

api="${DEVCONNECT_API_URL:-http://127.0.0.1:8080}/api/v1"
mode="${1:?Use write or read}"
state="${2:?Supply the path for the restart snapshot}"
missing=9223372036854775807

request() {
    local method=$1 route=$2 expected=$3 result status
    shift 3
    result=$(curl --silent --show-error --max-time 10 --write-out '\n%{http_code}' \
        --request "$method" "$api/$route" "$@")
    status=${result##*$'\n'}
    response=${result%$'\n'*}
    printf '%s /%s → %s\n' "$method" "$route" "$status" >&2
    if [[ "$status" != "$expected" ]]; then
        printf 'Expected HTTP %s\n%s\n' "$expected" "$response" >&2
        return 1
    fi
}

write_json() {
    request "$1" "$2" "$3" --header 'Content-Type: application/json' --data "$4"
}

assert_json() {
    jq --exit-status "$@" <<<"$response" >/dev/null
}

if [[ "$mode" == read ]]; then
    developer=$(jq -c '.developer' "$state")
    project=$(jq -c '.project' "$state")
    dev_id=$(jq -r '.id' <<<"$developer")
    project_id=$(jq -r '.id' <<<"$project")
    member_id=$(jq -r '.members[0].developerId' <<<"$project")
    request GET "developers/$dev_id" 200
    assert_json --argjson expected "$developer" '. == $expected'
    request GET "projects/$project_id" 200
    assert_json --argjson expected "$project" '. == $expected'
    request GET "projects/developers/$member_id" 200
    assert_json --argjson expected "$project" 'any(.[]; . == $expected)'
    printf 'Developer, project, and membership match the saved snapshot.\n'
    exit
fi

[[ "$mode" == write ]] || { printf 'Use write or read.\n' >&2; exit 2; }
skill_id="${3:?Supply an existing skill ID}"
skill_name="${4:?Supply the corresponding skill name}"
skill_query=$(jq -rn --arg skill "${skill_name,,}" '$skill | @uri')
stamp=$(date +%s%N)
digits=${stamp: -10}
dev_body=$(jq -n --arg stamp "$stamp" --arg digits "$digits" --argjson skill "$skill_id" '
    {name:"Lab Owner", email:("lab-owner-" + $stamp + "@example.com"), phoneNumber:("+191" + $digits),
     bio:"Builds APIs", githubUrl:"https://example.com/lab", yearsOfExperience:2.5, skillIds:[$skill]}')
member_body=$(jq --arg stamp "$stamp" --arg digits "$digits" '
    . + {name:"Lab Member", email:("lab-member-" + $stamp + "@example.com"), phoneNumber:("+192" + $digits)}
    | del(.skillIds)' <<<"$dev_body")

write_json POST developers 201 "$dev_body"
dev_id=$(jq -r '.id' <<<"$response")
dev_created=$(jq -r '.createdAt' <<<"$response")
assert_json --arg skill "$skill_name" '.skills == [$skill] and .yearsOfExperience == 2.5 and (has("developerId") | not)'
write_json POST developers 201 "$member_body"
member_id=$(jq -r '.id' <<<"$response")
write_json POST developers 409 "$dev_body"
request GET "developers/$dev_id" 200
request GET developers 200
assert_json --argjson id "$dev_id" 'any(.[]; .id == $id)'
request GET "developers/search?skill=$skill_query" 200
assert_json --argjson id "$dev_id" '[.[] | select(.id == $id)] | length == 1'
request GET "developers/search?skill=missing-$stamp" 200
assert_json '. == []'
request GET "developers/$missing" 404
write_json PATCH "developers/$dev_id" 400 '{"githubUrl":null}'
write_json PATCH "developers/$dev_id" 200 '{"bio":"Builds PostgreSQL APIs"}'
assert_json '.bio == "Builds PostgreSQL APIs" and .githubUrl == "https://example.com/lab"'
write_json PUT "developers/$dev_id" 400 '{"bio":"Missing required fields"}'
write_json PUT "developers/$dev_id" 200 "$(jq 'del(.githubUrl)' <<<"$dev_body")"
assert_json --arg created "$dev_created" '.bio == "Builds APIs" and .githubUrl == null and .createdAt == $created'

project_body=$(jq -n --argjson owner "$dev_id" --argjson member "$member_id" --argjson skill "$skill_id" '
    {projectTitle:"Lab Project", description:"Initial description", ownerId:$owner, techStackIds:[$skill],
     githubUrl:"https://example.com/project",
     members:[{developerId:$owner, role:"OWNER"}, {developerId:$member, role:"CONTRIBUTOR"}]}')
write_json POST projects 201 "$project_body"
project_id=$(jq -r '.id' <<<"$response")
project_created=$(jq -r '.createdAt' <<<"$response")
assert_json --argjson owner "$dev_id" '.ownerId == $owner and (.members | length == 2) and (has("owner") | not)'
write_json POST projects 409 "$(jq '.members += [.members[0]]' <<<"$project_body")"
request GET "projects/$project_id" 200
request GET projects 200
assert_json --argjson id "$project_id" 'any(.[]; .id == $id)'
request GET "projects/search?skill=$skill_query" 200
assert_json --argjson id "$project_id" '[.[] | select(.id == $id)] | length == 1'
request GET "projects/search?skill=missing-$stamp" 200
assert_json '. == []'
for developer_id in "$dev_id" "$member_id"; do
    request GET "projects/developers/$developer_id" 200
    assert_json --argjson id "$project_id" '[.[] | select(.id == $id)] | length == 1'
done
request GET "projects/$missing" 404
request GET "projects/developers/$missing" 404
write_json PATCH "projects/$project_id" 400 '{"members":null}'
write_json PATCH "projects/$project_id" 404 "{\"ownerId\":$missing}"
write_json PATCH "projects/$project_id" 200 '{"description":"Patched description"}'
assert_json --arg skill "$skill_name" '.description == "Patched description" and .techStack == [$skill]'
write_json PUT "projects/$project_id" 400 '{"description":"Missing required fields"}'
write_json PUT "projects/$project_id" 200 "$(jq 'del(.githubUrl) | .members |= .[1:]' <<<"$project_body")"
assert_json --arg created "$project_created" '
    .description == "Initial description" and .githubUrl == null and .createdAt == $created and (.members | length == 1)'
project="$response"
request GET "developers/$dev_id" 200
assert_json '.activeProjectCount == 1'
jq -n --argjson developer "$response" --argjson project "$project" '{developer:$developer, project:$project}' > "$state"
printf 'Saved IDs and DTOs for the restart check in %s.\n' "$state"
