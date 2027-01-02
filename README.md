# TalentLens

An AI-powered recruitment platform. Recruiters post jobs, candidates submit resumes, and a language model turns each resume into structured data that the rest of the system can search, rank and reason about.

Built with Java 21, Spring Boot 3, Spring AI, PostgreSQL (pgvector) and Docker.

![CI](https://github.com/iamkarankansal/talentlens/actions/workflows/ci.yml/badge.svg)

## What works today

- Jobs API: create, list, read, update, delete
- Soft delete for jobs: a deleted job drops out of lists and reads but keeps its applications, and can be restored
- Job lifecycle: drafts are published, open jobs closed and closed jobs reopened, with any other move rejected
- Optional application deadline (`closesAt`) on jobs, after which applications are refused
- Paginated, sortable job and candidate lists
- Job filters by status and location, and candidate search by name or email
- Candidate filters by parsed skill and minimum years of experience
- Candidate tags: free-form labels such as `relocating` or `strong communicator`, stored trimmed and lower-cased, up to 20 per candidate and returned with the candidate, and a candidate list filter that keeps candidates carrying every given tag
- Candidates API: create, list, read, update, delete, with case-insensitive unique emails
- Candidate source: where a candidate came from (`REFERRAL`, `JOB_BOARD`, `CAREERS_SITE`, `AGENCY` or `OTHER`), optional, recorded on create or update, returned with the candidate and filterable on the candidate list
- Resume keyword search: `resumeQuery` on the candidate list finds candidates whose resume text contains every given word
- CSV export of the candidate list at `GET /api/v1/candidates/export`, honouring the same search, filters and sort as the list, up to 5,000 rows, with skills and tags joined by `; ` and spreadsheet formulas neutralised
- Duplicate check at `GET /api/v1/candidates/duplicates`: existing candidates with the same email (ignoring case) or the same phone digits (ignoring spaces, brackets, dots, dashes and `+`), oldest first, so recruiters can look before adding someone
- Candidate input checks: names, emails and phone numbers are trimmed, emails lower-cased, phone numbers must have 7 to 15 digits with common separators, and names and emails are length-limited
- Applications: a candidate applies to an open job once, and the application starts in the `APPLIED` stage of the hiring pipeline
- Application status changes that follow the pipeline, and paginated application lists per job (filterable by status) and per candidate
- Application status history: every stage an application enters is recorded with its time
- Stage-change notifications: once a stage change is committed, every `NotificationSender` bean is handed the application, candidate, job and the old and new stage; the default sender only logs it, a failing sender is logged and never undoes the change, and refused changes notify nobody
- Stage-change message templates: the subject and body of stage-change messages come from configuration (`NOTIFICATION_SUBJECT_TEMPLATE`, `NOTIFICATION_BODY_TEMPLATE`, and per-stage bodies under `talentlens.notifications.templates.stages[STAGE]`) with `{candidateName}`, `{candidateEmail}`, `{jobTitle}`, `{jobId}`, `{applicationId}`, `{fromStage}` and `{toStage}` placeholders; blank values fall back to a built-in default
- Stage-change webhook: set `NOTIFICATION_WEBHOOK_URL` and every committed stage change is POSTed there as JSON (`event`, application, candidate and job ids and names, `fromStage`, `toStage`, `changedAt`, and the rendered `subject` and `body`) with an `X-TalentLens-Event: application.stage_changed` header; off by default, and a failing or non-2xx webhook is logged without undoing the change
- Recruiter notes on applications, listed oldest first
- Interview scheduling: interviews for an open application with a start time, duration, interviewer and mode (`VIDEO`, `PHONE`, `ONSITE`), listed earliest first; an interview that overlaps another for the same interviewer is refused; interviews can be rescheduled or cancelled, and cancelled ones stay listed; once an interview has started the interviewer can record a 1-5 rating, a hire recommendation and comments; upcoming interviews across all applications can be listed by interviewer and date range
- Pipeline summary: how many of a job's applications sit in each stage
- Stage durations: the average time a job's applications spent in each stage, from their status history
- Application trend: how many applications a job received on each of the last 30 days (or any window up to a year)
- Conversion rates: the share of a job's applications that reached each stage of the pipeline
- Stale applications: open applications that have sat in the same stage for 14 days or more (or any other number of days), oldest first
- Recruiter dashboard: jobs by status, the number of candidates and applications in each stage across all active jobs
- Resume upload as PDF, with the text extracted and stored on the candidate
- Resume parsing: the model extracts headline, experience, skills and education as JSON; resumes too short to parse are refused, overlong ones cut before the model call, and implausible experience dropped
- Parsed headline, years of experience and skills are stored on the candidate and returned with it
- Embeddings of jobs and candidate profiles, computed by the embedding model and stored in pgvector, one at a time or every candidate or open job still missing one in a single batch call
- Semantic candidate ranking for a job, by cosine similarity of the stored embeddings, optionally cut off at a minimum score
- CSV export of a job's ranked candidates, ready to open in a spreadsheet
- Match explanations: the model summarises why a candidate fits a job, listing strengths and missing requirements
- Job description review: the model points out unclear wording, missing information and exclusionary language in a job description before it is published
- Skill-gap reports: the job's required skills, extracted by the model, compared with the candidate's parsed skills and experience
- Recruiter assistant chat: questions about the candidate pool answered by the chat model from the most relevant candidate profiles, retrieved by embedding similarity, with those candidates listed as sources, and still listed with a notice when the chat model is down
- Interview question generator: the model writes questions tailored to a candidate and a job, each with the requirement or claim it probes and why it is worth asking
- Shortlisting agent: the model calls tools to rank candidates for a job and read their profiles, then picks a shortlist with a reason for each; picks that are not real candidates are dropped
- Email drafting agent: the model calls tools to read an application and the candidate's profile, then drafts a rejection or next-round email for the recruiter to review; nothing is sent
- Prompt templates in configuration: the system prompt of every model-backed feature (resume parsing, skill extraction, match explanations, interview questions, assistant chat, shortlisting, email drafting and job description reviews) can be replaced through `AI_PROMPT_*` settings or `talentlens.ai.prompts.*`; blank values keep the built-in wording, and prompts with curly braces are refused at startup
- Caching of job lookups, candidate rankings, match explanations and per-job required skills, in Redis or in memory, cleared when a job, candidate or embedding changes
- User accounts: registration with case-insensitive unique emails and BCrypt-hashed passwords
- JWT login: email and password exchanged for a signed, expiring access token, and the current user read back from it
- Password change for the signed-in user, checked against the current password
- Login throttling: an email is locked out for a while after repeated failed logins, answered with `429` and `Retry-After`
- Roles: every account is an `ADMIN`, `RECRUITER` or `CANDIDATE`; new accounts are candidates and admins assign roles
- Rate limiting on AI endpoints per client, answered with `429` and `Retry-After`
- Configurable retries with exponential backoff and connect and read timeouts for calls to the model provider
- Optional access control: with `AUTH_ENFORCED=true`, write and AI endpoints need a `RECRUITER` or `ADMIN` token
- Audit log of job changes, application stage changes, recruiter notes, scheduled, rescheduled and cancelled interviews, interview feedback and application deletions, with the acting user, readable by admins
- OpenAPI 3 description of the API with a Swagger UI to try it out
- Correlation IDs: a well-formed `X-Request-Id` is kept (or a UUID generated), echoed in every response and written to every log line for that request
- Structured JSON logging: `LOG_FORMAT=json` (Elastic Common Schema) or `logstash` writes one JSON object per log line, request id included
- Metrics at `/actuator/metrics` and in Prometheus format at `/actuator/prometheus`, with a timer around every model call tagged by operation and outcome
- Liveness and readiness probes at `/actuator/health/liveness` and `/actuator/health/readiness`; readiness also checks the database
- Build version reported by `/actuator/info` and the OpenAPI document
- Versioned database schema managed by Flyway migrations
- Optional demo data: `SEED_DEMO_DATA=true` loads three sample jobs and four candidates (with skills already parsed) into a database that has no jobs or candidates yet
- Hardened container: the image runs as a non-root user with the heap sized from the container's memory limit, and Docker Compose health-checks the application through its readiness probe
- Consistent JSON error responses, including per-field validation errors, malformed request bodies, missing upload fields and unsupported HTTP methods
- Tests that run on in-memory H2 with the model mocked, so no API key is needed, plus plain unit tests for the skill-gap and matching services with their collaborators mocked
- Integration tests against a real PostgreSQL with pgvector, started by Testcontainers, covering the PostgreSQL-only migrations, vector storage and ranking

See [ROADMAP.md](ROADMAP.md) for what is coming next.

## Release notes

### 1.1.0 (November 2026)

Small improvements across the v1.0 product. Everything new is off or backwards compatible by default, so a 1.0.0 deployment upgrades by replacing the image; Flyway applies the new migrations on startup.

- **Jobs and applications:** job lifecycle (`DRAFT`, `OPEN`, `CLOSED`) through `PUT /api/v1/jobs/{id}/status`; optional application deadline (`closesAt`); application status history; recruiter notes on applications; per-job pipeline summary; candidate filters by skill and minimum experience; soft delete and restore for jobs; stricter candidate input checks (phone format, trimmed lower-case emails, length limits).
- **Security:** optional access control with `AUTH_ENFORCED=true`; password change for the signed-in user; login throttling with `429` and `Retry-After`; an admin-readable audit log of job and application stage changes.
- **AI reliability:** per-client rate limiting on AI endpoints; configurable model retries and timeouts; cached required-skill extraction per job; resume parsing guards for too-short, overlong and implausible input; batch embedding of every candidate still missing one; recruiter chat that falls back to the retrieved candidates when the chat model fails.
- **Observability:** `X-Request-Id` correlation IDs in responses and log lines; structured JSON logging with `LOG_FORMAT`; Actuator metrics and a Prometheus endpoint with timers around model calls; liveness and readiness probes.
- **Quality and operations:** unit tests for the skill-gap and matching services; a non-root, container-aware Docker image with a Compose healthcheck; optional demo data with `SEED_DEMO_DATA=true`.

New settings in this release: `AUTH_ENFORCED`, `LOGIN_MAX_ATTEMPTS`, `LOGIN_LOCKOUT`, `AI_RATE_LIMIT_REQUESTS`, `AI_RATE_LIMIT_WINDOW`, `AI_RETRY_*`, `AI_CONNECT_TIMEOUT`, `AI_READ_TIMEOUT`, `ACTUATOR_ENDPOINTS`, `LOG_FORMAT` and `SEED_DEMO_DATA` (see [Configuration](#configuration)).

### 1.0.0 (31 October 2026)

First release: jobs, candidates and applications APIs; resume upload and model-backed parsing; pgvector embeddings and semantic ranking; match explanations, skill-gap reports, the recruiter assistant, interview questions, and the shortlisting and email agents; caching; user accounts, JWT login and roles; Flyway migrations; OpenAPI docs; Docker Compose and CI.

## Run it

You need Docker and an OpenAI API key.

```bash
cp .env.example .env      # then put your key in .env
docker compose up --build
```

The API is served at `http://localhost:8080`. The `.env` file is git-ignored; never commit it.

The application container runs as the unprivileged `talentlens` user. `JAVA_TOOL_OPTIONS` defaults to `-XX:MaxRAMPercentage=75.0 -XX:InitialRAMPercentage=50.0 -XX:+ExitOnOutOfMemoryError`, so the heap follows the container's memory limit and an out-of-memory error stops the process instead of leaving it half alive; set `JAVA_TOOL_OPTIONS` to override it. Compose marks the `app` service healthy once `/actuator/health/readiness` answers `200` (allowing 60 seconds for startup) and restarts it if it stops. `docker compose ps` shows the health status. CI builds the image on every push and checks that it does not run as root.

To try the API without entering data first, add `SEED_DEMO_DATA=true` to `.env`. On startup, if the database holds no jobs and no candidates, the application inserts three sample jobs (two open, one draft) and four candidates whose skills and experience are already filled in, so listing, filtering by skill or experience and applying work straight away; AI features such as ranking still call the model (run `POST /api/v1/jobs/embeddings` and `POST /api/v1/candidates/embeddings` once before ranking). A database that already has data is never touched, so leaving the flag on is safe.

To run only the tests (no key, no database needed):

```bash
mvn test
```

The suite runs on in-memory H2. When Docker is available, `PostgresIntegrationTests` also starts a throwaway `pgvector/pgvector:pg16` container with Testcontainers and runs migrations, embedding storage, ranking and search against it; without Docker those tests are skipped. CI runs them on every push. `SkillGapServiceTests` and `MatchingServiceTests` exercise the comparison and ranking logic without a Spring context, so `mvn test -Dtest='*ServiceTests'` gives quick feedback while changing them.

## Architecture

TalentLens is a single Spring Boot application with one package per feature. Each feature follows the same shape: a REST controller that validates request records, a service that holds the rules, and Spring Data repositories over PostgreSQL. Errors from every layer become JSON through one `GlobalExceptionHandler`.

```
            HTTP clients (curl, Swagger UI, a recruiter front end)
                                   │
       ┌───────────────────────────┴───────────────────────────┐
       │ Controllers: jobs, candidates, applications,           │
       │ matching, assistant, users, auth                       │
       ├────────────────────────────────────────────────────────┤
       │ Services: pipeline rules, ranking, skill gaps,         │──── Cache (Redis or in memory)
       │ RAG chat, shortlist and email agents, JWT              │
       ├──────────────────────────┬─────────────────────────────┤
       │ JPA repositories,        │ AI ports (ResumeParser,     │
       │ EmbeddingStore           │ MatchExplainer, agents ...) │
       └────────────┬─────────────┴──────────────┬──────────────┘
                    │                            │ Spring AI ChatClient / EmbeddingModel
        PostgreSQL + pgvector                OpenAI chat and embedding models
        (schema by Flyway)
```

- **Data.** Jobs, candidates, applications and user accounts are JPA entities. Flyway owns the schema; the pgvector tables are a PostgreSQL-only migration, with an H2 equivalent so the test suite runs in memory.
- **AI behind interfaces.** Every model call sits behind a small interface in `ai/` or `assistant/` (`ResumeParser`, `MatchExplainer`, `SkillExtractor`, `ShortlistAgent`, ...) with an `Llm*` implementation that uses Spring AI. Model output is requested as JSON, mapped to records and checked before it is stored or returned; a model failure becomes `503`. Tests replace these beans with mocks, so they never need an API key.
- **Matching.** The embedding model turns a job or a candidate profile into a vector stored in pgvector. Ranking, CSV export and the assistant's retrieval compare stored vectors by cosine similarity and never call the model.
- **Agents.** The shortlist and email agents give the chat model tools (`@Tool` methods over the services) to look up rankings, profiles and applications. Their answers are checked against the database: unknown candidates are dropped and email recipients always come from the candidate record.
- **Security.** Passwords are BCrypt hashes, logins return HS256 JWTs, and role changes are checked against the database on every request.
- **Notifications.** A stage change publishes a `StageChangeEvent`; after the transaction commits, `StageChangeNotifier` passes it to every `NotificationSender` bean. Adding a channel means adding a sender bean; `WebhookNotificationSender` is one, created only when `NOTIFICATION_WEBHOOK_URL` is set. `StageChangeMessageRenderer` turns an event into a subject and body from the configured templates, for senders that need words rather than fields.
- **Caching.** Job lookups, rankings, match explanations and each job's extracted required skills are cached and evicted whenever the data behind them changes.

## End-to-end walkthrough

With `docker compose up --build` running, this takes one job and one candidate from posting to a drafted email. The ids assume an empty database.

```bash
# 1. Post an open job
curl -X POST localhost:8080/api/v1/jobs -H 'Content-Type: application/json' \
  -d '{"title":"Backend Engineer","description":"Java 21, Spring Boot, PostgreSQL and Kafka. Owns services end to end.","location":"Bengaluru","minExperienceYears":4,"status":"OPEN"}'

# 2. Add a candidate and upload their resume
curl -X POST localhost:8080/api/v1/candidates -H 'Content-Type: application/json' \
  -d '{"fullName":"Asha Verma","email":"asha@example.com","source":"REFERRAL"}'
curl -X POST localhost:8080/api/v1/candidates/1/resume -F file=@resume.pdf

# 3. Parse the resume into headline, experience and skills
curl -X POST localhost:8080/api/v1/candidates/1/resume/parse

# 4. Embed the job and the candidate, then rank candidates for the job
curl -X POST localhost:8080/api/v1/jobs/1/embedding
curl -X POST localhost:8080/api/v1/candidates/1/embedding
curl localhost:8080/api/v1/jobs/1/matches

# 5. Understand the match
curl localhost:8080/api/v1/jobs/1/matches/1/explanation
curl localhost:8080/api/v1/jobs/1/matches/1/skill-gap

# 6. Ask the assistant, prepare the interview and get a shortlist
curl -X POST localhost:8080/api/v1/assistant/chat -H 'Content-Type: application/json' \
  -d '{"question":"Who has worked with Kafka?"}'
curl -X POST localhost:8080/api/v1/assistant/interview-questions -H 'Content-Type: application/json' \
  -d '{"jobId":1,"candidateId":1}'
curl -X POST localhost:8080/api/v1/assistant/shortlist -H 'Content-Type: application/json' \
  -d '{"jobId":1}'

# 7. Move the candidate through the pipeline and draft the next email
curl -X POST localhost:8080/api/v1/applications -H 'Content-Type: application/json' \
  -d '{"candidateId":1,"jobId":1}'
curl -X PUT localhost:8080/api/v1/applications/1/status -H 'Content-Type: application/json' \
  -d '{"status":"SCREENING"}'
curl -X POST localhost:8080/api/v1/assistant/emails -H 'Content-Type: application/json' \
  -d '{"applicationId":1,"type":"NEXT_ROUND"}'

# 8. Export the ranking for the hiring team
curl -OJ localhost:8080/api/v1/jobs/1/matches/export
```

Steps 3, 4 (embedding), 5, 6 and 7 (email) call OpenAI; everything else works without a key. `curl localhost:8080/actuator/info` shows the running version.

## API

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/v1/jobs` | Create a job |
| `GET` | `/api/v1/jobs` | List jobs (paginated; filter with `status`, `location`) |
| `GET` `PUT` `DELETE` | `/api/v1/jobs/{id}` | Read, update or (soft) delete a job |
| `POST` | `/api/v1/jobs/{id}/restore` | Restore a deleted job with its applications |
| `PUT` | `/api/v1/jobs/{id}/status` | Move a job through its lifecycle (`status`) |
| `POST` | `/api/v1/candidates` | Create a candidate |
| `GET` | `/api/v1/candidates` | List candidates (paginated; search with `q`, filter with `skill`, `tag`, `minExperience`, `source`, `resumeQuery`) |
| `GET` | `/api/v1/candidates/export` | Download the candidate list as CSV (same `q`, filters and `sort` as the list; staff only when `AUTH_ENFORCED=true`) |
| `GET` | `/api/v1/candidates/duplicates` | Find candidates with the same `email` or `phone` digits (at least one required; staff only when `AUTH_ENFORCED=true`) |
| `GET` `PUT` `DELETE` | `/api/v1/candidates/{id}` | Read, update or delete a candidate |
| `POST` `GET` | `/api/v1/candidates/{id}/tags` | Add a tag (`tag`) to a candidate or list its tags |
| `DELETE` | `/api/v1/candidates/{id}/tags/{tag}` | Remove a tag from a candidate |
| `POST` | `/api/v1/candidates/{id}/resume` | Upload a PDF resume (multipart field `file`) and store its text |
| `POST` | `/api/v1/candidates/{id}/resume/parse` | Extract a structured profile from the candidate's resume and store it on the candidate |
| `POST` | `/api/v1/applications` | Apply a candidate to a job (`candidateId`, `jobId`) |
| `GET` | `/api/v1/applications/stale` | List open applications with no stage change for `days` days (default 14), oldest first |
| `GET` `DELETE` | `/api/v1/applications/{id}` | Read or delete an application |
| `PUT` | `/api/v1/applications/{id}/status` | Move an application to another stage (`status`) |
| `GET` | `/api/v1/applications/{id}/history` | List the application's stage changes, oldest first |
| `POST` `GET` | `/api/v1/applications/{id}/notes` | Add a recruiter note (`body`, optional `author`) or list the notes, oldest first |
| `POST` `GET` | `/api/v1/applications/{id}/interviews` | Schedule an interview (`startsAt`, `durationMinutes`, `interviewer`, `mode`) or list the application's interviews, earliest first |
| `GET` | `/api/v1/interviews` | Scheduled interviews across all applications, earliest first, filtered by `interviewer`, `from` and `to` (default: the next 30 days) |
| `POST` | `/api/v1/interviews/{id}/reschedule` | Move a scheduled interview to a new `startsAt`, optionally with a new `durationMinutes` |
| `POST` | `/api/v1/interviews/{id}/cancel` | Cancel a scheduled interview; it stays listed as `CANCELLED` |
| `PUT` | `/api/v1/interviews/{id}/feedback` | Record or replace feedback on an interview that has started (`rating` 1-5, `recommendation`, `comments`) |
| `GET` | `/api/v1/jobs/{jobId}/applications` | List a job's applications (paginated; filter with `status`) |
| `GET` | `/api/v1/jobs/{jobId}/pipeline` | Count the job's applications in each stage |
| `GET` | `/api/v1/jobs/{jobId}/stage-durations` | Average hours the job's applications spent in each open stage |
| `GET` | `/api/v1/jobs/{jobId}/application-trend` | Count the job's applications per day over the last `days` days (default 30) |
| `GET` | `/api/v1/jobs/{jobId}/conversion-rates` | How many of the job's applications reached each stage, and their share |
| `GET` | `/api/v1/dashboard` | Count jobs by status, candidates, and applications in each stage across active jobs |
| `GET` | `/api/v1/candidates/{candidateId}/applications` | List a candidate's applications (paginated) |
| `POST` | `/api/v1/jobs/{jobId}/embedding` | Compute and store the job's embedding |
| `POST` | `/api/v1/candidates/{candidateId}/embedding` | Compute and store the candidate's embedding |
| `POST` | `/api/v1/jobs/embeddings` | Embed every open job that has no embedding yet |
| `POST` | `/api/v1/candidates/embeddings` | Embed every candidate that has no embedding yet |
| `GET` | `/api/v1/jobs/{jobId}/matches` | Rank candidates for the job by semantic similarity (`limit`, default 10; `minScore`) |
| `GET` | `/api/v1/jobs/{jobId}/matches/export` | Download the ranking as a CSV file (`limit`, default 50; `minScore`) |
| `GET` | `/api/v1/jobs/{jobId}/matches/{candidateId}/explanation` | Explain why the candidate fits the job and what is missing |
| `GET` | `/api/v1/jobs/{jobId}/description-review` | Ask the model what is unclear, missing or exclusionary in the job description |
| `GET` | `/api/v1/jobs/{jobId}/matches/{candidateId}/skill-gap` | Compare the job's required skills with the candidate's skills |
| `POST` | `/api/v1/assistant/chat` | Ask the recruiter assistant a question about the candidate pool (`question`, `topK`) |
| `POST` | `/api/v1/assistant/interview-questions` | Generate interview questions tailored to a candidate and job (`jobId`, `candidateId`, `count`) |
| `POST` | `/api/v1/assistant/shortlist` | Let the tool-calling agent shortlist candidates for a job (`jobId`, `size`, default 5) |
| `POST` | `/api/v1/assistant/emails` | Let the tool-calling agent draft a rejection or next-round email for an application (`applicationId`, `type`, `note`) |
| `POST` | `/api/v1/users` | Register a user account (`email`, `fullName`, `password`) |
| `GET` | `/api/v1/users/{id}` | Read a user account |
| `PUT` | `/api/v1/users/{id}/role` | Change a user's `role` (admin token required) |
| `POST` | `/api/v1/auth/login` | Exchange `email` and `password` for a JWT access token |
| `GET` | `/api/v1/auth/me` | Read the user the bearer token belongs to |
| `PUT` | `/api/v1/auth/password` | Change the signed-in user's password (`currentPassword`, `newPassword`) |
| `GET` | `/api/v1/audit-events` | Read the audit log, newest first (admin token required; filters `entityType`, `entityId`; paged) |
| `GET` | `/actuator/health` | Health check |
| `GET` | `/actuator/health/liveness` | Liveness probe: is the application running |
| `GET` | `/actuator/health/readiness` | Readiness probe: can it take traffic, including a database check (`503` when not) |
| `GET` | `/actuator/info` | Build information, including the running version |
| `GET` | `/actuator/metrics` | Metric names; `/actuator/metrics/{name}` reads one |
| `GET` | `/actuator/prometheus` | All metrics in Prometheus text format, for scraping |

Example:

```bash
curl -X POST localhost:8080/api/v1/candidates \
  -H 'Content-Type: application/json' \
  -d '{"fullName":"Asha Verma","email":"asha@example.com","resumeText":"5 years of Java, Spring Boot and Kafka..."}'

curl -X POST localhost:8080/api/v1/candidates/1/resume/parse
```

A resume can also be uploaded as a PDF. The text is extracted with Apache PDFBox and replaces the candidate's resume text. Files that are not PDFs, password-protected PDFs and scanned PDFs with no text layer are rejected with `400`; files over `RESUME_MAX_FILE_SIZE` get `413`.

```bash
curl -X POST localhost:8080/api/v1/candidates/1/resume -F file=@resume.pdf
```

Parsing a resume saves the headline, years of experience and skills on the candidate, so later reads of the candidate include `headline`, `experienceYears`, `skills` and `profileParsedAt`. Skills are trimmed and de-duplicated ignoring case. Changing a candidate's resume text clears the stored profile until the resume is parsed again. A resume shorter than 20 characters (after trimming) returns `409` without calling the model, and only the first 20,000 characters of a longer resume are sent to it. A total experience below 0 or above 60 years is treated as a parsing mistake and dropped, both from the response and from the candidate.

Every response carries an `X-Request-Id` header. Send your own (up to 64 letters, digits, `.`, `_`, `:` or `-`) to follow a request through the logs; anything else is replaced by a generated UUID. Log lines written while handling the request show the id after the level.

Set `LOG_FORMAT=json` (or `ecs`) to write console logs as Elastic Common Schema JSON, one object per line, or `LOG_FORMAT=logstash` for the Logstash layout. The request id appears as the `requestId` field. `text` or no value keeps the plain pattern, and any other value stops the application at startup with an error naming `LOG_FORMAT`.

Every call to the model provider is timed as `talentlens.ai.model.calls` (`talentlens_ai_model_calls_seconds` in Prometheus), tagged with `operation` (`skill-extraction`, `match-explanation`, `resume-parsing`, `interview-questions`, `candidate-chat`, `email-draft`, `shortlist`, `job-review` or `embedding`) and `outcome` (`success` or `failure`). The timer publishes histogram buckets, so latency percentiles can be computed with `histogram_quantile`. All metrics carry an `application` tag, and the standard HTTP, JVM and database pool metrics are there too. `ACTUATOR_ENDPOINTS` picks which actuator endpoints are served; set it to `health,info` to keep metrics private.

For orchestrators such as Kubernetes, `/actuator/health/liveness` reports only the application's own state, so a database outage does not get the container restarted, while `/actuator/health/readiness` also includes the database and answers `503` with `OUT_OF_SERVICE` or `DOWN` when the instance should not receive traffic. Both list the checks they ran under `components`.

List endpoints accept `page` (from 0), `size` (1-100, default 20) and `sort` (`field` or `field,asc|desc`, default `createdAt,desc`), and return `content` with `page`, `size`, `totalElements` and `totalPages`. Jobs sort by `id`, `title`, `location`, `minExperienceYears`, `status` or `createdAt`; candidates by `id`, `fullName`, `email` or `createdAt`.

```bash
curl 'localhost:8080/api/v1/jobs?page=0&size=10&sort=title,asc'
```

The job list can be narrowed with `status` (`DRAFT`, `OPEN` or `CLOSED`) and `location` (case-insensitive, matches any part of the location). The candidate list takes `q`, which matches any part of the name or email, ignoring case. It can also be filtered on the parsed resume profile: `skill` keeps candidates with that skill (whole skill, ignoring case and surrounding spaces) and can be repeated, or comma-separated, to require every listed skill; `minExperience` keeps candidates with at least that many years of experience (a decimal, 0 or greater, otherwise `400`). Candidates whose resume has not been parsed have no skills or experience, so they drop out when either filter is used. `tag` keeps candidates carrying that tag, compared trimmed and ignoring case; like `skill` it can be repeated to require every listed tag, and blank values are ignored. `resumeQuery` searches the resume text itself, parsed or not: every word given (up to 20, otherwise `400`) must appear as a whole word, in any order and ignoring case, so `java` does not match JavaScript. Punctuation separates words, except `+` and `#`, so `C++` and `C#` can be searched for (URL-encode them as `%2B` and `%23`). Filters combine with each other and with paging and sorting.

```bash
curl 'localhost:8080/api/v1/jobs?status=OPEN&location=bengaluru'
curl 'localhost:8080/api/v1/candidates?q=verma'
curl 'localhost:8080/api/v1/candidates?skill=java&skill=kafka&minExperience=4'
curl 'localhost:8080/api/v1/candidates?tag=relocating&tag=senior'
curl 'localhost:8080/api/v1/candidates?resumeQuery=kafka+microservices'
```

A job is a `DRAFT` while it is being written, `OPEN` while it takes applications and `CLOSED` when hiring stops. `PUT /api/v1/jobs/{id}/status` publishes a draft (`DRAFT` → `OPEN`), closes an open job (`OPEN` → `CLOSED`) or reopens a closed one (`CLOSED` → `OPEN`). A job never returns to `DRAFT`, and a draft cannot be closed without being published; those moves return `409`, as does a full update (`PUT /api/v1/jobs/{id}`) whose `status` breaks the same rules. Asking for the status a job already has changes nothing. A new job can start in any status and defaults to `OPEN`.

```bash
curl -X PUT localhost:8080/api/v1/jobs/1/status \
  -H 'Content-Type: application/json' \
  -d '{"status":"CLOSED"}'
```

A job can also carry an optional application deadline, `closesAt`, as an ISO-8601 instant (for example `2026-12-31T18:30:00Z`). From that moment on, new applications to the job return `409` even while it is `OPEN`; existing applications are unaffected. The deadline is set on create or full update (`PUT /api/v1/jobs/{id}`), and a full update without it clears it.

An application links a candidate to a job and tracks where they are in the hiring pipeline: `APPLIED`, `SCREENING`, `INTERVIEW`, `OFFER` and `HIRED`, or `REJECTED` / `WITHDRAWN` when it ends early. Only `OPEN` jobs whose deadline has not passed accept applications, and a candidate can apply to a job once; both cases otherwise return `409`. Deleting a candidate or a job also deletes their applications.

```bash
curl -X POST localhost:8080/api/v1/applications \
  -H 'Content-Type: application/json' \
  -d '{"candidateId":1,"jobId":1}'
```

An application moves forward one stage at a time (`APPLIED` → `SCREENING` → `INTERVIEW` → `OFFER` → `HIRED`). Any application that is still open can be moved to `REJECTED` or `WITHDRAWN`. `HIRED`, `REJECTED` and `WITHDRAWN` are final. Any other change, such as skipping a stage or reopening a rejected application, returns `409`.

```bash
curl -X PUT localhost:8080/api/v1/applications/1/status \
  -H 'Content-Type: application/json' \
  -d '{"status":"SCREENING"}'

curl 'localhost:8080/api/v1/jobs/1/applications?status=SCREENING'
curl 'localhost:8080/api/v1/candidates/1/applications'
```

Every stage change is recorded. `GET /api/v1/applications/{id}/history` lists them oldest first, each with `fromStatus`, `toStatus` and `changedAt`; the first entry has no `fromStatus` and records the application entering the pipeline as `APPLIED`. Rejected moves are not recorded, and deleting an application deletes its history. Applications created before history was added start their history at their next change.

```bash
curl localhost:8080/api/v1/applications/1/history
```

Recruiters can leave notes on an application. `POST /api/v1/applications/{id}/notes` takes a `body` (required, up to 2000 characters) and an optional `author` (up to 100 characters), trims both and returns the note with its `id` and `createdAt`. `GET` on the same path lists the notes oldest first. Notes cannot be edited, and deleting an application deletes its notes.

```bash
curl -X POST localhost:8080/api/v1/applications/1/notes \
  -H 'Content-Type: application/json' \
  -d '{"body":"Strong Kafka background, ask about on-call","author":"Priya"}'
curl localhost:8080/api/v1/applications/1/notes
```

Interviews are scheduled per application. `POST /api/v1/applications/{id}/interviews` takes `startsAt` (an ISO-8601 instant in the future), `durationMinutes` (15 to 480), `interviewer` (up to 100 characters, trimmed) and `mode` (`VIDEO`, `PHONE` or `ONSITE`), and returns the interview with its `id`, computed `endsAt` and `status` (`SCHEDULED`). Applications that are `HIRED`, `REJECTED` or `WITHDRAWN` cannot get new interviews (`409`). An interviewer cannot be double-booked: an interview that overlaps one of their scheduled interviews on any application returns `409` naming the clashing interview. Interviewer names are compared ignoring case and surrounding spaces, and back-to-back interviews (one ending exactly when the next starts) are allowed. `GET` on the same path lists the application's interviews earliest first. Deleting an application deletes its interviews.

`POST /api/v1/interviews/{id}/reschedule` moves a `SCHEDULED` interview to a new `startsAt` (in the future) and, if given, a new `durationMinutes` (15 to 480); otherwise the duration stays the same. The same double-booking check applies at the new time, ignoring the interview being moved, and the application must still be open (`409` otherwise). `POST /api/v1/interviews/{id}/cancel` sets the status to `CANCELLED`: the interview stays in the application's list, no longer blocks the interviewer's time, and can be cancelled even after the application has closed. A cancelled interview cannot be rescheduled or cancelled again (`409`), and an unknown interview returns `404`. Both changes are written to the audit log.

`PUT /api/v1/interviews/{id}/feedback` records the interviewer's verdict: `rating` (1 to 5), `recommendation` (`STRONG_YES`, `YES`, `NO` or `STRONG_NO`) and optional `comments` (up to 2000 characters, trimmed; blank comments are stored as `null`). Sending it again replaces the earlier feedback. Feedback can only be given once the interview has started and not on a cancelled interview (`409` otherwise), and it is allowed after the application has closed. Every interview in a response carries a `feedback` object with `rating`, `recommendation`, `comments` and `recordedAt`, or `null` before any feedback is recorded. Recorded feedback is written to the audit log.

`GET /api/v1/interviews` lists the `SCHEDULED` interviews across every application that start at or after `from` and before `to`, earliest first. Both are ISO-8601 instants: `from` defaults to now and `to` to 30 days after `from`. `to` must be after `from` and the range at most 90 days (`400` otherwise, as is an unparsable instant). `interviewer` narrows the list to one interviewer, compared ignoring case and surrounding spaces. Cancelled interviews are left out.

```bash
curl -X POST localhost:8080/api/v1/applications/1/interviews \
  -H 'Content-Type: application/json' \
  -d '{"startsAt":"2027-01-08T10:30:00Z","durationMinutes":45,"interviewer":"Priya Nair","mode":"VIDEO"}'
curl localhost:8080/api/v1/applications/1/interviews
curl 'localhost:8080/api/v1/interviews?interviewer=Priya%20Nair&from=2027-01-04T00:00:00Z&to=2027-01-11T00:00:00Z'
curl -X POST localhost:8080/api/v1/interviews/1/reschedule \
  -H 'Content-Type: application/json' \
  -d '{"startsAt":"2027-01-09T11:00:00Z"}'
curl -X POST localhost:8080/api/v1/interviews/1/cancel
curl -X PUT localhost:8080/api/v1/interviews/1/feedback -H 'Content-Type: application/json' \
  -d '{"rating":4,"recommendation":"YES","comments":"Strong on Spring Boot, light on Kubernetes"}'
```

`GET /api/v1/jobs/{jobId}/pipeline` summarises a job's pipeline: the `total` number of applications and, under `stages`, the count in every stage in pipeline order, with `0` for empty stages. An unknown job returns `404`.

```bash
curl localhost:8080/api/v1/jobs/1/pipeline
# {"jobId":1,"jobTitle":"Backend Engineer","total":3,"stages":{"APPLIED":1,"SCREENING":2,"INTERVIEW":0,...}}
```

`GET /api/v1/jobs/{jobId}/stage-durations` shows how long a job's applications stay in each open stage (`APPLIED`, `SCREENING`, `INTERVIEW`, `OFFER`), worked out from the status history. For each stage, `applications` is how many applications have moved on from it and `averageHours` the average time they spent there, or `null` when none has left it yet. The stage an application is in now does not count until it moves on. An unknown job returns `404`.

```bash
curl localhost:8080/api/v1/jobs/1/stage-durations
# {"jobId":1,"jobTitle":"Backend Engineer","stages":{"APPLIED":{"applications":2,"averageHours":18.0},"SCREENING":{...},...}}
```

`GET /api/v1/jobs/{jobId}/application-trend` counts the applications a job received on each of the last `days` days, today included (default `30`, between `1` and `365`, otherwise `400`). Days are UTC calendar days, listed oldest first under `daily`, with `0` for days without applications; `total` is the sum over the window. An unknown job returns `404`.

```bash
curl "localhost:8080/api/v1/jobs/1/application-trend?days=7"
# {"jobId":1,"jobTitle":"Backend Engineer","days":7,"total":3,"daily":[{"date":"2026-12-09","applications":0},...,{"date":"2026-12-15","applications":2}]}
```

`GET /api/v1/jobs/{jobId}/conversion-rates` shows how far a job's applications got through the pipeline. For each forward stage (`APPLIED`, `SCREENING`, `INTERVIEW`, `OFFER`, `HIRED`), `reached` is how many applications got to that stage or a later one according to the status history, and `rate` is that share of `totalApplications` as a percentage rounded to one decimal (`0.0` for a job without applications). An application rejected or withdrawn keeps the furthest stage it reached first. An unknown job returns `404`.

```bash
curl localhost:8080/api/v1/jobs/1/conversion-rates
# {"jobId":1,"jobTitle":"Backend Engineer","totalApplications":5,"stages":{"APPLIED":{"reached":5,"rate":100.0},"SCREENING":{"reached":3,"rate":60.0},...,"HIRED":{"reached":1,"rate":20.0}}}
```

`GET /api/v1/applications/stale` lists the open applications (`APPLIED`, `SCREENING`, `INTERVIEW` or `OFFER`) whose latest stage change is more than `days` days old (default `14`, between `1` and `365`, otherwise `400`), across every job that is not soft-deleted. The longest-waiting come first; each entry carries the candidate, the job, the current `status`, `lastStageChangeAt` and `daysInStage`.

```bash
curl "localhost:8080/api/v1/applications/stale?days=7"
# [{"id":4,"candidateId":2,"candidateName":"Ravi Kumar","jobId":1,"jobTitle":"Backend Engineer","status":"SCREENING","lastStageChangeAt":"2026-11-16T10:00:00Z","daysInStage":30},...]
```

`GET /api/v1/dashboard` gives the same view across the whole system: `totalJobs` and the number of jobs in each status under `jobs`, `totalCandidates`, and `totalApplications` with the count in every stage under `stages`. Every status and stage is listed, with `0` when empty. Soft-deleted jobs and their applications are left out until the job is restored.

```bash
curl localhost:8080/api/v1/dashboard
# {"totalJobs":3,"jobs":{"DRAFT":1,"OPEN":1,"CLOSED":1},"totalCandidates":4,"totalApplications":3,"stages":{"APPLIED":1,...}}
```

Application lists take the same `page`, `size` and `sort` parameters as the other lists and sort by `id`, `status`, `createdAt` or `updatedAt`.

Jobs and candidates can be turned into embedding vectors for semantic matching. A job's embedding covers its title, location, minimum experience and description; a candidate's covers the parsed headline, experience and skills plus the resume text (cut to the first 8000 characters). Vectors are stored in the `job_embeddings` and `candidate_embeddings` tables as pgvector `vector` columns and are replaced each time the endpoint is called. A candidate with neither a resume nor a parsed profile returns `409`, and a model failure returns `503`. Deleting a job or candidate deletes its embedding.

```bash
curl -X POST localhost:8080/api/v1/jobs/1/embedding
curl -X POST localhost:8080/api/v1/candidates/1/embedding
```

`POST /api/v1/candidates/embeddings` embeds every candidate that has no embedding yet, so a freshly imported pool can be prepared in one request. The candidates' texts are sent to the embedding model together, up to 100 per model call, and the response gives the number `embedded`, the `candidateIds` that were embedded, the number `skipped` because they have neither a resume nor a parsed profile, and `embeddedAt`. Candidates that already have an embedding are left alone (use the single-candidate endpoint to refresh one). If any model call fails the endpoint returns `503` and stores nothing, so it can simply be called again.

```bash
curl -X POST localhost:8080/api/v1/candidates/embeddings
```

`POST /api/v1/jobs/embeddings` does the same for jobs: every open job that is not deleted and has no embedding yet is embedded, up to 100 per model call. The response gives the number `embedded`, the `jobIds` that were embedded and `embeddedAt`. Draft, closed and deleted jobs are left out, and a model failure returns `503` and stores nothing.

```bash
curl -X POST localhost:8080/api/v1/jobs/embeddings
```

Once a job and some candidates have embeddings, `GET /api/v1/jobs/{jobId}/matches` ranks the candidates by the cosine similarity of their embedding to the job's, best first. Each match has its `rank`, `candidateId`, `fullName`, `headline` and a `score` from -1 to 1 (rounded to four decimals); `candidatesConsidered` counts every candidate that could be compared. `limit` (1-50, default 10) caps the number of matches. `minScore` (-1 to 1, optional) keeps only matches whose rounded score is at least that value, so a ranking can stop at the first weak match; the kept matches keep their ranks and `candidatesConsidered` is unchanged. Candidates without an embedding, or whose vector has a different size from the job's (for example after changing `OPENAI_EMBEDDING_MODEL`), are left out until they are embedded again. A job without an embedding returns `409`. Ranking reads stored vectors only and never calls the model.

```bash
curl 'localhost:8080/api/v1/jobs/1/matches?limit=5'
```

`GET /api/v1/jobs/{jobId}/matches/export` returns the same ranking as a `text/csv` download named `job-{jobId}-ranked-candidates.csv`, with the columns `rank`, `candidateId`, `fullName`, `headline` and `score`. `limit` and `minScore` work as above, `limit` defaulting to the maximum of 50, and the errors are the same as for the JSON ranking. Values containing commas, quotes or line breaks are quoted, and text starting with `=`, `+`, `-` or `@` is prefixed with an apostrophe so spreadsheets do not run it as a formula.

```bash
curl -OJ localhost:8080/api/v1/jobs/1/matches/export
```

`GET /api/v1/jobs/{jobId}/matches/{candidateId}/explanation` asks the chat model why a candidate fits a job. It compares the same job and candidate texts used for embeddings and returns a short `summary`, the job requirements the candidate meets (`strengths`) and those they are missing or only partly meet (`gaps`). The response also carries the candidate's `fullName` and the ranking `score`, which is `null` unless both the job and the candidate have comparable embeddings; the explanation itself does not need embeddings. A candidate with neither a resume nor a parsed profile returns `409`, and a model failure returns `503`. Explanations are cached (see below), so repeating the request returns the same text without asking the model again.

```bash
curl localhost:8080/api/v1/jobs/1/matches/3/explanation
```

`GET /api/v1/jobs/{jobId}/description-review` asks the chat model to review a job's title, location, minimum experience and description before the job is published. It returns the job's `title`, a short `summary`, and three lists: `unclear` (vague or ambiguous wording, quoted, with what is unclear), `missing` (information candidates usually expect, such as responsibilities, required versus preferred skills or the working arrangement) and `exclusionary` (wording that may put off qualified applicants, such as gendered or age-related terms, quoted with a more inclusive alternative). Empty lists mean nothing was found. Nothing is stored; edit the job to act on the review. Unknown or deleted jobs return `404` and a model failure returns `503`. The review is not cached, so each call asks the model again. The endpoint is rate limited with the other AI endpoints and needs a staff token when `AUTH_ENFORCED=true`.

```bash
curl localhost:8080/api/v1/jobs/1/description-review
# {"jobId":1,"title":"Backend Engineer","summary":"Clear on the stack, vague on the role.","unclear":["\"own the platform\" does not say what the role is responsible for"],"missing":["Working arrangement"],"exclusionary":[]}
```

`GET /api/v1/jobs/{jobId}/matches/{candidateId}/skill-gap` lists the skills the job requires (`requiredSkills`, extracted from the job by the chat model) and splits them into those on the candidate's parsed profile (`matchedSkills`) and those that are not (`missingSkills`). Skills the candidate has that the job does not ask for are in `additionalSkills`. Skills are compared ignoring case, spaces, hyphens, underscores and dots, so `Spring-Boot` matches `SpringBoot` and `Node.js` matches `NodeJS`, while `C`, `C++` and `C#` stay distinct. `coverage` is the share of required skills the candidate has, from 0 to 1, or `null` when the job names none. The report also compares the job's `requiredExperienceYears` with the candidate's `candidateExperienceYears`; `meetsExperience` is `null` when either is unknown. The candidate's resume must be parsed first, otherwise the endpoint returns `409`; a model failure returns `503`. The required skills are extracted once per job and cached, so reports for other candidates on the same job reuse them until the job is updated.

```bash
curl localhost:8080/api/v1/jobs/1/matches/3/skill-gap
```

`POST /api/v1/assistant/chat` answers a recruiter's `question` (up to 2000 characters) about the candidate pool with retrieval-augmented generation. The question is embedded with the embedding model, the `topK` candidates (1-20, default 5) whose stored embeddings are closest to it are retrieved, and their profiles (headline, experience, skills and the start of the resume) are given to the chat model, which answers from those profiles only. The response has the `answer` and the `sources` it was based on, each with `candidateId`, `fullName`, `headline` and similarity `score`. Only candidates with an embedding are searched; if none have one the endpoint returns `409`, and an embedding model failure returns `503`. If the chat model fails after the candidates were retrieved, the endpoint still answers `200` with the `sources`, an empty `answer`, `fallback: true` and a `notice` saying no answer could be written, so the recruiter can work from the closest candidates; otherwise `fallback` is `false` and `notice` is `null`.

```bash
curl -X POST localhost:8080/api/v1/assistant/chat \
  -H 'Content-Type: application/json' \
  -d '{"question":"Who has run Kafka in production?","topK":3}'
```

`POST /api/v1/assistant/interview-questions` asks the chat model for `count` interview questions (1-15, default 5) tailored to one candidate and one job. It reads the same job and candidate texts used for embeddings and match explanations, so it does not need embeddings, and returns the candidate's `fullName`, the `jobTitle` and the `questions`, each with the `question` to ask, its `focus` (the job requirement or candidate claim it tests) and a one-line `rationale`. The questions verify the experience the candidate claims and probe the requirements their profile does not show. Unknown job or candidate ids return `404`, a candidate with neither a resume nor a parsed profile returns `409`, and a model failure returns `503`. Each call asks the model again, so the questions can vary.

```bash
curl -X POST localhost:8080/api/v1/assistant/interview-questions \
  -H 'Content-Type: application/json' \
  -d '{"jobId":1,"candidateId":3,"count":4}'
```

`POST /api/v1/assistant/emails` drafts an email to the candidate on one application. `type` is `REJECTION` or `NEXT_ROUND`, and an optional `note` (up to 500 characters) passes the recruiter's instructions to the model. The agent calls the `applicationDetails` tool (candidate name, job, current stage and the stage they are invited to) and the `candidateProfile` tool, then returns a `subject` and `body`. The response adds the recipient `to` (from the candidate record, never from the model), `candidateName`, `jobTitle`, `nextStage` (null for a rejection) and the `toolCalls` the agent made. A rejection can be drafted unless the application is `HIRED` or `WITHDRAWN`; a next-round email only from `APPLIED`, `SCREENING` or `INTERVIEW`, inviting the candidate to the following stage. Other stages return `409`, an unknown application `404`, and a model failure or an empty body `503`. The draft is not sent and the application status is not changed.

```bash
curl -X POST localhost:8080/api/v1/assistant/emails \
  -H 'Content-Type: application/json' \
  -d '{"applicationId":1,"type":"NEXT_ROUND","note":"The technical interview is remote"}'
```

`POST /api/v1/users` creates a user account. Emails are trimmed, stored in lower case and must be unique ignoring case (`409` otherwise). Passwords must be 8 to 72 characters (BCrypt ignores anything longer) and are stored only as a salted BCrypt hash; no response ever includes the password or its hash. `BCRYPT_STRENGTH` sets the BCrypt cost (log rounds, 4 to 31).

```bash
curl -X POST localhost:8080/api/v1/users \
  -H 'Content-Type: application/json' \
  -d '{"email":"recruiter@example.com","fullName":"Riya Sen","password":"a-long-passphrase"}'
```

`POST /api/v1/auth/login` checks an email and password and returns an `accessToken` (an HS256-signed JWT whose subject is the user id), its `tokenType` (`Bearer`) and `expiresIn` (seconds, from `JWT_EXPIRATION`). A wrong password and an unknown email both return `401` with the same message. Send the token as `Authorization: Bearer <token>`; `GET /api/v1/auth/me` returns the account it belongs to, or `401` if the token is missing, malformed, signed with another key, from another issuer, expired, or belongs to a deleted user. Set `JWT_SECRET` to at least 32 random bytes in production; without it a random key is generated at startup and every token stops working when the application restarts.

```bash
TOKEN=$(curl -s -X POST localhost:8080/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"recruiter@example.com","password":"a-long-passphrase"}' | jq -r .accessToken)

curl localhost:8080/api/v1/auth/me -H "Authorization: Bearer $TOKEN"
```

After `LOGIN_MAX_ATTEMPTS` failed logins in a row for one email (default 5), that email is locked out for `LOGIN_LOCKOUT` (default `15m`): every login for it, even with the right password, returns `429` with a `Retry-After` header giving the seconds left. Unknown emails are counted the same way, failures older than the lockout period are forgotten, and a successful login clears the count. The counts are kept in memory per instance and reset on restart. Set `LOGIN_MAX_ATTEMPTS=0` to turn the throttle off.

Every endpoint that calls the model or the embedding store (`/api/v1/assistant/**`, matches, explanations, skill gaps, job description reviews, the ranking export, single and batch embedding, and resume parsing) is rate limited per client, keyed by the remote address. A client may make `AI_RATE_LIMIT_REQUESTS` such calls (default 30) per `AI_RATE_LIMIT_WINDOW` (default `1m`); further calls in that window return `429` with a `Retry-After` header giving the seconds until it ends. Other endpoints are not limited. The counts are kept in memory per instance and reset on restart; behind a reverse proxy, let the proxy pass the client address (for example with `server.forward-headers-strategy=native`). Set `AI_RATE_LIMIT_REQUESTS=0` to turn the limit off.

Calls to the model provider (chat and embeddings) are retried when they hit a rate limit, a server error, a connection failure or a timeout. A call is tried up to `AI_RETRY_MAX_ATTEMPTS` times in total (default 3), waiting `AI_RETRY_INITIAL_BACKOFF` (default `2s`) before the first retry and multiplying the wait by `AI_RETRY_MULTIPLIER` (default `2.0`) each time, up to `AI_RETRY_MAX_BACKOFF` (default `30s`). Client errors such as an invalid API key are not retried. Each attempt may take `AI_CONNECT_TIMEOUT` (default `10s`) to connect and `AI_READ_TIMEOUT` (default `60s`) to answer. Every failed attempt is logged as a warning; when all attempts fail, the endpoint answers `503` as before. Set `AI_RETRY_MAX_ATTEMPTS=1` to turn retries off.

`PUT /api/v1/auth/password` changes the signed-in user's password and returns `204`. It needs the bearer token and the `currentPassword`; a wrong current password, or a `newPassword` equal to the current one, returns `400`, and the new password must be 8 to 72 characters like at registration. Tokens issued before the change stay valid until they expire.

```bash
curl -X PUT localhost:8080/api/v1/auth/password \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"currentPassword":"a-long-passphrase","newPassword":"another-passphrase"}'
```

Every account has a `role`: `ADMIN`, `RECRUITER` or `CANDIDATE`. It is returned with the user and written into access tokens as the `role` claim. Registration always creates a `CANDIDATE`, except for the account registered with `ADMIN_EMAIL`, which becomes the first `ADMIN`. An admin changes roles with `PUT /api/v1/users/{id}/role`; without a token the endpoint returns `401`, with a non-admin token `403`, and demoting the last remaining admin returns `409`. Roles are checked against the database, so a change applies straight away, even to tokens issued before it.

```bash
curl -X PUT localhost:8080/api/v1/users/2/role \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"role":"RECRUITER"}'
```

Creating, updating, deleting and restoring a job, changing its status, moving an application to another stage, adding a note to an application and deleting an application each write an audit event in the same transaction as the change, so a rejected change leaves no entry. An event records the `action`, the `entityType` (`JOB` or `APPLICATION`) and `entityId`, short `details` such as `OPEN -> CLOSED` or, for a deleted application, the candidate, job and last stage, the time, and the acting user's `actorId` and `actorEmail` taken from the bearer token; both are `null` when the request carried no valid token, which can happen while `AUTH_ENFORCED` is off. Admins read the log with `GET /api/v1/audit-events`, filtered by `entityType` and optionally `entityId`, paged and sortable by `id`, `action` or `occurredAt`; without a token it returns `401`, with a non-admin token `403`.

```bash
curl "localhost:8080/api/v1/audit-events?entityType=JOB&entityId=1" -H "Authorization: Bearer $ADMIN_TOKEN"
```

Access control is off by default so existing clients keep working. Set `AUTH_ENFORCED=true` and every `POST`, `PUT`, `PATCH` or `DELETE` under `/api/v1`, plus the AI endpoints (`/api/v1/assistant/**` and `/api/v1/jobs/{jobId}/matches/**`, reads included) the candidate CSV export (`/api/v1/candidates/export`) and the duplicate check (`/api/v1/candidates/duplicates`), needs a `RECRUITER` or `ADMIN` bearer token: no or an invalid token returns `401`, a `CANDIDATE` token `403`. Logging in, registering (`POST /api/v1/users`) and other reads stay open.

Single jobs (`GET /api/v1/jobs/{id}`), candidate rankings (per job and `limit`), match explanations (per job and candidate) and the required skills the model extracts for skill-gap reports (per job) are cached. `CACHE_TYPE` picks the backend: `simple` (the default) keeps entries in memory on each instance, `redis` stores them in Redis so every instance shares them, and `none` turns caching off. Redis entries expire after `CACHE_TTL` and are stored under keys starting with `talentlens:`. Updating or deleting a job, changing a candidate (details, resume or parsed profile) or computing a new embedding clears the affected entries, so a cached result never outlives the data it was built from. `docker compose up` starts Redis and runs the application with `CACHE_TYPE=redis`; set `REDIS_HEALTH_ENABLED=true` with Redis so `/actuator/health` reports its status.

Interactive documentation is generated from the code: Swagger UI at `http://localhost:8080/swagger-ui.html` and the OpenAPI document at `/v3/api-docs` (JSON) or `/v3/api-docs.yaml`. Set `API_DOCS_ENABLED=false` to turn both off.

The database schema lives in `src/main/resources/db/migration` and is applied by Flyway on startup; Hibernate only validates that the entities match it. To change the schema, add a new `V<n>__description.sql` file rather than editing an existing one. Migrations that only work on one database live in `src/main/resources/db/vendor/<database>`; the pgvector tables are created there, so PostgreSQL needs the `vector` extension available (the `pgvector/pgvector` image in `docker-compose.yml` has it). A database created before migrations were introduced is baselined at version 1 automatically.

## Project layout

```
src/main/java/com/talentlens
├── job/         Job postings
├── candidate/   Candidates and their resume text
├── application/ Candidates applying to jobs, and the hiring pipeline
├── ai/          Model-backed features (resume parsing, match explanations, skill extraction, assistant answers, interview questions)
├── matching/    Embeddings in pgvector, semantic candidate ranking, match explanations and skill gaps
├── assistant/   Recruiter assistant: chat over the candidate pool, interview questions, shortlisting and email agents
├── user/        User accounts with hashed passwords and roles
├── auth/        JWT login and access tokens
├── audit/       Audit log of recruiter actions
├── notification/ Stage-change notifications and the pluggable senders that deliver them
├── dashboard/   Recruiter overview across jobs, candidates and applications
├── demo/        Optional sample data loaded at startup
├── config/      Application configuration (OpenAPI, password hashing, JWT settings, caching, model retries and timeouts)
└── common/      Error handling shared by all modules
```

## Configuration

| Variable | Default | Purpose |
|---|---|---|
| `OPENAI_API_KEY` | none | Required for AI endpoints |
| `OPENAI_MODEL` | `gpt-4o-mini` | Chat model |
| `OPENAI_EMBEDDING_MODEL` | `text-embedding-3-small` | Embedding model for jobs and candidates |
| `DB_URL` | `jdbc:postgresql://localhost:5432/talentlens` | Database URL |
| `DB_USERNAME` / `DB_PASSWORD` | `talentlens` | Database credentials |
| `API_DOCS_ENABLED` | `true` | Serve Swagger UI and the OpenAPI document |
| `RESUME_MAX_FILE_SIZE` | `5MB` | Largest resume PDF accepted for upload |
| `BCRYPT_STRENGTH` | `10` | BCrypt cost (log rounds) for password hashes |
| `JWT_SECRET` | random per start | HS256 signing key for access tokens, at least 32 bytes |
| `JWT_EXPIRATION` | `1h` | How long an access token is valid (e.g. `30m`, `8h`) |
| `JWT_ISSUER` | `talentlens` | Issuer written into and required on access tokens |
| `ADMIN_EMAIL` | none | The account registered with this email becomes an `ADMIN` |
| `AUTH_ENFORCED` | `false` | Require a `RECRUITER` or `ADMIN` token for write and AI endpoints |
| `LOGIN_MAX_ATTEMPTS` | `5` | Failed logins in a row before an email is locked out (`0` turns it off) |
| `LOGIN_LOCKOUT` | `15m` | How long a locked-out email has to wait |
| `AI_RATE_LIMIT_REQUESTS` | `30` | AI endpoint calls one client may make per window (`0` turns it off) |
| `AI_RATE_LIMIT_WINDOW` | `1m` | Length of the AI rate limit window |
| `AI_RETRY_MAX_ATTEMPTS` | `3` | Tries per model call, including the first (`1` turns retries off) |
| `AI_RETRY_INITIAL_BACKOFF` | `2s` | Wait before the first retry of a model call |
| `AI_RETRY_MULTIPLIER` | `2.0` | Factor the wait grows by on each further retry |
| `AI_RETRY_MAX_BACKOFF` | `30s` | Longest wait between retries |
| `AI_CONNECT_TIMEOUT` | `10s` | Time allowed to connect to the model provider |
| `AI_READ_TIMEOUT` | `60s` | Time allowed for the model provider to answer |
| `CACHE_TYPE` | `simple` | Cache backend: `redis`, `simple` (in memory) or `none` |
| `CACHE_TTL` | `10m` | How long Redis keeps a cached entry |
| `REDIS_HOST` / `REDIS_PORT` | `localhost` / `6379` | Redis server used when `CACHE_TYPE=redis` |
| `REDIS_PASSWORD` | none | Redis password, if the server needs one |
| `REDIS_HEALTH_ENABLED` | `false` | Include Redis in `/actuator/health` |
| `ACTUATOR_ENDPOINTS` | `health,info,metrics,prometheus` | Actuator endpoints served over HTTP |
| `LOG_FORMAT` | `text` | Console log format: `text`, `json` (Elastic Common Schema) or `logstash` |
| `SEED_DEMO_DATA` | `false` | Load sample jobs and candidates at startup into a database that has none |
| `AI_PROMPT_RESUME_PARSING` | built-in | System prompt for resume parsing |
| `AI_PROMPT_SKILL_EXTRACTION` | built-in | System prompt for extracting a job's required skills |
| `AI_PROMPT_MATCH_EXPLANATION` | built-in | System prompt for match explanations |
| `AI_PROMPT_INTERVIEW_QUESTIONS` | built-in | System prompt for the interview question generator |
| `AI_PROMPT_CANDIDATE_CHAT` | built-in | System prompt for the recruiter assistant chat |
| `AI_PROMPT_SHORTLIST` | built-in | System prompt for the shortlisting agent |
| `AI_PROMPT_EMAIL_DRAFT` | built-in | System prompt for the email drafting agent |
| `AI_PROMPT_JOB_REVIEW` | built-in | System prompt for job description reviews |
| `NOTIFICATION_SUBJECT_TEMPLATE` | `Your application for {jobTitle}` | Subject of stage-change messages |
| `NOTIFICATION_BODY_TEMPLATE` | `Hi {candidateName}, your application for {jobTitle} has moved from {fromStage} to {toStage}.` | Body of stage-change messages, unless a per-stage template under `talentlens.notifications.templates.stages[STAGE]` applies |
| `NOTIFICATION_WEBHOOK_URL` | none | POST stage changes as JSON to this URL; empty turns the webhook sender off |
| `NOTIFICATION_WEBHOOK_TIMEOUT` | `5s` | Connect and response timeout for webhook calls |
