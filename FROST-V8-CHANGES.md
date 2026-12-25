# Hail Frost 1.11.0-frost.8 (43)

- Load launcher icon-pack entries from a compiled `res/xml/appfilter.xml` or `assets/appfilter.xml`, matching attribute names regardless of ordering.
- Match the launch activity first, then a package entry or another known component in the exact same package. Missing icons retain the original app icon.
- Render resource drawables (including vectors) from both drawable and mipmap, and use pack-aware icon caching.
- Refresh the Home and Apps lists after changing the pack, and use the chosen pack in app details and batch selection too.
- Existing grayscale-for-frozen-apps option, scrolling fade, freeze behavior, permissions and application ID remain unchanged. The setting changes icons in Hail, not the phone launcher. Packs that only provide universal masks/overlays without per-app artwork are not supported by this lookup.
- Verification: nine JVM checks for exact activity/package matching, priority, missing entries and package prefix isolation. Build and Android runtime results are reported separately.
