# DevConnect Group A · Spring Boot Lab 01

## Local setup

Use JDK 17, the Maven wrapper, and PostgreSQL on `localhost:5433`. The default database is `devconnecta` and its login is `devconnect_a`.

Check whether the role and database exist:

```bash
sudo -u postgres psql -X -p 5433 -d postgres
```

```sql
SELECT EXISTS (SELECT FROM pg_roles WHERE rolname = 'devconnect_a') AS role_exists,
       EXISTS (SELECT FROM pg_database WHERE datname = 'devconnecta') AS database_exists;
```

If the role is missing, run `CREATE ROLE devconnect_a LOGIN;` and set its password interactively with `\password devconnect_a`. If the database is missing, run `CREATE DATABASE devconnecta OWNER devconnect_a;`. Exit `psql` with `\q`.

In Bash, set Java 17 and enter the database password without displaying it:

```bash
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
export PATH="$JAVA_HOME/bin:$PATH"
read -r -s -p 'PostgreSQL password for devconnect_a > ' DEVCONNECT_DB_PASSWORD
printf '\n'
export DEVCONNECT_DB_PASSWORD
./mvnw spring-boot:run
```

The API listens on port 8080. Hibernate updates the lab tables at startup. Set `SPRING_DATASOURCE_URL` and `SPRING_DATASOURCE_USERNAME` if using a different PostgreSQL database.

## Endpoints

| Method | Path | Successful response |
| --- | --- | --- |
| POST | `/api/v1/developers` | `201` developer |
| GET | `/api/v1/developers` | `200` array of developers |
| GET | `/api/v1/developers/{id}` | `200` developer |
| PUT | `/api/v1/developers/{id}` | `200` replaced developer |
| PATCH | `/api/v1/developers/{id}` | `200` updated developer |
| GET | `/api/v1/developers/search?skill=Java` | `200` matching developers |
| POST | `/api/v1/projects` | `201` project |
| GET | `/api/v1/projects` | `200` array of projects |
| GET | `/api/v1/projects/{id}` | `200` project |
| PUT | `/api/v1/projects/{id}` | `200` replaced project |
| PATCH | `/api/v1/projects/{id}` | `200` updated project |
| GET | `/api/v1/projects/search?skill=Java` | `200` matching projects |
| GET | `/api/v1/projects/developers/{id}` | `200` owned or enrolled projects |

Skill search matches the full skill name without regard to case and trims the query. List, search, and membership results return `[]` when empty. A missing resource or referenced ID returns `404`. Duplicate developer email, phone number, or project membership returns `409`. Invalid input, including unknown JSON fields, returns `400`.

## JSON fields

- Developer POST and PUT require `name`, `email`, `phoneNumber` in E.164 format, `bio`, and `yearsOfExperience`. Optional fields are `githubUrl`, `linkedInUrl`, and `skillIds`.
- Developer responses include `id`, `name`, `email`, `bio`, `yearsOfExperience`, `githubUrl`, `linkedinUrl`, `skills` as names, `activeProjectCount` as the number of owned projects, `createdAt`, and `updatedAt`.
- Project POST and PUT require `projectTitle`, `description`, and `ownerId`. Optional fields are `githubUrl`, `techStackIds`, and `members`. Each member has `developerId` and `role`, one of `OWNER`, `ADMIN`, `MENTOR`, or `CONTRIBUTOR`.
- Project responses include `id`, `projectTitle`, `description`, `ownerId`, `techStack` as skill names, `githubUrl`, `createdAt`, and `members` with `developerId`, `role`, and `joinedAt`. Membership changes preserve the join timestamp for retained members.

PUT replaces the full writable representation. Missing or null optional URLs become null. Missing or null collections become empty. PATCH keeps omitted fields unchanged, rejects any explicit null with `400`, and replaces each supplied collection. Use `[]` to clear a collection and PUT to clear a URL. IDs and timestamps are server-managed.

## Verification

Run `./mvnw -B -ntp clean package` after setting Java 17 and `DEVCONNECT_DB_PASSWORD` in the same Bash terminal. The integration tests use PostgreSQL and create and drop a uniquely named test schema. They cover both modules, JSON boundaries, HTTP statuses, replacements, partial updates, and stored rows.

Verification completed with JDK 17 and PostgreSQL 18.7:

- The build succeeded and all five integration tests passed against the configured database on `localhost:5433`.
- The direct HTTP checklist passed against the running application on port 8080, including successful operations and expected `400`, `404`, and `409` responses.
- After restarting the application, the checklist retrieved the saved Developer and Project responses and confirmed the project membership was unchanged.

The implementation was also tested earlier against an isolated PostgreSQL 18 instance on port 15433.

To repeat the direct HTTP check, find an existing skill ID:

```sql
SELECT skill_id, name FROM skills;
```

If the skill catalog is empty, add a test skill:

```sql
INSERT INTO skills (name, category)
VALUES ('Java', 'Language')
RETURNING skill_id, name;
```

Run these SQL statements using `psql -h localhost -p 5433 -U devconnect_a -d devconnecta -W`. With the application running and `curl` and `jq` installed, execute the checklist from the project directory. It creates lab records and saves their responses:

```bash
snapshot=$(mktemp)
bash scripts/lab-http.sh write "$snapshot" ACTUAL_SKILL_ID Java
```

Stop and restart the application. Then, **in the same terminal where you set `snapshot`**, run:

```bash
bash scripts/lab-http.sh read "$snapshot"
```

A successful restart check ends with `Developer, project, and membership match the saved snapshot.`