package com.aistra.hail.utils

fun main() {
    fun run(cmd: String, timeout: Long = 3000): Pair<Int, String?> {
        val process = ProcessBuilder("sh").start()
        return BoundedProcess.run(cmd, { process.inputStream }, { process.errorStream },
            { process.outputStream }, process::waitFor, { process.destroyForcibly() }, timeout)
    }
    val large = run("head -c 300000 /dev/zero; head -c 300000 /dev/zero >&2")
    check(large.first == 0 && large.second!!.length <= 262145)
    check(run("printf hello").second == "hello")
    check(run("exit 7").first == 7)
    val start = System.nanoTime()
    check(run("sleep 5", 100).first != 0)
    check((System.nanoTime() - start) / 1_000_000 < 2000)
    println("5 bounded process drain/timeout cases passed")
}
