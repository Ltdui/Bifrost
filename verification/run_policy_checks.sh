#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")/.."
L=applock/src/main/java/dev/pranav/applock
F=app/src/main/kotlin/com/aistra/hail/firewall/FirewallModel.kt
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
"${KOTLINC:-kotlinc}" -no-reflect -d "$out/haillock.jar" \
  "$L/data/manager/AutoBackendPolicy.kt" "$L/data/repository/BackendImplementation.kt" \
  "$L/data/repository/RelockPolicy.kt" "$L/features/lockscreen/ui/PinAttemptPolicy.kt" \
  "$F" app/src/main/kotlin/com/aistra/hail/ui/home/QuickFreezePolicy.kt verification/{AutoBackendPolicyTest,RelockPolicyTest,PinAttemptPolicyTest,FirewallCases,NetworkPathCases,FirewallBatchCases,QuickFreezeCases}.kt
for k in dev.pranav.applock.data.manager.AutoBackendPolicyTestKt \
   dev.pranav.applock.data.repository.RelockPolicyTestKt \
   dev.pranav.applock.features.lockscreen.ui.PinAttemptPolicyTestKt \
   com.aistra.hail.firewall.FirewallCasesKt com.aistra.hail.firewall.NetworkPathCasesKt com.aistra.hail.firewall.FirewallBatchCasesKt com.aistra.hail.ui.home.QuickFreezeCasesKt; do
   "${KOTLIN:-kotlin}" -classpath "$out/haillock.jar" "$k"
done
python3 verification/check_suite.py
