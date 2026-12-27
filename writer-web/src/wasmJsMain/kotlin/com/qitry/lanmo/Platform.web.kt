// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import kotlinx.browser.localStorage
import org.jetbrains.skia.Image
import ui.feice.mochi.platform.readBundledResource

internal val supportsWallpaperColors: Boolean = false

internal val supportsFolderMode: Boolean = false

internal fun decodeImageBytes(bytes: ByteArray): ImageBitmap? =
    runCatching { Image.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull()

private fun variableFamily(name: String, vararg weights: Int): FontFamily = FontFamily(
    weights.map { weight ->
        Font(
            identity = "$name-$weight",
            getData = { readBundledResource("files/font/$name.ttf") },
            weight = FontWeight(weight),
            variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
        )
    },
)

private val webHarmony by lazy {
    FontFamily(
        Font(
            identity = "harmonyos-regular",
            getData = { readBundledResource("files/font/harmonyos_regular.ttf") },
            weight = FontWeight.Normal,
        ),
        Font(
            identity = "harmonyos-bold",
            getData = { readBundledResource("files/font/harmonyos_bold.ttf") },
            weight = FontWeight.Bold,
        ),
    )
}

private val webSerif by lazy { variableFamily("noto_serif", 400, 700) }

private val webMono by lazy {
    FontFamily(
        Font(
            identity = "noto_mono",
            getData = { readBundledResource("files/font/noto_mono.otf") },
        ),
    )
}

@Composable
internal fun rememberWriterFonts(): WriterFonts = remember {
    WriterFonts(
        harmony = webHarmony,
        system = FontFamily.Default,
        serif = webSerif,
        mono = webMono,
    )
}

private fun pickMarkdownFile(onPicked: (String?, String?) -> Unit) {
    js(
        """(() => {
            const input = document.createElement('input');
            input.type = 'file';
            input.accept = '.md,.markdown,.txt,text/markdown,text/plain';
            input.style.display = 'none';
            input.onchange = () => {
                const file = input.files && input.files[0];
                if (!file) { onPicked(null, null); input.remove(); return; }
                const reader = new FileReader();
                reader.onload = () => { onPicked(file.name, String(reader.result || '')); input.remove(); };
                reader.onerror = () => { onPicked(null, null); input.remove(); };
                reader.readAsText(file, 'utf-8');
            };
            document.body.appendChild(input);
            input.click();
        })()""",
    )
}

@Composable
internal fun LanMoBackHandler(
    enabled: Boolean = true,
    onProgress: (Float) -> Unit = {},
    onBack: () -> Unit,
) {
    androidx.compose.ui.backhandler.BackHandler(enabled, onBack)
}

@Composable
internal fun rememberMarkdownFilePicker(onPicked: (String?, String?) -> Unit): () -> Unit {
    val currentOnPicked by rememberUpdatedState(onPicked)
    return remember { { pickMarkdownFile { name, content -> currentOnPicked(name, content) } } }
}

private fun fetchBytesBase64(url: String): String? = js(
    """(() => {
        try {
            const x = new XMLHttpRequest();
            x.open('GET', url, false);
            x.overrideMimeType('text/plain; charset=x-user-defined');
            x.send();
            if (x.status >= 200 && x.status < 300) {
                const s = x.responseText;
                const bytes = new Uint8Array(s.length);
                for (let i = 0; i < s.length; i++) bytes[i] = s.charCodeAt(i) & 0xff;
                let bin = '';
                const chunk = 0x8000;
                for (let i = 0; i < bytes.length; i += chunk) {
                    bin += String.fromCharCode.apply(null, bytes.subarray(i, i + chunk));
                }
                return btoa(bin);
            }
        } catch (e) {}
        return null;
    })()""",
)

private fun wallClock(): Double = js("Date.now()")

internal fun nowMillis(): Long = wallClock().toLong()

private fun datePart(time: Double, index: Int): Double = js(
    "(() => { const d = new Date(time); return [d.getFullYear(), d.getMonth() + 1, d.getDate(), d.getHours(), d.getMinutes(), d.getSeconds()][index]; })()",
)

private fun dateField(millis: Long, index: Int): Int = datePart(millis.toDouble(), index).toInt()

internal fun formatUpdatedTime(millis: Long, now: Long): String {
    val year = dateField(millis, 0)
    val month = dateField(millis, 1)
    val day = dateField(millis, 2)
    val hour = dateField(millis, 3).toString().padStart(2, '0')
    val minute = dateField(millis, 4).toString().padStart(2, '0')
    val currentYear = dateField(now, 0)
    val currentMonth = dateField(now, 1)
    val currentDay = dateField(now, 2)
    val yesterday = now - 86_400_000L
    val sameYear = year == currentYear
    val sameDay = sameYear && month == currentMonth && day == currentDay
    val isYesterday = sameYear && month == dateField(yesterday, 1) && day == dateField(yesterday, 2)
    return when {
        sameDay -> "今天 $hour:$minute"
        isYesterday -> "昨天 $hour:$minute"
        sameYear -> "${month}月${day}日"
        else -> "${year}年${month}月${day}日"
    }
}

internal fun timestampForFileName(millis: Long): String {
    fun Int.twoDigits(): String = toString().padStart(2, '0')
    val year = dateField(millis, 0)
    val month = dateField(millis, 1).twoDigits()
    val day = dateField(millis, 2).twoDigits()
    val hour = dateField(millis, 3).twoDigits()
    val minute = dateField(millis, 4).twoDigits()
    val second = dateField(millis, 5).twoDigits()
    return "$year$month$day-$hour$minute$second"
}

private fun clipboardWrite(text: String): Boolean =
    js("navigator.clipboard ? (navigator.clipboard.writeText(text).catch(() => {}), true) : false")

private fun downloadMarkdown(fileName: String, content: String): Boolean = js(
    """(() => {
        try {
            const blob = new Blob([content], { type: 'text/markdown;charset=utf-8' });
            const url = URL.createObjectURL(blob);
            const a = document.createElement('a');
            a.href = url;
            a.download = fileName;
            document.body.appendChild(a);
            a.click();
            a.remove();
            setTimeout(() => URL.revokeObjectURL(url), 1000);
            return true;
        } catch (e) {
            return false;
        }
    })()""",
)

@Composable
internal fun rememberFolderPicker(onPicked: (String?) -> Unit): () -> Unit = remember { { onPicked(null) } }

internal fun openFolderStore(reference: String): FolderStore? = null

@Composable
internal fun rememberWriterStore(): WriterStore = remember { WebWriterStore() }

private class WebWriterStore : WriterStore {
    override fun read(name: String): String? = runCatching { localStorage.getItem("lanmo.$name") }.getOrNull()

    override fun write(name: String, value: String) {
        localStorage.setItem("lanmo.$name", value)
    }
}

@Composable
internal fun rememberWriterPlatform(): WriterPlatform = remember { WebWriterPlatform() }

private fun downloadBytes(fileName: String, base64: String, mime: String): Boolean = js(
    """(() => {
        try {
            const bin = atob(base64);
            const bytes = new Uint8Array(bin.length);
            for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
            const blob = new Blob([bytes], { type: mime });
            const url = URL.createObjectURL(blob);
            const a = document.createElement('a');
            a.href = url;
            a.download = fileName;
            document.body.appendChild(a);
            a.click();
            a.remove();
            setTimeout(() => URL.revokeObjectURL(url), 1000);
            return true;
        } catch (e) {
            return false;
        }
    })()""",
)

private class WebWriterPlatform : WriterPlatform {
    override val versionName: String = LanMoVersion

    override fun copyText(text: String): Boolean = clipboardWrite(text)

    override fun exportMarkdown(fileName: String, content: String): ExportResult =
        if (downloadMarkdown(fileName, content)) ExportResult.Saved else ExportResult.Failed

    override fun saveBackup(fileName: String, bytes: ByteArray): ExportResult =
        if (downloadBytes(fileName, encodeBase64(bytes), "application/zip")) ExportResult.Saved else ExportResult.Failed

    override suspend fun fetchBytes(url: String): ByteArray? =
        runCatching { fetchBytesBase64(url)?.let(::decodeBase64) }.getOrNull()
}
