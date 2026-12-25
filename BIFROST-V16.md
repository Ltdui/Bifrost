# Bifrost v16
- The **Freeze all** tile on Home now applies immediately, with no additional confirmation dialog.
- Home adds a snowflake button above the lower-right side of the navigation pill. It applies the same one-tap action to the currently active, non-whitelisted **managed apps**, across the managed list. It never includes this app, missing apps, or already-frozen apps.
- The floating button is hidden outside Home and while searching or multi-selecting; the Home list has extra bottom scroll space so it does not hide the final row.
- The **Unfreeze all** tile still asks for confirmation. Existing permission and backend checks are unchanged. Existing menus and Quick Settings tiles are unchanged. App Lock enforcement and Firewall rules are unchanged.
- This preview keeps the same package ID and signing identity as v15.

## App Lock confirmation
When a PIN is configured, changing a lock rule or turning the master switch on or off now uses the same full-screen keypad and backdrop as the protected-app PIN prompt. Opening the App Lock tab itself still does not ask for a PIN. Cancel/back leaves the pending rule unchanged. The credential and backend policies, normal protected-app unlock flow, and optional biometric behavior are unchanged. Confirming a settings change still requires the configured credential, not biometric authentication.

## App Lock header
The configured App Lock list has a fixed Bifrost header like Firewall: Search opens the text field, Select opens selection tools, and the category chips scroll horizontally. The categories are specific to App Lock, and scrolling the list does not move the header. Pending PIN confirmation and the underlying lock rules are unchanged.
