# Byfrost Stable 74 — modified files

Compared byte-for-byte to the Stable 73 source archive: 18 modified files, 8 added files (including documentation), no deleted source files. The archive contains 565 files; no signing credentials, raw trace, or build cache.

## Modified
- **app/build.gradle.kts** — Version 74 and launcher label; same package and signing setup.
- **app/src/main/kotlin/com/aistra/hail/firewall/FirewallPrefs.kt** — Atomic combined transport update; presentation-only enforcement snapshot with policy matching; serialized writes.
- **app/src/main/kotlin/com/aistra/hail/firewall/HailFirewallService.kt** — Publish confirmed target snapshot only after existing successful apply; clear on unknown/revoke. Enforcement logic unchanged.
- **app/src/main/kotlin/com/aistra/hail/ui/apps/AppsAdapter.kt** — One ListAdapter; stable IDs, recycled holder ownership, bitmask feature payloads and per-control state; lazy checkbox retained.
- **app/src/main/kotlin/com/aistra/hail/ui/apps/AppsFragment.kt** — Unified controls, lifecycle-scoped actions, verified Lock requests, network detail and batch dialogs, dashboard filters, search/filter restoration.
- **app/src/main/kotlin/com/aistra/hail/ui/apps/AppsViewModel.kt** — Shared catalogue, combined rule snapshot, incremental rule projection and backend status; background filtering and IO.
- **app/src/main/kotlin/com/aistra/hail/ui/apps/FrostFreezeHeader.kt** — Apps header, scrollable filter chips, column icons and service-status labels.
- **app/src/main/kotlin/com/aistra/hail/ui/main/MainActivity.kt** — Three primary routes, legacy shortcuts mapped to filters, same capsule and handoff; old saved-state graph migration.
- **app/src/main/profiles/baseline-prof.txt** — Update manually authored app profile hints for unified route.
- **app/src/main/res/layout/item_apps.xml** — Replace state badge with three 48dp feature icons; retain original rounded card and lazy checkbox.
- **app/src/main/res/menu/nav_main.xml** — Only Home/Apps/Settings rail items.
- **app/src/main/res/navigation/mobile_navigation.xml** — Remove separate Firewall/Lock destinations.
- **app/src/main/res/values-land/integers.xml** — Landscape Apps rows use one column for aligned control headers.
- **verification/DEVICE-PERFORMANCE.md** — Device-only comparison and regression procedure.
- **verification/FrostSwipeCases.kt** — Three primary route gesture policy tests.
- **verification/RouteHandoffTest.kt** — Six directed pairs and rapid route interruption tests.
- **verification/check_suite.py** — Three-tab static contract while retaining original protection checks.
- **verification/macrobenchmark/src/main/kotlin/com/aistra/hail/benchmark/NavigationBenchmark.kt** — Updated three-tab Macrobenchmark journeys.

## Added
- **app/src/main/kotlin/com/aistra/hail/ui/apps/UnifiedControlView.kt** — Fixed 48dp lightweight icon control; per-adapter theme palette, circular ripple + spring.
- **app/src/main/kotlin/com/aistra/hail/ui/apps/UnifiedOperations.kt** — Live freeze/readback and lock eligibility on IO; package exclusion and mode guard.
- **app/src/main/kotlin/com/aistra/hail/ui/apps/UnifiedRowPolicy.kt** — Pure filter, projection-reuse and epoch authorization policy.
- **app/src/main/res/values/unified_apps.xml** — New labels and compatibility ID aliases (not primary routes).
- **verification/UnifiedRowPolicyTest.kt** — 284 host checks of independent states, projection reuse and epoch guards.
- **verification/check_unified_apps.py** — Static graph, controls, partial update, auth and security byte-comparison checks.
- **BYFROST-74-UNIFIED.md** — Performance and regression report.
- **V74-MODIFIED-FILES.md** — This manifest.

Security modules, backup format, app manager/whitelist, installed-app cache, icon cache, root navigation motion implementation and original dashboard layout remain byte-identical. The firewall service and preference code have narrowly scoped reporting/atomic-edit changes; no enforcement algorithm or preference schema was replaced.
