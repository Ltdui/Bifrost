"""Static integration checks for the gesture/fragment boundary (not timing tests)."""
from pathlib import Path
src = (Path(__file__).resolve().parents[1] /
       'app/src/main/kotlin/com/aistra/hail/ui/main/MainActivity.kt').read_text()
motion = (Path(__file__).resolve().parents[1] /
          'app/src/main/kotlin/com/aistra/hail/ui/main/FrostPageSlide.kt').read_text()
down = src.split('MotionEvent.ACTION_DOWN ->', 1)[1].split('MotionEvent.ACTION_POINTER_DOWN', 1)[0]
move = src.split('MotionEvent.ACTION_MOVE ->', 1)[1].split('MotionEvent.ACTION_UP ->', 1)[0]
assert 'hasHorizontalGesture' not in down
assert 'hasHorizontalGesture(mainContent, x, y)' in move
assert 'view is ComposeView' in src and 'view is HorizontalScrollView' in src
assert 'cancel.action = MotionEvent.ACTION_CANCEL' in move
assert 'withFadeThrough(movingLeft)' in src
assert 'navigatePrimary(tabIds[target], dx < 0, swipe = true)' in src
assert 'navigatePrimary(id, movingLeft)' in src
assert 'setRestoreState(true)' in src and 'setPopUpTo(hostNavController.graph.findStartDestination().id, false, true)' in src
assert 'FrostPageSlide { pageFragments.primaryNavigationFragment as? FrostMotionFragment }' in src
assert 'Bitmap.createBitmap' not in motion and 'host.overlay' not in motion and 'Canvas(' not in motion
assert 'if (!dragging) return' in motion
assert 'if (begin)' in motion and 'FrostNavMotion.dragOffset' in motion
assert 'pageSlide?.commit()' in src and 'pageSlide?.clear()' in src
fragment = (Path(__file__).resolve().parents[1] / 'app/src/main/kotlin/com/aistra/hail/ui/main/FrostMotionFragment.kt').read_text()
assert 'onCreateAnimator' in fragment and 'View.TRANSLATION_X' in fragment and 'View.ALPHA' in fragment
assert 'routeMotion?.cancel()' in fragment and 'FrostNavMotion.springStep' in fragment
assert 'ValueAnimator.areAnimatorsEnabled()' in fragment
print('PASS Swipe hit-testing, control priority, stationary navigation, and outgoing-layer cleanup')

code = Path(__file__).resolve().parents[1] / 'app/src/main/kotlin/com/aistra/hail'
firewall = (code / 'firewall/FirewallFragment.kt').read_text()
lock = (code / 'ui/lock/AppLockFragment.kt').read_text()
compose = (code / 'ui/main/FrostComposeSwipe.kt').read_text()
assert 'frostComposeSwipe(host, R.id.nav_firewall, enabled = !batchDialog)' in firewall
assert lock.count('frostComposeSwipe(host, R.id.nav_app_lock') == 2
assert 'enabled = confirmation == null' in lock
assert 'WindowInsets.systemGestures' in compose
assert 'PointerEventPass.Final' in compose
assert 'if (change.isConsumed && moved && !claimed) break' in compose
assert 'if (claimed && moved) change.consume()' in compose
assert 'activity.beginFrostSwipe(destination, delta.x)' in compose
assert 'if (claimed && !committed) activity.cancelFrostSwipe()' in compose
assert 'activity.completeFrostSwipe(destination,' in compose
guard = src.split('internal fun canStartFrostSwipe', 1)[1].split('internal fun completeFrostSwipe', 1)[0]
assert all(x in guard for x in ('destination in tabIds', 'currentDestination?.id == destination', '!touchExploration()', 'Type.ime()'))
print('PASS Firewall and both App Lock screens use guarded Compose swipe navigation')
