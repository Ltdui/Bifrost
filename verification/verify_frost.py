"""Static regression checks for the Frost v1 source; not Android runtime tests."""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET
import re

root = Path(__file__).resolve().parents[1]
app = root / "app"
res = app / "src/main/res"
code = app / "src/main/kotlin/com/aistra/hail"
android = "{http://schemas.android.com/apk/res/android}"
auto = "{http://schemas.android.com/apk/res-auto}"

def colors(path):
    return {n.attrib["name"].removeprefix("md_theme_"): n.text
            for n in ET.parse(path).getroot().findall("color")}

def luma(h):
    rgb = [int(h[i:i+2], 16) / 255 for i in (1, 3, 5)]
    linear = [v / 12.92 if v <= .04045 else ((v + .055) / 1.055) ** 2.4 for v in rgb]
    return sum(v * w for v, w in zip(linear, (.2126,.7152,.0722)))

class FrostChecks(unittest.TestCase):
    def test_xml_parse(self):
        for p in res.rglob("*.xml"):
            with self.subTest(path=str(p.relative_to(res))): ET.parse(p)

    def test_nav_layout_and_inset(self):
        nav = next(n for n in ET.parse(res/"layout/activity_main.xml").getroot()
                   if n.get(android+"id") == "@+id/bottom_nav")
        self.assertEqual(nav.get(android+"layout_height"), "66dp")
        self.assertEqual(nav.get(auto+"layout_constraintWidth_percent"), "0.88")
        self.assertEqual(ET.parse(res/"drawable/hail_board_capsule.xml").getroot()
                         .find("corners").get(android+"radius"), "33dp")
        self.assertIn("marginRelative(isRtl, start = true, end = true, bottom = true)",
                      (code/"ui/main/MainActivity.kt").read_text())

    def test_capsule_overlays_content_instead_of_reserving_a_band(self):
        view = ET.parse(res/"layout/activity_main.xml").getroot()
        host = view.find("include")
        self.assertEqual(host.get(auto+"layout_constraintBottom_toBottomOf"), "parent")
        self.assertIsNone(host.get(auto+"layout_constraintBottom_toTopOf"))
        nav = next(n for n in view if n.get(android+"id") == "@+id/bottom_nav")
        self.assertGreater(list(view).index(nav), list(view).index(host))
        for file in ("ui/apps/AppsFragment.kt", "ui/home/PagerFragment.kt"):
            source = (code/file).read_text()
            self.assertIn("clipToPadding = false", source)
            method = "homeFreezeScrollClearance()" if file.endswith("PagerFragment.kt") else "frostScrollClearance()"
            self.assertIn(method, source)
        self.assertIn("homeFreezeScrollClearance(): Int = frostScrollClearance() + dp(72)",
                      (code/"ui/main/MainActivity.kt").read_text())
        for file in ("ui/settings/SettingsFragment.kt", "ui/about/AboutFragment.kt", "ui/frost/FrostDetails.kt"):
            self.assertIn("frostBottomContentSpace()", (code/file).read_text())

    def test_top_surface_and_heading_are_shared(self):
        activity = (code/"ui/main/MainActivity.kt").read_text()
        theme = (code/"ui/theme/Theme.kt").read_text()
        self.assertIn("root.background = backdrop.background()", activity)
        self.assertIn("appbar.background = null", activity)
        self.assertIn("appBarMain.toolbar.background = null", activity)
        self.assertIn("appbar.statusBarForeground = null", activity)
        self.assertIn("else roleScheme.copy(background = sharedCanvas, surface = sharedCanvas)", theme)
        self.assertIn("TextAppearance_Hail_FrostToolbarTitle", activity)
        freeze = (code/"ui/apps/FrostFreezeHeader.kt").read_text()
        self.assertIn("androidx.compose.ui.platform.ComposeView", (res/"layout/fragment_apps.xml").read_text())
        self.assertIn("Surface(color = frostPageColor()", freeze)
        self.assertIn("fontFamily = firewallHeadFont, fontWeight = FontWeight.ExtraBold", freeze)

    def test_dashboard_omits_recent_and_labels_managed_apps_with_theme(self):
        dashboard = (code/"ui/home/FrostDashboard.kt").read_text()
        pager = (code/"ui/home/PagerFragment.kt").read_text()
        self.assertNotIn("frost_recent_apps", dashboard)
        self.assertNotIn("FrostRecents", dashboard + pager)
        heading = dashboard.split("R.string.frost_managed_apps", 1)[1].split("else Text", 1)[0]
        self.assertIn("color = c.onSurface", heading)
        for theme in [colors(res/"values-night/colors.xml"), colors(res/"values/colors.xml")]:
            a, b = sorted([luma(theme["onSurface"]), luma(theme["surface"])])
            self.assertGreaterEqual((b + .05) / (a + .05), 4.5)

    def test_top_fade_is_theme_matched_and_only_after_scroll(self):
        fade = (code/"ui/main/FrostScrollFade.kt").read_text()
        self.assertIn("if (!parent.canScrollVertically(-1)) return", fade)
        self.assertIn("if (height > 0f && progress > 0f)", fade)
        self.assertIn("scrollDistancePx() / (height", fade)
        self.assertIn("parent.computeVerticalScrollOffset() / (height", fade)
        self.assertIn("backdrop?.band(localTop, height, hostHeight)", fade)
        self.assertIn("backdrop?.band(viewport.top, height, viewport.hostHeight)", fade)
        self.assertIn("MaterialTheme.colorScheme.background", fade)
        self.assertIn("R.attr.colorSurface", fade)
        self.assertIn("drawContent()", fade)
        for file in ("ui/apps/AppsFragment.kt","ui/home/PagerFragment.kt"):
            self.assertIn("addFrostTopScrollFade()", (code/file).read_text())
        for file in ("ui/settings/SettingsFragment.kt","ui/about/AboutFragment.kt","ui/frost/FrostDetails.kt", "ui/lock/AppLockFragment.kt", "firewall/FirewallFragment.kt"):
            self.assertIn(".frostTopScrollFade {", (code/file).read_text())

    def test_home_wordmark_is_pinned_and_not_duplicated(self):
        activity = (code/"ui/main/MainActivity.kt").read_text()
        pager = (code/"ui/home/PagerFragment.kt").read_text()
        dashboard = (code/"ui/home/FrostDashboard.kt").read_text()
        self.assertIn("R.id.nav_home -> R.style.TextAppearance_Hail_BifrostToolbarTitle", activity)
        self.assertIn("else getString(R.string.app_name)", pager.split("private fun updateBarTitle()")[1].split("}", 1)[0])
        self.assertIn("R.string.msg_selected", pager.split("private fun updateBarTitle()")[1].split("}", 1)[0])
        self.assertNotIn("Text(stringResource(R.string.app_name)", dashboard)
        self.assertIn("R.string.frost_frozen_apps", dashboard)

    def test_all_routes(self):
        routes = ET.parse(res/"navigation/mobile_navigation.xml").getroot()
        self.assertEqual({n.get(android+"id").split("/")[-1] for n in routes},
                         {"nav_home","nav_apps","nav_firewall","nav_app_lock","nav_settings","nav_about","nav_app_details","nav_batch_actions"})

    def test_shipped_app_compatibility(self):
        g = (app/"build.gradle.kts").read_text()
        self.assertIn('holdPreview -> "com.aistra.hail.freezehold.stable72"', g)
        self.assertRegex(g,r'minSdk\s*=\s*26\b')
        self.assertIn("isMinifyEnabled = true",g)
        self.assertIn("isShrinkResources = true",g)

    def test_frost_dark_palette_and_contrast(self):
        dark = colors(res/"values-night/colors.xml")
        for key, value in dict(background="#111318", primary="#B5C7F4", onPrimary="#0B1020",
                               surfaceContainer="#202630", surfaceContainerHigh="#303846",
                               onPrimaryContainer="#BCE2FF", onSecondaryContainer="#C0DDB9",
                               error="#F28B82", onSurface="#E3E7EF", onSurfaceVariant="#BFC6D2").items():
            self.assertEqual(dark[key].upper(), value)
        for theme in [dark, colors(res/"values/colors.xml")]:
            for fg,bg in [("onSurface","background"),("onSurface","surfaceContainer"),
                          ("onSurfaceVariant","surfaceContainer"),("onSurface","surfaceContainerHigh"),
                          ("onPrimary","primary"),("onPrimaryContainer","primaryContainer"),
                          ("onSecondaryContainer","secondaryContainer")]:
                with self.subTest(fg=fg,bg=bg):
                    a,b=sorted([luma(theme[fg]), luma(theme[bg])])
                    self.assertGreaterEqual((b+.05)/(a+.05), 4.5)

    def test_one_tap_freeze_preserves_unfreeze_confirmation(self):
        s = (code/"ui/home/PagerFragment.kt").read_text()
        quick = s.split("private fun freezeNonWhitelistedManaged",1)[1].split("private fun runManagedAction",1)[0]
        for token in ["HailData.checkedList", "isQuickFreezeTarget(entry.packageName, ownPackage, entry.whitelisted", "setListFrozen(true, targets, quick = true)"]:
            self.assertIn(token, quick)
        self.assertNotIn("MaterialAlertDialogBuilder", quick)
        other = s.split("private fun runManagedAction",1)[1].split("private fun showFrostBatch",1)[0]
        self.assertIn("freezeNonWhitelistedManaged()", other)
        self.assertIn("setPositiveButton(R.string.action_unfreeze_all)", other)
        self.assertIn("setListFrozen(false, targets)", other)

    def test_frost_navigation_inputs_and_motion(self):
        code_text = (code/"ui/main/MainActivity.kt").read_text()
        for token in ["topMargin = dp(3)", "MotionEvent.ACTION_CANCEL", "setRestoreState(true)",
                      "ANIMATOR_DURATION_SCALE", "Type.systemGestures()", "frostSwipeTarget"]:
            self.assertIn(token, code_text)
        self.assertIn("setEnterAnim(0).setExitAnim(0).setPopEnterAnim(0).setPopExitAnim(0)", code_text)
        self.assertIn("pageFragments.primaryNavigationFragment !== fragment", code_text)
        self.assertIn("FrostNavMotion.springStep", (code/"ui/main/FrostPageSlide.kt").read_text())
        self.assertIn("translationX = 0f", (code/"ui/main/FrostPageSlide.kt").read_text())
        self.assertNotIn("R.anim.frost_exit", code_text)
        self.assertNotIn("R.anim.frost_enter", code_text)

    def test_quick_settings_one_shot_is_not_marked_active(self):
        tile = (code/"services/QSTileService.kt").read_text()
        self.assertIn("HailData.tileAction == HailData.AUTO_FREEZE_AFTER_LOCK && HailData.autoFreezeAfterLock", tile)
        self.assertIn("Tile.STATE_ACTIVE else Tile.STATE_INACTIVE", tile)
        self.assertIn("HailApi.ACTION_FREEZE_ALL", tile)

    def test_wallpaper_color_preference_shared_between_ui_stacks(self):
        self.assertIn("BifrostPalette.enabled(this)", (code/"ui/main/MainActivity.kt").read_text())
        self.assertIn("bifrostWallpaperScheme(darkTheme)", (code/"ui/theme/Theme.kt").read_text())
        self.assertIn("defaultValue = BifrostPalette.DEFAULT",
                      (code/"ui/settings/SettingsFragment.kt").read_text())

if __name__ == "__main__":
    unittest.main(verbosity=2)
