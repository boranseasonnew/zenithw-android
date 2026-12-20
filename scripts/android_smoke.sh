#!/usr/bin/env bash
set -euo pipefail
mkdir -p smoke-results
find smoke-results -type f -delete
MODE="${1:-full}"
trap 'adb logcat -d > smoke-results/logcat.txt; adb pull /sdcard/Android/data/space.zenithw.app.stable/files/smoke-ui smoke-results/ || true' EXIT
# CI shares the signed app and test APK from the same Gradle invocation.
if [[ -z "${GITHUB_ACTIONS:-}" ]]; then
  ./gradlew --no-daemon :app:assembleReleaseAndroidTest
fi
# The current host adb can stall streaming an APK to the API 24 package manager.
# Use push-based installation and bound adb commands so failures retain diagnostics.
timeout 60 adb wait-for-device
timeout 60 adb shell pm path android | grep -q '^package:'
timeout 180 adb install --no-streaming -r app/build/outputs/apk/release/app-x86_64-release.apk
TEST_APK="$(find app/build/outputs/apk/androidTest/release -name '*.apk' -print -quit)"
test -n "$TEST_APK"
timeout 180 adb install --no-streaming -r "$TEST_APK"
PACKAGE="space.zenithw.app.stable"
TEST_PACKAGE="$PACKAGE.test"
FAILED_TESTS=()
run_test() {
  if adb shell am instrument -w -r -e class "space.zenithw.app.${2:-ReleaseSmokeTest}#$1" \
    "$TEST_PACKAGE/androidx.test.runner.AndroidJUnitRunner" | tee "smoke-results/$1.txt" \
    && grep -q 'OK (1 test)' "smoke-results/$1.txt"; then
    return 0
  fi
  FAILED_TESTS+=("${2:-ReleaseSmokeTest}#$1")
  echo "FAILED: ${FAILED_TESTS[-1]} (continuing to collect independent test results)"
}
require_all_tests_passed() {
  if [ "${#FAILED_TESTS[@]}" -gt 0 ]; then
    printf 'FAILED TEST: %s\n' "${FAILED_TESTS[@]}"
    return 1
  fi
}
run_test nativeBrowserTransportMetadataDownloadTlsAndCancellation BrowserTransportTest
run_test livePornhubNetworkComparison LivePornhubProbeTest
run_test saveSettings
adb shell am force-stop "$PACKAGE"
run_test restoreSettings
if [ "$MODE" != "engine-only" ]; then
  run_test accessibilityLabelMatcherHandlesEmptyMergedFieldsExactly
  run_test languages
  run_test settingsCategories
  run_test settingsKeepsScrollWhenReturningFromCategory
  run_test singleMediaPlaylistSelection
  run_test bulkLinkDraft
  run_test bulkWorkspace
  run_test sealWorkspaceControls
  run_test remuxConvertAndProfilesOpenSeparately
  run_test hotfixHomeSettingsAndAbout
  for method in cachedPreviewAndSubtitlesUseRealLocalTransfer dottedVideoDownloadsThroughTheQueueAndPublishesReadableMedia unrelatedProfileDoesNotChangeTheCachedAnonymousDownload downloadJoinsAnExtractionAlreadyInProgress optionalSubtitle429WarnsAndSubtitleOnlyFails removedSelectedSessionStopsBeforeSourceRequest cachedMedia403RefreshesTheSourceOnlyOnce networkBackoffDoesNotBlockNextJobOrRetryMissingSession cancelledJobCannotEnterPublication aFreeSlotWakesCapacityWaitWithoutWaitingForFailureBackoff; do
    run_test "$method" DownloadRecoveryTest
  done
  for method in metadataOffersRealFormatsAndSubtitleLanguages privacyRetainsActiveQueueAndClearsPerMediaDefaults configurationIsAvailableWithoutWaitingForExtraction requestHonorsAudioFormatClipAndNetworkOptions; do
    run_test "$method" SealFlowTest
  done
  for method in extractedArtworkAndDurationSurviveHistoryReload cookieRequestUsesCapturedBrowserAgentAndAllowsExplicitOverride selectedCookieProfileOnlyAppliesToMatchingHosts updateAssetUsesExactOfficialPathSizeAndDigest selectedSessionIsIncludedDuringMetadataExtraction singleVideoWithPlaylistDefaultStaysOnHomeAndQueuesOneItem privateArtworkIsResizedAndCanBeReadAfterRecreatingTheStore; do
    run_test "$method" DownloadRegressionTest
  done
  for method in completePasteOpensPanelWithoutNetworkOrLosingOptions latestOfFiveLinksWinsAndUserChoicesSurvive timingLogsContainNoMetadataOrCredentials concurrentIdenticalRequestsShareOneExtraction cancellationAndInvalidInputHaveExplicitStates; do
    run_test "$method" MetadataOptimizationTest
  done
  for method in repeatAnalyzeAndStaleDismissPreserveNewPanel selectingSessionKeepsTheOpenPanelAndCurrentChoices completedCardsDisappearButFailuresAndActiveDownloadsRemain archivedVideoIsSkippedWithoutAttemptingPublication; do
    run_test "$method" MetadataOptimizationTest
  done
  for method in backwardsCompatibleRecordsAndNewQueueFields duplicatesRespectQualityAndClipSettings backupExcludesSecretsAndRejectsMaliciousSchema restorePreservesHistoryAndAppliesMatchingFavorites chapterMetadataComesFromSource sourceProfilesNeverCaptureSessions storageGuardProtectsActiveAndUnknownFiles queueSchedulingIsUniqueAndPausePersists shareIntentsDeduplicateWithoutAutomaticallyDownloading realLocalAudioConversionAndOriginalPreservation; do
    run_test "$method" FeatureReleaseTest
  done
  run_test videoRemuxTrimAnimationSubtitlesAndCancellation LocalMediaToolsTest
  run_test captureHomeDownloadCard
