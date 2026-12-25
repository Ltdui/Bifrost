# Bifrost v15
Bifrost is the new display name of this existing preview. It retains the v14 preview's application ID and signing identity so it can be updated in-place.

- The App Lock navigation tab shows the rule list immediately after initial credential enrollment. Viewing or selecting apps does not prompt for a PIN.
- Adding or removing a lock rule requires a fresh confirmation of the current App Lock credential. A multi-app change prompts once for that batch. The per-app control and master switch likewise do not write before correct verification. Canceling or backgrounding discards the pending change.
- The protected-launch shortcut UI is removed from App Lock. Existing Android launcher shortcuts are not deleted. The secure launch path used internally for already locked apps remains, and the ordinary PIN-first lock screen has not changed.
- The launcher mark is a native vector adaptive icon: an original prismatic light-beam graphic inspired by the Bifrost concept, plus a monochrome layer for supported themed launchers. Home's hero has matching Freeze, App Lock and Firewall glyphs.
- Freeze/Firewall rules and App Lock data have no migration.

See the build and verification report for executed checks and runtime limitations.
