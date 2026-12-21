# Event Registration System (SE423L Q1)

[![Java CI Pipeline](https://github.com/Hamid9211/event-registration-system/actions/workflows/maven-ci.yml/badge.svg)](https://github.com/Hamid9211/event-registration-system/actions/workflows/maven-ci.yml)

Repository: https://github.com/Hamid9211/event-registration-system

A university conference lets participants register for several sessions. Registration opens
for everyone at once, so requests are processed concurrently while each session's capacity
is enforced and a registration record is generated for every confirmed seat.

Java 17, Maven, JUnit 5, GitHub Actions.

## Run

```
mvn clean package                                   # compile, 44 tests, executable JAR
java -jar target/event-registration-1.0-SNAPSHOT.jar   # demonstration
```

## Design

| Package | Responsibility |
|---|---|
| `participant` | Participant registration: validation, e-mail normalisation, atomic de-duplication (`ParticipantDirectory`) |
| `session` | Session management: `ConferenceSession` protects its seats with a `ReentrantLock` (`SessionCatalog`) |
| `records` | Registration records: creation, queries, CSV export (`RecordRepository`) |
| `registration` | `RegistrationService` coordinates the three modules through their interfaces |
| `processing` | Producer-consumer: bounded `BlockingQueue`, `ExecutorService` consumer pool, `CompletableFuture` per request |
| `model` | Immutable shared data (`Participant`, `RegistrationRequest`, `RegistrationResult`) |

## Deliverables

| Deliverable | Where |
|---|---|
| Maven project and source code | `pom.xml`, `src/main/java` |
| JUnit tests and results | `src/test/java`, `results/01_test_execution_log.txt`, `results/02_test_summary.txt` |
| Red-Green-Refactor | commits `4d597d8` (RED), `968cb8b` (GREEN), `a951012` (REFACTOR) on `feature/duplicate-registration-tdd`; `results/05_tdd_red_green_refactor.txt` |
| GitHub Actions workflow and runs | `.github/workflows/maven-ci.yml`, `results/07_github_actions_runs.txt`, `screenshots/04_github_actions_runs.png` |
| Code quality (Checkstyle, PMD, SpotBugs) | `results/06_code_quality.txt`; Checkstyle enforced in `mvn package` |
| Branches and commits | `results/08_git_history.txt` |
| Concurrent processing demonstration | `results/03_demo_run_output.txt`, `screenshots/01..02` |
