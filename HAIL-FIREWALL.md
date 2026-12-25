# Hail Frost Firewall v10 (1.11.0-frost.10)

The floating capsule and wide-screen rail both have a dedicated Firewall destination. Hail, Apps, Settings and About still work as before. The Firewall screen uses theme-matched readable text, rounded headings, toolbar Search and Firewall Settings, All/User/System, Internet, Allowed/Blocked filters, compact app rows, and Frozen markers.

Each eligible app has separate saved Wi-Fi, mobile data and roaming controls. Android's per-UID firewall and the local drop tunnel apply the resulting deny list to the app, not to individual packets on multiple interfaces. On supported phones the active transport determines which rule applies. If multiple usable paths are visible, or the path is unknown, the most restrictive configured rule wins. A prior combined Block is interpreted as Block on all three if updating in place. Core Android UIDs, shared app UIDs, and apps without Internet permission are not presented as independently blockable.

Firewall Settings retains Auto mode, VPN consent and fallback. Auto prefers a supported, authorized Android 13+ Shizuku backend on the primary user. Local VPN filters selected apps' IPv4 and IPv6 packets on-device without an external server. Do not run two firewalls at the same time. Freeze and Unfreeze are unaffected. If Firewall is left on, the receiver reapplies saved rules after Android boot completion and profile unlock. This is not an early-boot kill switch.

The main app remains `com.aistra.hail`. With `-PfrostFirewallPreview=true`, the evaluation APK uses the side-by-side `com.aistra.hail.firewallpreview2` package and launcher label Hail Firewall v10. Since this signing environment does not have the v9 preview key, the new evaluation APK does not replace v9 and will not automatically inherit its data, rules or permissions.

Hail GPL-3.0-or-later attribution is in LICENSE. Rounded Nunito font license is under app/src/main/assets/Nunito-OFL.txt. Network permission/backend behavior follows the upstream de1984 references without bundling a separate app.

Run `python3 verification/check_firewall.py`, `python3 verification/check_firewall_tab.py`, and `python3 verification/verify_frost.py` for static checks. JVM boot and network policy cases are in verification. Device testing must verify actual network switches and reboot separately.
