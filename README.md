# DevConnect Group A · Spring Boot Lab 01

## Local setup

Use JDK 17, the Maven wrapper, and PostgreSQL on `localhost:5433`. The default database is `devconnecta` and its login is `devconnect_a`.

Check for the role and database with the following commands.

```sh
sudo -u postgres psql -X -p 5433 -d postgres
```

```sql
SELECT EXISTS (SELECT FROM pg_roles WHERE rolname = 'devconnect_a') AS role_exists,
       EXISTS (SELECT FROM pg_database WHERE datname = 'devconnecta') AS database_exists;
```

If the role is missing, execute `CREATE ROLE devconnect_a LOGIN;` in that session and use the psql command `\password devconnect_a` to set its password interactively. If the database is missing, execute `CREATE DATABASE devconnecta OWNER devconnect_a;`. For an existing database, use its configured login and schema permissions.

In Bash, enter the password without echo and export it for the application.

```bash
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
export PATH="$JAVA_HOME/bin:$PATH"
read -r -s -p 'PostgreSQL password for devconnect_a > ' DEVCONNECT_DB_PASSWORD
printf '\n'
export DEVCONNECT_DB_PASSWORD
./mvnw spring-boot:run
```

The API listens on port 8080. Hibernate updates the lab tables at startup. Set `SPRING_DATASOURCE_URL` and `SPRING_DATASOURCE_USERNAME` if using a separate PostgreSQL verification database.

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

PUT replaces the full writable representation. Missing or null optional URLs become null. Missing or null collections become empty. PATCH keeps omitted fields, rejects any explicit null with `400`, and replaces each supplied collection. Use `[]` to clear a collection and PUT to clear a URL. IDs and timestamps are server-managed.

## Verification

Run `./mvnw clean package` in the same Bash environment. The integration tests use PostgreSQL and create and drop a uniquely named test schema. They cover both modules, JSON boundaries, HTTP statuses, replacements, partial updates, and stored rows.

The JDK 17 build and five integration tests passed on an isolated PostgreSQL 18 instance on port 15433. The direct HTTP checklist also passed. A second application process read the original DTOs, and SQL confirmed the developer, project, skill links, and membership survived the restart. Verification on the configured instance at port 5433 is pending database access.

For direct HTTP verification, first find a skill ID with `SELECT skill_id, name FROM skills;`. In an empty skill catalog, run `INSERT INTO skills (name, category) VALUES ('Java', 'Language') RETURNING skill_id;` using `psql -X -h localhost -p 5433 -U devconnect_a -d devconnecta`. With the app running and `curl` and `jq` installed, run the request checklist. It creates lab records and captures their response bodies.

```bash
snapshot=$(mktemp)
bash scripts/lab-http.sh write "$snapshot" ACTUAL_SKILL_ID Java
# Stop and restart the application, then run the next command in the same shell.
bash scripts/lab-http.sh read "$snapshot"
```
