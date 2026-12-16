# Roadmap

Target: v1.0 by 31 October 2026. Items are built top to bottom, each with tests.

## Foundation
- [x] Project setup, Jobs and Candidates CRUD, error handling, Docker, CI
- [x] Resume parsing into a structured profile
- [x] Pagination and sorting on job and candidate lists
- [x] Filter jobs by status and location; search candidates by name or email
- [x] OpenAPI / Swagger UI documentation
- [x] Flyway migrations replacing `ddl-auto: update`
- [x] Persist the parsed resume profile on the candidate (skills, experience, headline)
- [x] Resume upload as PDF with text extraction

## Applications
- [x] Application entity linking a candidate to a job, with a status pipeline
- [x] Application status transitions with validation; list applications per job and per candidate

## Matching
- [x] Embeddings for jobs and candidate profiles stored in pgvector
- [x] Semantic candidate ranking for a job
- [x] Match explanation: why a candidate fits, and what is missing
- [x] Skill-gap report for a candidate against a job

## Security
- [x] User accounts with password hashing
- [x] JWT login
- [x] Roles: ADMIN, RECRUITER, CANDIDATE

## Recruiter assistant
- [x] RAG chat over the candidate pool
- [x] Interview question generator tailored to a candidate and job
- [x] Tool-calling agent: shortlist candidates for a job
- [x] Tool-calling agent: draft rejection and next-round emails

## Release
- [x] Redis caching for job and match results
- [x] Testcontainers integration tests against real PostgreSQL
- [x] CSV export of ranked candidates
- [x] v1.0: architecture overview and end-to-end walkthrough in the README, version bump to 1.0.0

## v1.1

Target: v1.1 by 30 November 2026. Small improvements to the v1.0 product, built top to bottom, each with tests.

### Jobs and applications
- [x] Job lifecycle: `PUT /api/v1/jobs/{id}/status` moves a job from `DRAFT` to `OPEN`, `OPEN` to `CLOSED` and back; other moves return `409`
- [x] Application deadline: an optional `closesAt` on jobs, after which applications return `409`
- [x] Application status history: every stage change recorded with its time, listed at `GET /api/v1/applications/{id}/history`
- [x] Recruiter notes on applications: add and list notes
- [x] Pipeline summary: the number of applications in each stage for a job at `GET /api/v1/jobs/{jobId}/pipeline`
- [x] Candidate list filters by skill and minimum years of experience
- [x] Soft delete for jobs: deleted jobs disappear from lists and reads but keep their applications, and can be restored
- [x] Candidate validation gaps: phone number format, trimmed lower-case emails and length limits

### Security
- [x] Optional access control: with `AUTH_ENFORCED=true`, write and AI endpoints need a `RECRUITER` or `ADMIN` token
- [x] Change password for the signed-in user
- [x] Login throttling: a temporary lockout after repeated failed logins for one email
- [x] Audit log of recruiter actions (job changes, application stage changes) with the acting user, readable by admins

### AI reliability
- [x] Rate limiting on AI endpoints per client, answering `429` with `Retry-After`
- [x] Configurable model retries and timeouts wired to Spring AI
- [x] Cache the model's required-skill extraction per job so repeated skill-gap reports do not ask the model again
- [x] Resume parsing edge cases: resumes too short to parse rejected, overlong text cut before the model call, implausible experience values dropped
- [x] Batch embedding: one call embeds every candidate that has no embedding yet
- [x] Recruiter chat fallback: when the chat model fails, return the retrieved candidates with a notice instead of a bare `503`

### Observability
- [x] Correlation IDs: `X-Request-Id` accepted or generated, echoed in responses and written to every log line
- [x] Structured JSON logging, switched on with `LOG_FORMAT`
- [x] Actuator metrics and a Prometheus endpoint, with timers around model calls
- [x] Liveness and readiness probes, with the database part of readiness

### Quality and operations
- [x] Unit tests for `SkillGapService` and `MatchingService` with mocked collaborators
- [x] Docker hardening: non-root user, container-aware JVM settings and an application healthcheck in Docker Compose
- [x] Demo data: `SEED_DEMO_DATA=true` loads a few jobs and candidates into an empty database
- [x] v1.1: release notes in the README and version bump to 1.1.0

## v1.2

Target: v1.2 by 11 January 2027. Recruiter analytics, interviews, notifications and operational polish on top of v1.1, built top to bottom, each with tests.

### Recruiter dashboard and analytics
- [x] Dashboard summary at `GET /api/v1/dashboard`: jobs by status, the candidate count and applications in each stage across active jobs
- [x] Stage durations: the average time a job's applications spent in each stage, from the status history, at `GET /api/v1/jobs/{jobId}/stage-durations`
- [x] Application trend: applications a job received per day over the last `days` days (default 30)
- [x] Stale applications: open applications with no stage change for `days` days (default 14), oldest first, at `GET /api/v1/applications/stale`
- [ ] Conversion rates: the share of a job's applications that reached each stage

### Candidates
- [ ] Candidate tags: add, remove and list free-form tags on a candidate
- [ ] Candidate list filter by tag
- [ ] Candidate source (referral, job board, careers site, agency, other) recorded on the candidate and filterable
- [ ] Resume keyword search: `resumeQuery` on the candidate list matches words in the resume text
- [ ] CSV export of the candidate list, honouring the list filters
- [ ] Duplicate check: `GET /api/v1/candidates/duplicates` finds existing candidates with the same email or phone digits

### Interviews
- [ ] Interview scheduling: schedule an interview for an application (start time, duration, interviewer, mode) and list its interviews
- [ ] Interviewer conflicts: an interview overlapping another for the same interviewer is refused with `409`
- [ ] Reschedule and cancel interviews; cancelled interviews stay listed with their status
- [ ] Interview feedback: a 1-5 rating, a hire recommendation and comments recorded per interview
- [ ] Upcoming interviews across all applications, filtered by interviewer and date range

### Notifications
- [ ] Notification hook: a pluggable `NotificationSender` called after an application changes stage, with a logging sender by default
- [ ] Stage-change message templates kept in configuration, with placeholders for candidate, job and stage
- [ ] Optional webhook sender: stage-change events POSTed as JSON to `NOTIFICATION_WEBHOOK_URL`, off by default

### AI
- [ ] Prompt templates for the model-backed features kept in configuration, with today's wording as the defaults
- [ ] Batch job embedding: one call embeds every open job that has no embedding yet
- [ ] Minimum score filter (`minScore`) on candidate rankings and their CSV export
- [ ] Job description review: the model lists unclear, missing or exclusionary parts of a job description

### Security and API
- [ ] User list for admins at `GET /api/v1/users`, paged and filterable by role
- [ ] Deactivate and reactivate user accounts; deactivated accounts cannot log in
- [ ] API version header: every `/api/v1` response carries `API-Version`, and unknown `/api/*` versions get a JSON `404`

### Performance and operations
- [ ] Database indexes for application lists by candidate and status, status history by time and audit events by time
- [ ] Integration tests for edge cases: paging past the last page, deleting a job mid-pipeline and restoring it, and stage moves on deleted jobs
- [ ] CI: cache Maven dependencies and upload test reports when a build fails
- [ ] v1.2: release notes in the README and version bump to 1.2.0