fi
for method in realFormatsCacheAvoidsNetworkAndPreservesQueryIdentity cancellationUnblocksReplacementAndDoesNotLeaveWorkerBusy sourceFailureRetainsRuntimeAndPlaylistCacheAvoidsAnotherRequest; do
  run_test "$method" MetadataOptimizationTest
done
# These two suites use local fixtures. Keep the restart tests below isolated.
run_suite() {
  local suite="$1" expected="$2"
  if adb shell am instrument -w -r -e class "space.zenithw.app.$suite" \
    "$TEST_PACKAGE/androidx.test.runner.AndroidJUnitRunner" | tee "smoke-results/$suite.txt" \
    && grep -Fq "OK ($expected tests)" "smoke-results/$suite.txt"; then
    return 0
  fi
  FAILED_TESTS+=("$suite")
  echo "FAILED: $suite (expected $expected tests)"
}
run_suite EngineArchiveTest 5
run_suite EngineUpdateSourceTest 8
run_test updateChannels
run_test saveNightlyEngineForRestart
adb shell am force-stop "$PACKAGE"
run_test restoreNightlyEngineAfterRestart
if [ "$MODE" = "engine-only" ]; then
  require_all_tests_passed
  echo 'PASS: engine archive, live updates, settings and nightly restart persistence'
  exit 0
fi
adb shell am force-stop "$PACKAGE"
adb shell am start -W -n "$PACKAGE/space.zenithw.app.MainActivity"
sleep 2
adb exec-out screencap -p > smoke-results/home.png
adb shell uiautomator dump /sdcard/zenith-ui.xml
adb pull /sdcard/zenith-ui.xml smoke-results/home.xml
python3 - <<'PY'
from pathlib import Path
import xml.etree.ElementTree as ET
nodes=list(ET.parse('smoke-results/home.xml').getroot().iter('node'))
labels=[node.get('text','') or node.get('content-desc','') for node in nodes]
for label in ('Zenith','Yapıştır','İndir','Ayarlar','Diğer'):
    assert label in labels, (label,labels)
for slogan in ('Bir bağlantı.', 'Hepsi senin.', 'DAHA AZ ADIM','Bağlantını getir.','Video, ses ve oynatma listelerini cihazında indir.'):
    assert not any(slogan in label for label in labels), labels
import re
bounds=lambda node: list(map(int,re.findall(r'\d+',node.get('bounds',''))))
url=next(node for node in nodes if node.get('class')=='android.widget.EditText')
logo=next(node for node in nodes if node.get('text')=='Zenith')
root_bounds=bounds(nodes[0])
y=bounds(url)
ratio=(y[1]+y[3])/2/root_bounds[3]
assert .20<ratio<.60, ('Link field should leave space for recent downloads',ratio)
assert bounds(logo)[3]<=y[1], 'Title must stay above the link field'
gear=bounds(next(node for node in nodes if node.get('content-desc')=='Ayarlar'))
assert gear[0]>root_bounds[2]*.65 and gear[3]<=y[1], 'Settings must stay at top right'
print('PASS: five languages, persistence and home navigation on Android 13; URL ratio',ratio)
PY
require_all_tests_passed
