"""Verify that App Lock's toolbar/filter rail precedes the scrolling app list."""
from pathlib import Path
p=Path("app/src/main/kotlin/com/aistra/hail/ui/lock/AppLockFragment.kt")
s=p.read_text()
view=s.split("private fun LockRules(",1)[1].split("private fun LockAppRow(",1)[0]
for token in ("Icons.Outlined.Search", "Icons.Outlined.Checklist", "LazyRow(", "FilterChip(", "FocusRequester", "OutlinedTextField", "PendingLock", "AppLockCredentialDialog"):
    assert token in view or token in s, token
assert view.index("LazyRow(") < view.index("LazyColumn("), "categories must be placed before the scrolling list"
assert "confirmation === change" in view and "onVerified" in view, "selection still requires existing credential gate"
print("App Lock pinned header and categories checked: search, selection, chip rail, and guarded writes.")
