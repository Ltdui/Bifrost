# Byfrost Stable 75 — App Lock layout and verified trace comparison

## বাংলা সারাংশ
আপনার Moto G73 (Android 14)-এর Stable 74 trace বিশ্লেষণ করে দেখা যায় Stable 72-এর
তুলনায় সামগ্রিক P95 frame time 18.221 ms থেকে 10.267 ms, jank-tagged frame 48.14%
থেকে 30.49%, deadline overrun 12.97% থেকে 5.76%। তবে screen switching-এর আশপাশের
300 ms window-তে এখনও 77.63% jank-tagged frame; P95 26.229 ms। **তাই navigation এখনও
মসৃণ নয়, যদিও বড় RecyclerView inflation bottleneck অনেক কমেছে।** দুই capture-এ
স্ক্রিন/scroll অনুপাত এবং সময় আলাদা, তাই controlled benchmark নয়। Stable 73-এর
আলাদা trace নেই। Stable 75-এর ডিভাইস ফলাফল পরবর্তী capture ছাড়া নিশ্চিত নয়।

Stable 75-এ Apps-এর তিনটি column icon শিরোনামের পাশে, App Lock-এর ছবি-অনুপ্রাণিত
নতুন layout, আগের palette ও theme অক্ষত; performance fix-এ cached Home/Apps
presentation আগে প্রস্তুত করা, duplicate projection আটকানো, dashboard intrinsic
measure বাদ দেওয়া এবং operation-specific progress feedback যুক্ত করা হয়েছে।

## 1. Evidence and method
Official Perfetto Trace Processor v60.0 (94182a3dc). User-authorized
Drive file of 60,355,728 bytes; SHA-256
5c93083a76ff733edaf622ac6e2d8eb73020065d6daea92daa3cfc5d0624e69a.
Recorded on 25 Dec 2026 at approximately 16:57 local time. The preceding
screenshot shows the Stable 74 three-tab UI and installed label. Trace
contains the exact app process com.aistra.hail.freezehold.stable72 and one
MainActivity surface; package_list has no versionCode row, so version attribution
comes from the user context and screenshot, not trace package metadata.

Same SQL and frame-selection method as the earlier direct Drive Stable 72 trace
(19.229 seconds, 725 complete unique surface tokens). The separate 82 MiB
regular ChatGPT trace is a different artifact and is not substituted. Stable 74
capture is 23.615 seconds and 1,302 complete, unique actual surface tokens.
Each of 1,302 pairs has exactly one expected deadline. Union of 300 ms windows
after Bifrost:primary-navigation marker start. There are 16 such markers in
Stable 74 and 20 in Stable 72. Different routes and interaction mixes, so
use proportions and comparable windows as evidence, not causal claims.
Import health: Stable 74 has 21,382 systrace parse failures and 58 ftrace setup
errors; previous Stable 72 had 15,338 systrace parse failures. Some low-level
events are unavailable; complete FrameTimeline pairs remain valid.

## 2. Actual before/after observations
| Metric | Stable 72 | Stable 74 | Stable 75 |
|---|---:|---:|---:|
| Complete app-surface tokens | 725 | 1,302 | unmeasured |
| Trace duration | 19.229 s | 23.615 s | unmeasured |
| Actual frame P50 | 5.924 ms | 6.208 ms | unmeasured |
| Actual frame P95 | 18.221 ms | 10.267 ms | unmeasured |
| Actual frame P99 | 45.376 ms | 30.920 ms | unmeasured |
| Max actual frame | 75.078 ms | 52.465 ms | unmeasured |
| Jank-tagged | 349/725 (48.14%) | 397/1,302 (30.49%) | unmeasured |
| Buffer Stuffing including overlap | 318 (43.86%) | 361 (27.73%) | unmeasured |
| App Deadline Missed including overlap | 31 (4.28%) | 33 (2.53%) | unmeasured |
| Actual finish after paired expected end | 94 (12.97%) | 75 (5.76%) | unmeasured |
| Paired overrun P95 | +15.099 ms | +2.179 ms | unmeasured |
| Paired overrun P99 | +56.959 ms | +31.400 ms | unmeasured |
| Navigation-window frame P95 | 19.785 ms | 26.229 ms | unmeasured |
| Navigation-window frame P99 | 64.809 ms | 41.255 ms | unmeasured |
| Navigation-window jank-tagged | 292/413 (70.70%) | 229/295 (77.63%) | unmeasured |
| Navigation-window App Deadline Missed | 29/413 (7.02%) | 27/295 (9.15%) | unmeasured |
| Other-window jank-tagged | 57/312 (18.27%) | 168/1,007 (16.68%) | unmeasured |
| Navigation-window RV OnLayout P95 | 50.092 ms | 17.258 ms | unmeasured |
| RV CreateView inside navigation windows | 79 / 20 markers | 8 / 16 markers | unmeasured |

