# Bifrost v22: All networks

In Firewall, tap the globe in an app row to block both Wi-Fi and cellular data for that app. If only one was blocked, the globe shows a partial state and a tap blocks both. If both were already blocked, tapping the globe allows both. The separate Wi-Fi and mobile-data controls remain. The same control is present in app details and in the batch rule dialog.

Roaming is part of mobile data, not a separate control. An old roaming block is read as a mobile-data block so it cannot silently disappear; any Wi-Fi block on the same app is retained. Older all-network entries are read as both. Changes to the other apps' rules, default firewall state, Shizuku/VPN grants, Freeze and App Lock are not required.

With both Wi-Fi and cellular paths available, the existing firewall still applies the most restrictive possible-path rule; it does not turn off your phone's network radios. The device network and end-to-end firewall behavior must be tested separately from the rule-state tests.
