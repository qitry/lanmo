// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

/**
 * 生成不压缩（stored）的 ZIP 归档，三端通用。备份里都是文本，体积不是首要考虑；
 * 这样不需要依赖 JVM 的 java.util.zip，网页端也能直接生成。
 */
internal fun buildZip(entries: List<Pair<String, ByteArray>>): ByteArray {
    val out = ByteWriter()
    val central = ByteWriter()
    var offset = 0
    for ((name, data) in entries) {
        val nameBytes = name.encodeToByteArray()
        val crc = crc32(data)
        out.writeU32(0x04034b50L)
        out.writeU16(20)
        out.writeU16(0x0800) // UTF-8 文件名
        out.writeU16(0) // stored
        out.writeU16(0)
        out.writeU16(0)
        out.writeU32(crc)
        out.writeU32(data.size.toLong())
        out.writeU32(data.size.toLong())
        out.writeU16(nameBytes.size)
        out.writeU16(0)
        out.writeBytes(nameBytes)
        out.writeBytes(data)

        central.writeU32(0x02014b50L)
        central.writeU16(20)
        central.writeU16(20)
        central.writeU16(0x0800)
        central.writeU16(0)
        central.writeU16(0)
        central.writeU16(0)
        central.writeU32(crc)
        central.writeU32(data.size.toLong())
        central.writeU32(data.size.toLong())
        central.writeU16(nameBytes.size)
        central.writeU16(0)
        central.writeU16(0)
        central.writeU16(0)
        central.writeU16(0)
        central.writeU32(0)
        central.writeU32(offset.toLong())
        central.writeBytes(nameBytes)
        offset += 30 + nameBytes.size + data.size
    }
    val centralBytes = central.toByteArray()
    out.writeBytes(centralBytes)
    out.writeU32(0x06054b50L)
    out.writeU16(0)
    out.writeU16(0)
    out.writeU16(entries.size)
    out.writeU16(entries.size)
    out.writeU32(centralBytes.size.toLong())
    out.writeU32(offset.toLong())
    out.writeU16(0)
    return out.toByteArray()
}

private class ByteWriter {
    private var buffer = ByteArray(256)
    private var size = 0

    private fun ensure(extra: Int) {
        if (size + extra <= buffer.size) return
        var capacity = buffer.size
        while (capacity < size + extra) capacity *= 2
        buffer = buffer.copyOf(capacity)
    }

    fun writeU16(value: Int) {
        ensure(2)
        buffer[size++] = (value and 0xFF).toByte()
        buffer[size++] = ((value ushr 8) and 0xFF).toByte()
    }

    fun writeU32(value: Long) {
        ensure(4)
        buffer[size++] = (value and 0xFF).toByte()
        buffer[size++] = ((value ushr 8) and 0xFF).toByte()
        buffer[size++] = ((value ushr 16) and 0xFF).toByte()
        buffer[size++] = ((value ushr 24) and 0xFF).toByte()
    }

    fun writeBytes(bytes: ByteArray) {
        ensure(bytes.size)
        bytes.copyInto(buffer, size)
        size += bytes.size
    }

    fun toByteArray(): ByteArray = buffer.copyOf(size)
}

private val CrcTable: IntArray by lazy {
    IntArray(256) { index ->
        var value = index
        repeat(8) {
            value = if (value and 1 != 0) (value ushr 1) xor 0xEDB88320.toInt() else value ushr 1
        }
        value
    }
}

internal fun crc32(data: ByteArray): Long {
    var crc = 0xFFFFFFFFL
    for (byte in data) {
        crc = (crc ushr 8) xor (CrcTable[((crc xor byte.toLong()) and 0xFF).toInt()].toLong() and 0xFFFFFFFFL)
    }
    return crc xor 0xFFFFFFFFL
}

private const val Base64Alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

/** 标准 Base64 编码，网页端把备份字节转成 data URL 时用。 */
internal fun encodeBase64(bytes: ByteArray): String {
    if (bytes.isEmpty()) return ""
    val out = StringBuilder((bytes.size + 2) / 3 * 4)
    var i = 0
    while (i < bytes.size) {
        val b0 = bytes[i].toInt() and 0xFF
        val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xFF else 0
        val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xFF else 0
        out.append(Base64Alphabet[b0 ushr 2])
        out.append(Base64Alphabet[((b0 and 3) shl 4) or (b1 ushr 4)])
        out.append(if (i + 1 < bytes.size) Base64Alphabet[((b1 and 15) shl 2) or (b2 ushr 6)] else '=')
        out.append(if (i + 2 < bytes.size) Base64Alphabet[b2 and 63] else '=')
        i += 3
    }
    return out.toString()
}

/** 标准 Base64 解码，忽略空白，非法字符时返回 null。 */
internal fun decodeBase64(text: String): ByteArray? {
    val clean = text.filterNot { it.isWhitespace() }
    if (clean.length % 4 == 1) return null
    val out = ByteArray(clean.length / 4 * 3 + 2)
    var outLen = 0
    var buffer = 0
    var bits = 0
    for (char in clean) {
        val value = when (char) {
            in 'A'..'Z' -> char - 'A'
            in 'a'..'z' -> char - 'a' + 26
            in '0'..'9' -> char - '0' + 52
            '+', '-' -> 62
            '/', '_' -> 63
            '=' -> break
            else -> return null
        }
        buffer = (buffer shl 6) or value
        bits += 6
        if (bits >= 8) {
            bits -= 8
            out[outLen++] = ((buffer shr bits) and 0xFF).toByte()
        }
    }
    return out.copyOf(outLen)
}