Overall P95 fell 43.65%; P99 fell 31.86%; jank tags fell 17.65 percentage
points. Navigation P95 and jank-tag proportion became worse, even as the
worst-tail P99 and row inflation improved. No Stable 73 measurements exist.
At Stable 74, 62 of 75 positive overruns occur within the navigation windows;
nav P95 overrun +30.784 ms, outside P95 −1.887 ms. 37 actual frames have
on_time_finish=0, including 4 not labeled App Deadline Missed; do not equate
jank categories, on-time flags and overrun. 392 frames are Late Present;
359 Buffer Stuffing-only, 31 App Deadline Missed-only, 2 both, 5 Prediction
Error, 905 None. Buffer Stuffing often occurs after on-time application work
and is not automatically a CPU deadline miss or an actual dropped-frame count.
The expected display interval mode is 8.3 ms (1,321 samples), also 11.1 ms and
multiples. Android chooses refresh. 8.33 ms is the nominal 120 Hz period,
not necessarily the app's 12 ms expected pipeline deadline. No ≥700 ms actual
frame durations appear; a frame trace alone does not prove no visible blank
frames or frozen content. No GPU utilization or battery-duration measurement.

## 3. Remaining bottleneck and targeted changes
Stable 74 main Choreographer#doFrame P95/P99: 4.470/32.518 ms, max 50.289 ms;
RenderThread DrawFrame P95/P99: 6.318/9.034 ms, max 20.831 ms. Linked
App Deadline Missed-only frames (31) have main-thread P95 39.205 ms and
RenderThread P95 9.527 ms. The longest main frame has traversal 49.872 ms,
with measure 15.076 ms, layout 14.705 ms, AndroidOwner:onMeasure 13.910 ms,
RV OnLayout 11.663 ms, no RV CreateView. Several similar frames have Compose
measure 13–15 ms with no row creation. A separate slow frame contains
AndroidOwner:onMeasure 21.094 ms. This points to main layout/measurement,
not merely animation duration. Some nested RV OnLayout and Compose
AndroidOwner:onMeasure paths are consistent with the Home ViewPager/
RecyclerView dashboard; trace does not label every route precisely. The
absence of complete row creation slices for some frames is not proof of
zero allocations with parse errors. Current primary dispatch P95 is 1.920 ms
and route-ready P95 .766 ms; the router dispatch itself is not the dominant
long slice. The 278.861 ms catalog scan (one) and 22 icon decodes
(P95 29.038 ms) were marked, but these operations already run off the main
thread; the trace does not establish them as the main bottleneck.

Implemented targeted source-level fixes:
1. Home warm presentation seeded before attaching RecyclerView adapters, so
   the first dashboard measurement can use cached rows/counts instead of
   rendering placeholder content then replacing it. Warm dashboard status
   updated when matching live status completes, not saved from an older rule set.
2. Coalesce identical STARTED/RESUMED projection requests; a changed catalog,
   input, filter/query/mode or selection supersedes work. Reuse matching
   completed presentation; keep original live auto-freeze reconciliation,
   never use UI cache as authorization. Search cache bound to the same
   catalog snapshot. Avoid submitting unchanged lists, while tracking the
   latest submitted list rather than comparing only the committed adapter list.
3. Seed the Home grid span before first layout, remove the dashboard intrinsic
   height pass and use a shared minimum tile height with natural expansion
   for long text. Cache formatted counts across identical recompositions and
   collect live firewall mode only while that dashboard is RESUMED.
   The rounded dashboard and color roles remain; large/long text may naturally
   expand one tile rather than trigger an intrinsic second layout.
4. Pre-submit an available Apps projection before the first view layout, maintain
   existing bounded Activity pool, stable keys, payloads, icon and catalog
   caches. No extra timer, no fixed refresh rate. Existing generation-qualified
   pre-draw handoff, saved nav state, opaque entry and 180 ms motion retained.
   A physical trace is required to establish actual improvement and visible
   blank-frame behavior.
5. Place the three legend icons beside Apps title, eliminate separate legend row;
   cap the firewall status at two lines while the Settings action remains
   separately laid out. Package names use one line with middle ellipsis; full
   package name remains in app data/details. Three existing 48dp controls remain.
6. Feature-specific, paint-only progress indicator on busy controls; animate
   only one single-app action and respect system animation setting; static
   batch indicator to avoid a group of animated views. Other features'
   confirmed colors aren't optimistically changed. Existing actual freeze
   readback and firewall saved-vs-applied distinction remain.

