<!--
Sync Impact Report
==================
Version change: 1.0.0 → 1.1.0
Modified principles:
  - V. No Speculative Complexity — the plugin system (`extensions.plugins`)
    is removed as the principle's example of a frozen, no-real-use-case
    subsystem. A concrete use case and phased roadmap now exist at
    `docs/architecture-vision.md` (extensible `Day` types, external `.jar`
    plugin loading via reflection, plugin-contributed UI/config sections).
    The principle's general rule (no speculative complexity, no building
    ahead of the current spec) is unchanged and now explicitly still
    constrains plugin work.
Added sections: none
Removed sections: none
Rationale for MINOR (not PATCH): this is more than a wording fix — it adds
a new operative constraint (plugin work must follow the phased roadmap in
docs/architecture-vision.md, one spec at a time) and a new authoritative
cross-reference, i.e. materially expanded guidance rather than a pure
clarification.
Templates requiring updates:
  - .specify/templates/plan-template.md ................ ✅ no change needed
  - .specify/templates/spec-template.md ................. ✅ no change needed
  - .specify/templates/tasks-template.md ................ ✅ no change needed
  - .specify/templates/checklist-template.md ............ ✅ no change needed
  - .claude/skills/speckit-*.md .......................... ✅ no change needed
    (none of the above reference the plugin-frozen example directly)
Follow-up TODOs: none. First feature spec expected to build on this
amendment is the `Day` model refactor (step 3 of the roadmap in
docs/architecture-vision.md), which should resolve the open questions
listed there (fate of OFFICE_DAY / VERIFIED_OFFICE_DAY).
-->

# Checkin Constitution

## Core Principles

### I. Verify-Then-Advance (NON-NEGOTIABLE)

Every phase, task, or discrete change MUST compile and pass all tests before
the next one begins. At minimum this means `./gradlew assembleDebug` and
`./gradlew test` are green; when the change touches Android-framework-coupled
code (detection strategies, persistence, Activities/Fragments, WorkManager),
`./gradlew connectedAndroidTest` MUST also be green on a connected device or
emulator. "Looks correct" or "compiles" alone is never sufficient to call
work done — do not start the next phase on a red or unverified gate.

**Rationale**: This project is refactored incrementally over many sessions;
without a hard gate, small unverified regressions compound silently across
phases and become far more expensive to isolate later.

### II. Real-Device Verification

Build success and automated tests are necessary but not sufficient for
changes that affect UI rendering, hardware integration (WiFi/geofencing),
background execution (WorkManager), or persistence migrations. Such changes
MUST be exercised on a real device or emulator — via logcat inspection,
screenshots, or manual interaction — before being considered complete.
Prefer instrumented tests over host-JVM mocking frameworks when a change
touches real Android framework classes (`Context`, `SharedPreferences`,
`WifiManager`, etc.), since environment-specific tooling (e.g. Robolectric)
may not be viable on every development machine.

**Rationale**: Two release-blocking bugs in this project (a Room migration
that crashed on real legacy data, and ProGuard stripping reflectively
instantiated classes) were invisible to compilation and unit tests, and were
only caught by running the actual build on a device.

### III. Data Safety First

Any operation that could destroy user data — uninstalling an app with local
state, rewriting a database schema, replacing a signing key that forces
reinstallation — MUST be preceded by a verified, checksummed backup of the
real data, and the corresponding restore or migration path MUST be tested
against a copy of that real data (not only synthetic test fixtures) before
being applied to the user's actual device.

**Rationale**: This app is in daily personal use with real historical
attendance data; the cost of a silent data-loss bug is much higher than the
cost of a backup step.

### IV. Incremental, Scoped Change

Work proceeds in small, independently shippable phases. Each phase owns a
single clear concern (e.g., critical bug fixes, persistence, architecture,
testing, UI polish) and defers unrelated improvements to a later phase
rather than bundling them. When a phase's scope threatens to expand (e.g., a
dependency bump forcing an unrelated SDK upgrade), stop and make the
trade-off explicit rather than silently absorbing it.

**Rationale**: Bundling unrelated changes makes it impossible to isolate
what broke when a gate fails, and makes each change harder to reason about
and review.

### V. No Speculative Complexity

Do not add abstractions, configuration, or dependencies for hypothetical
future needs. Remove dead code, unused dependencies, and unused
abstractions as soon as they are identified. Subsystems without a current
real use case stay frozen — receiving no further investment — until an
actual need justifies resuming work on them. The plugin system
(`extensions.plugins`) is no longer such a subsystem: `docs/architecture-vision.md`
defines a concrete use case for it (extensible `Day` types, external `.jar`
plugin loading, plugin-contributed UI and configuration sections) and a
phased roadmap. Work on it proceeds strictly within that roadmap, one spec
at a time — this principle still forbids building ahead of what the
current spec in that roadmap actually calls for.

**Rationale**: This codebase already carried real cost from exactly this
kind of speculative, half-finished infrastructure (duplicate storage
backends, an unused settings abstraction, dead singletons) that had to be
identified and removed before it could be trusted. Resuming plugin work is
not an exception to that lesson — it is justified only because the use
case is now concrete and documented, and the work is scoped phase-by-phase
rather than open-ended.

## Technology Constraints

- **Language**: Java. Kotlin/Compose migration is explicitly out of scope
  unless a future amendment changes this constraint.
- **Platform floor**: `minSdk` 26; `compileSdk`/`targetSdk` track a recent
  stable Android API level but are bumped deliberately and independently of
  unrelated work, not as a side effect of adding a library.
- **Persistence**: Room is the storage layer; hand-rolled `SQLiteOpenHelper`
  usage is not reintroduced. Schema migrations must preserve existing
  on-device data (see Principle III).
- **Dependency injection**: Hilt is the DI mechanism for newly wired
  components. Pre-existing manual singletons may keep their own
  `getInstance(Context)` pattern where converting them would ripple into
  frozen subsystems (Principle V) — Hilt then wraps them via a module rather
  than forcing an invasive rewrite.
- **Background work**: WorkManager is the mechanism for background/periodic
  work; Workers instantiated via the default reflective `WorkerFactory` must
  keep an explicit ProGuard/R8 keep rule once minification is enabled.

## Development Workflow

- Multi-phase work is tracked explicitly (e.g., via a task list) with one
  task per concern, updated to in-progress/completed as work proceeds — not
  batched silently.
- Each phase ends with the full verification gate from Principle I, and a
  commit whose message documents what changed, why, and what was
  deliberately deferred and why.
- Testing pyramid: pure logic (no Android framework dependency) gets fast
  host-JVM JUnit tests; anything touching Android framework classes gets
  instrumented tests run against a connected device/emulator, scoped so they
  never mutate a real, non-disposable device's data.
- Before any destructive or hard-to-reverse action (uninstall, force-push,
  schema rewrite, signing key change), stop and confirm with the project
  owner rather than proceeding on an earlier, broader approval.

## Governance

This constitution supersedes ad hoc practice for this repository. Amendments
follow the same process as its initial ratification: propose the change,
resolve placeholder/value updates, propagate consistency edits across
dependent templates and skill files, and record the change in a Sync Impact
Report at the top of this file. Version bumps follow semantic versioning:
MAJOR for backward-incompatible principle removals or redefinitions, MINOR
for new principles or materially expanded guidance, PATCH for clarifications
and non-semantic wording fixes. Compliance is reviewed at each phase gate
(Principle I) rather than deferred to a separate audit step.

**Version**: 1.1.0 | **Ratified**: 2026-07-19 | **Last Amended**: 2026-07-25
