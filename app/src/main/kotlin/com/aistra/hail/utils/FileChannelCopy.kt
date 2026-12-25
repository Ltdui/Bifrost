package com.aistra.hail.utils

import java.io.EOFException
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/** Expected size is captured once; a truncated source or zero progress fails, never spins. */
internal fun copyChannelExactly(source: FileChannel, out: FileChannel, size: Long = source.size()) {
    require(size >= 0)
    var left = size
    while (left > 0) {
        val offset = size - left
        val moved = source.transferTo(offset, left, out)
        if (moved > 0) {
            left -= moved
        } else {
            val buffer = ByteBuffer.allocate(minOf(left, 64 * 1024L).toInt())
            val read = source.read(buffer, offset)
            if (read <= 0) throw EOFException("Source ended before copy completed")
            buffer.flip()
            while (buffer.hasRemaining()) {
                if (out.write(buffer) <= 0) throw IOException("No progress writing output")
            }
            left -= read
        }
    }
}