## 4. App Lock reference implementation
User supplied current dark screen and a generated reference with large lock
badge, sans-serif heading, rounded app identity row with icon/name/verification
caption/shield, protection note, masked PIN dots, wide pill digit keypad, and
fingerprint action at the bottom. They explicitly instructed to preserve existing
colors, themes and settings. Existing LockPromptBackdrop, theme, dynamic color,
light/dark, glass and original keypad color roles are unchanged. The visual
reference doesn't identify a font file; use native sans-serif with similar
weight and spacing, not a hardcoded new font or screenshot. New geometry is
responsive, minimum 48dp target, vertical scroll only as needed for constrained
height, larger font or landscape. Fingerprint appears only when the original
biometric setting permits; management PIN confirmations explicitly never show
it. Existing input session, automatic/manual unlock policy, PIN validation,
wrong-PIN handling, pattern/password flows, secure window, authentication
activity, unlock timing and all enforcement services remain unchanged.
New dots have four placeholders without forcing a four-digit PIN: entered
length expands up to eight visible dots with additional count, never digits.
The existing short entrance animation and original press colors/feedback are
retained. Device-side visual comparison, clipping and authentication must still
be tested; layout math checks are not screenshot rendering.

## 5. Host regression results, before device validation
- 128 geometry scenarios across compact/portrait/landscape dimensions,
  48dp keypad minimum and width bounds; 16 Home projection decisions
  incl. stale-job supersession. 13 Home grid checks.
- 284 unified filter/projection/auth-epoch cases; 6 directed navigation
  pairs, 100 interrupted sequences, 10 readiness checks, 13 route motion,
  26 drag offset, 25 swipe policy, 9 latest-tab coalescing checks.
- 13 catalogue refresh/single-flight/retry and 13 bounded projection cache
  tests, 9 icon pack cases, 25 backup schema/round-trip tests.
- Existing PIN/relock, all 16 backend readiness combinations, 10 boot/package,
  42 network/rule migration, 22 firewall batch, five quick-freeze and 20
  managed hold/short-tap cases.
- Static comparison: 211 protected cache, motion, navigation, App Lock service,
  firewall and persistence files byte-identical to v74; unchanged authentication
  Activity and input/submit logic / keypad palette in the small visual change.
- Existing private overlay, PIN dialog and backup exclusions pass static suite
  checks. No connected physical Android device or emulator: no claims of
  confirmed runtime security flows, 120 FPS, <1% jank, or zero visible blank
  frames. Test the new PIN screen, cancellation/incorrect PIN, enabled/disabled
  fingerprint, theme, large font, lock/unlock, firewall traffic and Shizuku
  freeze on disposable apps first. Maintain backup and install as update.

## 6. Follow-up capture for the user
After upgrading without uninstalling, record the same 20–30 seconds of
Home → Apps → Settings → Home, repeat rapidly and scroll Apps separately,
same phone/display mode/animation settings, font, theme, app inventory and
battery/temperature. Do not include real PIN entry in shared traces. Send
restricted Drive link. No need to downgrade Stable 74. Repeat comparison
using verification/perfetto_summary.sql, perfetto_navigation.sql,
perfetto_layout.sql, perfetto_rv.sql and perfetto_focused.sql. Compare the same
300 ms windows, sample counts, exact app surface and deadline matches.

## 7. Release verification
- Gradle 9.5.1, JDK 21, unchanged AGP 9.2.1/SDK 37.2; pinned Gradle ZIP
  checksum verified. No new dependency.
- BUILD SUCCESSFUL in 12m 27s (200 executed tasks): Kotlin/Java compilation,
  release fatal lint, R8 minification and resource shrinking. Existing SDK
  compatibility warning remains; runtime device certification not claimed.
- Package com.aistra.hail.freezehold.stable72, versionCode 75,
  application label Byfrost Stable 75, min SDK 26, target SDK 36.
  Version name 1.11.0-frost.28-hold.2-touch.1-backup.1-perf.1-motion.1-cache.1-ready.1-render.1-trace.1-unified.1-locklayout.1.
- Four ABIs retained: arm64-v8a, armeabi-v7a, x86, x86_64.
- Signature verified with APK Signature Scheme v2, RSA 3072. Certificate SHA-256
  988e6d5d15e52a9d8020c526d6634e68e3bc9e0a1c2974853bee2526d0199ab7,
  exact Stable 74 signing certificate. 16 KB alignment passed.
- SHA-256 2f3c9193a1d1f7543931b0825a2c9622cb35ab75252096dca69fa0b8b4ec876b.
  APK 7,178,118 bytes (6.846 MiB), 14,324 bytes larger than Stable 74
  (0.200%); artifact size is not a speed measurement.
- Baseline profile 11,085 bytes, metadata 1,261 bytes, normal production
  profileable shell=false, opt-in diagnostics preserved.
- Shrunk APK binary XML inspected: 3 primary tabs, 3 unified controls and
  revised package ellipsis; new fingerprint and masked-PIN state strings
  are present. Actual device pixels and behavior require phone validation.
- Install over Stable 74 directly, no uninstall. Existing package and
  certificate match; upgrade acceptance and retained data on the phone
  remain device-side tests. Private signing key remains saved separately;
  no signing credentials, raw trace or build artifacts are in source ZIP.
