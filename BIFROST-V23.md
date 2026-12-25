# Bifrost v23: Continuous header

- Home pins the Bifrost wordmark at the top left, next to the existing toolbar actions. The name is no longer repeated inside the scrollable dashboard. During multi-selection the title continues to show the selected count.
- The toolbar and status area share the activity's existing backdrop. Both View and Compose scrolling surfaces fade into the actual background at the top of their viewport, rather than painting a different rectangular color. This covers Home, Freeze, Firewall, App Lock, Settings, and their related panels.
- Glass retains its gray gradient; Material retains its existing plain background. Existing palette choices, layout spacing, swipe behavior, and the v22 Firewall change are retained. No blur, bitmap readback, or off-screen layers were added.
