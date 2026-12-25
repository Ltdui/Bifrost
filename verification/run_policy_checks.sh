#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")/.."
A=app/src/main/kotlin/com/aistra/hail
L=applock/src/main/java/dev/pranav/applock
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
lib=${BYFROST_GRADLE_LIB:-}
if [ -z "$lib" ]; then
  echo 'Run ./gradlew verifyPolicy, or set BYFROST_GRADLE_LIB to the pinned Gradle lib folder.' >&2
  exit 2
fi
J="${JAVA_HOME:?JAVA_HOME required}/bin/java"
stdlib=$(find "$lib" -maxdepth 1 -name 'kotlin-stdlib-[0-9]*.jar' -print -quit)
"$J" -Xmx512m -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -classpath "$stdlib" -d "$out/policies.jar" \
 "$L/data/manager/AutoBackendPolicy.kt" "$L/services/MonitorPowerPolicy.kt" "$L/data/repository/BackendImplementation.kt" "$L/data/repository/RelockPolicy.kt" "$L/data/repository/CredentialThrottle.kt" "$L/features/lockscreen/ui/PinAttemptPolicy.kt" "$L/features/lockscreen/ui/PinPromptLayoutPolicy.kt" "$L/features/lockscreen/ui/LockBadgeShapePolicy.kt" "$L/features/lockscreen/ui/FinalPinFeedbackPolicy.kt" \
 "$A/firewall/FirewallModel.kt" "$A/firewall/FirewallEventPolicy.kt" "$A/ui/home/QuickFreezePolicy.kt" "$A/ui/home/HomeGridPolicy.kt" "$A/ui/main/RouteHandoff.kt" "$A/ui/main/FrostNavMotion.kt" "$A/ui/main/FrostPresentationPolicy.kt" "$A/ui/main/LatestTabRequest.kt" "$A/ui/main/FrostSwipePolicy.kt" "$A/ui/main/FrostHeaderScrollPolicy.kt" "$A/utils/ProjectionCache.kt" "$A/utils/CatalogRefreshPolicy.kt" "$A/backup/BackupFormat.kt" "$A/utils/IconPackIndex.kt" "$A/ui/apps/UnifiedRowPolicy.kt" "$A/ui/apps/FilterRailPolicy.kt" "$A/utils/BoundedProcess.kt" "$A/utils/FileChannelCopy.kt" \
 "$A/ui/motion/FrostMotion.kt" lockintro/src/main/java/dev/pranav/appintro/motion/SpringPressTokens.kt \
 verification/{AutoBackendPolicyTest,MonitorPowerCases,RelockPolicyTest,PinAttemptPolicyTest,PinPromptLayoutCases,LockBadgeShapeCases,FinalPinFeedbackCases,FirewallCases,FirewallEventCases,NetworkPathCases,FirewallBatchCases,QuickFreezeCases,ManagedHoldFreezeCases,HomeGridPolicyTest,HomeProjectionCases,RouteHandoffTest,FrostNavMotionTest,BackSeekCases,FrostPresentationCases,FrostSwipeCases,FrostHeaderScrollCases,SettingsScrollCases,LatestTabRequestTest,ProjectionCacheTest,CatalogRefreshPolicyTest,BackupFormatTest,IconPackCases,UnifiedRowPolicyTest,FrostMotionTest,BatchHeaderCases,SectionPolicyCases,StateGlyphCases,FilterRailCases,SecurityPolicyCases,BoundedProcessCases,FileCopyCases}.kt
for klass in dev.pranav.applock.data.manager.AutoBackendPolicyTestKt dev.pranav.applock.services.MonitorPowerCasesKt dev.pranav.applock.data.repository.{RelockPolicyTestKt,SecurityPolicyCasesKt} dev.pranav.applock.features.lockscreen.ui.{PinAttemptPolicyTestKt,PinPromptLayoutCasesKt,LockBadgeShapeCasesKt,FinalPinFeedbackCasesKt} com.aistra.hail.firewall.{FirewallCasesKt,FirewallEventCasesKt,NetworkPathCasesKt,FirewallBatchCasesKt} com.aistra.hail.ui.home.{QuickFreezeCasesKt,ManagedHoldFreezeCasesKt,HomeGridPolicyTestKt,HomeProjectionCasesKt} com.aistra.hail.ui.main.{RouteHandoffTestKt,FrostNavMotionTestKt,BackSeekCasesKt,FrostPresentationCasesKt,FrostSwipeCasesKt,FrostHeaderScrollCasesKt,SettingsScrollCasesKt,LatestTabRequestTestKt} com.aistra.hail.utils.{ProjectionCacheTestKt,CatalogRefreshPolicyTestKt,IconPackCasesKt,BoundedProcessCasesKt,FileCopyCasesKt} com.aistra.hail.backup.BackupFormatTestKt com.aistra.hail.ui.apps.{UnifiedRowPolicyTestKt,BatchHeaderCasesKt,SectionPolicyCasesKt,StateGlyphCasesKt} com.aistra.hail.ui.motion.FrostMotionTestKt; do
  "$J" -cp "$out/policies.jar:$lib/*" "$klass"
done
python3 verification/check_suite.py
python3 verification/verify_frost.py
python3 verification/check_v81_security.py

python3 verification/check_v82_header_visibility.py

python3 verification/check_v83_sections.py

python3 verification/check_v84_clean_ui.py

python3 verification/check_v85_state_icons.py

python3 verification/check_v86_power.py
