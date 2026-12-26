// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import java.io.File
import java.util.Calendar

internal fun nowMillis(): Long = System.currentTimeMillis()

internal fun formatUpdatedTime(millis: Long, now: Long): String {
    val target = Calendar.getInstance().apply { timeInMillis = millis }
    val current = Calendar.getInstance().apply { timeInMillis = now }
    val sameYear = target.get(Calendar.YEAR) == current.get(Calendar.YEAR)
    val sameDay = sameYear && target.get(Calendar.DAY_OF_YEAR) == current.get(Calendar.DAY_OF_YEAR)
    val yesterday = sameYear && run {
        val previous = current.clone() as Calendar
        previous.add(Calendar.DAY_OF_YEAR, -1)
        target.get(Calendar.YEAR) == previous.get(Calendar.YEAR) &&
            target.get(Calendar.DAY_OF_YEAR) == previous.get(Calendar.DAY_OF_YEAR)
    }
    val hour = target.get(Calendar.HOUR_OF_DAY).toString().padStart(2, '0')
    val minute = target.get(Calendar.MINUTE).toString().padStart(2, '0')
    val month = target.get(Calendar.MONTH) + 1
    val day = target.get(Calendar.DAY_OF_MONTH)
    return when {
        sameDay -> "今天 $hour:$minute"
        yesterday -> "昨天 $hour:$minute"
        sameYear -> "${month}月${day}日"
        else -> "${target.get(Calendar.YEAR)}年${month}月${day}日"
    }
}

internal fun timestampForFileName(millis: Long): String {
    val calendar = Calendar.getInstance().apply { timeInMillis = millis }
    fun Int.twoDigits(): String = toString().padStart(2, '0')
    val month = (calendar.get(Calendar.MONTH) + 1).twoDigits()
    val day = calendar.get(Calendar.DAY_OF_MONTH).twoDigits()
    val hour = calendar.get(Calendar.HOUR_OF_DAY).twoDigits()
    val minute = calendar.get(Calendar.MINUTE).twoDigits()
    val second = calendar.get(Calendar.SECOND).twoDigits()
    return "${calendar.get(Calendar.YEAR)}$month$day-$hour$minute$second"
}

/** 安卓与桌面端共用的文件存储：先写临时文件再改名，避免写到一半退出损坏文稿。 */
internal class FileWriterStore(private val directory: File) : WriterStore {
    override fun read(name: String): String? {
        val file = File(directory, name)
        if (!file.isFile) return null
        return runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
    }

    override fun write(name: String, value: String) {
        runCatching {
            directory.mkdirs()
            val target = File(directory, name)
            val temp = File(directory, "$name.tmp")
            temp.writeText(value, Charsets.UTF_8)
            if (!temp.renameTo(target)) {
                target.writeText(value, Charsets.UTF_8)
                temp.delete()
            }
        }
    }
}
