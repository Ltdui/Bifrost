package com.aistra.hail.firewall

fun main() {
    var n=0
    fun verify(v:Boolean){check(v);n++}
    fun sig(mask:Int):NetworkRuleFingerprint {
        fun bit(i:Int)=mask and (1 shl i) != 0
        return NetworkRuleFingerprint(bit(0),bit(1),bit(2),bit(3),bit(4),bit(5),bit(6),bit(7))
    }
    for (mode in FirewallMode.entries) for (confirmed in listOf(false,true)) for (mask in 0..255) {
        val current=sig(mask)
        val healthy = confirmed && mode in setOf(FirewallMode.SHIZUKU, FirewallMode.VPN, FirewallMode.NO_RULES)
        verify(reconcileCapabilityEvent(null,current,mode,confirmed))
        verify(reconcileCapabilityEvent(current,current,mode,confirmed) == !healthy)
        // Every individual relevant capability change must go through.
        for (i in 0..7) verify(reconcileCapabilityEvent(current,sig(mask xor (1 shl i)),mode,confirmed))
    }
    for (from in listOf(null)+FirewallMode.entries) for (to in FirewallMode.entries)
        verify(refreshFirewallNotification(from,to)==(from!=to))
    println("$n firewall relevant-event, failed-backend and notification deduplication cases passed")
}
