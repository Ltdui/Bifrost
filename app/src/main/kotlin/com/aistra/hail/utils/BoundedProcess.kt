package com.aistra.hail.utils

import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.Executors
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/** Drain both pipes concurrently, cap retained text (not the drain), and bound command runtime. */
internal object BoundedProcess {
    private val slots = Semaphore(4)
    private const val LIMIT = 128 * 1024

    private fun drain(stream: InputStream): String = stream.use {
        val buffer = ByteArray(8192)
        val retained = java.io.ByteArrayOutputStream()
        while (true) {
            val n = it.read(buffer)
            if (n < 0) break
            if (n > 0 && retained.size() < LIMIT)
                retained.write(buffer, 0, minOf(n, LIMIT - retained.size()))
        }
        retained.toString(Charsets.UTF_8.name())
    }

    fun run(command: String, stdout: () -> InputStream, stderr: (() -> InputStream)?,
            stdin: () -> OutputStream, wait: () -> Int, destroy: () -> Unit,
            timeoutMs: Long = 15_000): Pair<Int, String?> {
        if (!slots.tryAcquire()) {
            Thread({ runCatching(destroy) }, "Byfrost-process-abort").apply { isDaemon = true }.start()
            return 1 to "Too many commands"
        }
        val executor = Executors.newFixedThreadPool(4) { task ->
            Thread(task, "Byfrost-command").apply { isDaemon = true }
        }
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs)
        fun <T> await(future: java.util.concurrent.Future<T>): T {
            val remaining = deadline - System.nanoTime()
            if (remaining <= 0) throw TimeoutException()
            return future.get(remaining, TimeUnit.NANOSECONDS)
        }
        return try {
            val output = executor.submit<String> { drain(stdout()) }
            val error = stderr?.let { executor.submit<String> { drain(it()) } }
            val write = executor.submit { stdin().use { it.write(command.toByteArray(Charsets.UTF_8)); it.write('\n'.code) } }
            val exit = executor.submit<Int> { wait() }
            await(write)
            val code = await(exit)
            val out = await(output)
            val err = error?.let { await(it) }.orEmpty()
            code to listOf(out, err).filter { it.isNotBlank() }.joinToString("\n")
        } catch (_: TimeoutException) {
            1 to "Command timed out"
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt(); 1 to "Command interrupted"
        } catch (e: Exception) {
            1 to (e.cause?.message ?: e.message ?: "Command failed")
        } finally {
            // Remote Binder destroy can itself stall. Do not wait for it on the caller.
            Thread({ runCatching(destroy) }, "Byfrost-command-cleanup").apply { isDaemon = true }.start()
            executor.shutdownNow()
            slots.release()
        }
    }
}
