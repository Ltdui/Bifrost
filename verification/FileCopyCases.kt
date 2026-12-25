package com.aistra.hail.utils
import java.nio.file.Files
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption
import java.io.EOFException

fun main() {
    val folder = Files.createTempDirectory("byfrost-copy-test")
    try {
        val source = folder.resolve("source")
        val target = folder.resolve("target")
        val data = ByteArray(73_000) { (it % 251).toByte() }
        Files.write(source, data)
        FileChannel.open(source).use { i ->
            FileChannel.open(target, StandardOpenOption.CREATE, StandardOpenOption.WRITE).use { o ->
                copyChannelExactly(i, o)
            }
        }
        check(Files.readAllBytes(target).contentEquals(data))
        Files.write(source, byteArrayOf(1, 2, 3))
        FileChannel.open(source).use { i ->
            FileChannel.open(target, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE).use { o ->
                check(runCatching { copyChannelExactly(i, o, 10) }.exceptionOrNull() is EOFException)
            }
        }
        println("2 file copy cases passed (large exact copy and truncated source fails without hanging)")
    } finally { folder.toFile().deleteRecursively() }
}
