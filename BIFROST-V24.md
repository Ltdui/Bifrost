# Bifrost v24: Headers move with the list

The reference recording shows the main toolbar moving up and out with the list while the system indicators remain visible. This version adds that behavior to Home, Freeze, Firewall, App Lock, and Settings. The header comes back with the reverse scroll. The shared Glass/Material backdrop continues behind the heading and the content fades into it at the top.

Home initially shows the rounded Bifrost wordmark next to the original toolbar actions. It moves with the header during scroll rather than staying pinned. Search and selection keep their controls visible; the regular scroll behavior returns after exiting those modes. The bottom navigation and PIN prompt are unchanged. The About heading naturally scrolls with its content.

Native pages use the existing Material AppBar scroll behavior. Compose list headers consume only vertical scroll and use the gesture's actual displacement rather than a separate animation. No new dependency or live blur was added. The previous Firewall All networks and wallpaper-color changes remain.
