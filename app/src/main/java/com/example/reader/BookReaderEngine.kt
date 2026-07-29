package com.example.reader

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

sealed class PageContent {
    data class PdfPage(val pageIndex: Int, val bitmap: Bitmap) : PageContent()
    data class TextPage(val pageIndex: Int, val text: String, val chapterTitle: String = "") : PageContent()
    data class ImagePage(val pageIndex: Int, val bitmap: Bitmap) : PageContent()
}

class BookReaderEngine(private val context: Context) {

    private var pdfRenderer: PdfRenderer? = null
    private var fileDescriptor: ParcelFileDescriptor? = null
    private var parsedTextPages: List<String> = emptyList()
    private var parsedImageBitmaps: List<Bitmap> = emptyList()

    suspend fun openBook(filePath: String, format: String): Int = withContext(Dispatchers.IO) {
        close()
        val file = File(filePath)
        if (!file.exists()) {
            Log.e("BookReaderEngine", "File does not exist: $filePath")
            return@withContext 0
        }

        val upperFormat = format.uppercase()
        try {
            when {
                upperFormat == "PDF" || filePath.endsWith(".pdf", ignoreCase = true) -> {
                    fileDescriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                    fileDescriptor?.let { fd ->
                        pdfRenderer = PdfRenderer(fd)
                        return@withContext pdfRenderer?.pageCount ?: 0
                    }
                }
                upperFormat == "EPUB" || filePath.endsWith(".epub", ignoreCase = true) -> {
                    parsedTextPages = parseEpubPages(file)
                    return@withContext parsedTextPages.size
                }
                upperFormat in listOf("DOCX", "DOC") || filePath.endsWith(".docx", ignoreCase = true) || filePath.endsWith(".doc", ignoreCase = true) -> {
                    parsedTextPages = parseDocxPages(file)
                    return@withContext parsedTextPages.size
                }
                upperFormat in listOf("PPTX", "PPT") || filePath.endsWith(".pptx", ignoreCase = true) || filePath.endsWith(".ppt", ignoreCase = true) -> {
                    parsedTextPages = parsePptxPages(file)
                    return@withContext parsedTextPages.size
                }
                upperFormat == "ODT" || filePath.endsWith(".odt", ignoreCase = true) -> {
                    parsedTextPages = parseOdtPages(file)
                    return@withContext parsedTextPages.size
                }
                upperFormat == "RTF" || filePath.endsWith(".rtf", ignoreCase = true) -> {
                    parsedTextPages = parseRtfPages(file)
                    return@withContext parsedTextPages.size
                }
                upperFormat == "CBZ" || filePath.endsWith(".cbz", ignoreCase = true) -> {
                    parsedImageBitmaps = parseCbzBitmaps(file)
                    return@withContext parsedImageBitmaps.size
                }
                else -> {
                    // TXT, MD, HTML, CSV, JSON, LOG or fallback text format
                    val rawContent = file.readText(Charsets.UTF_8)
                    val cleanText = if (filePath.endsWith(".html", true) || filePath.endsWith(".htm", true)) {
                        stripHtmlTags(rawContent)
                    } else rawContent
                    parsedTextPages = splitTextIntoPages(cleanText, charsPerPage = 1200)
                    return@withContext parsedTextPages.size
                }
            }
        } catch (e: Exception) {
            Log.e("BookReaderEngine", "Error opening book format $format", e)
            // Fallback: load as plain text
            return@withContext try {
                val fallbackText = file.readText()
                parsedTextPages = splitTextIntoPages(fallbackText, charsPerPage = 1200)
                parsedTextPages.size
            } catch (ex: Exception) {
                0
            }
        }
        return@withContext 0
    }

    suspend fun renderPage(pageIndex: Int, reqWidth: Int = 0, reqHeight: Int = 0): PageContent? = withContext(Dispatchers.IO) {
        pdfRenderer?.let { renderer ->
            if (pageIndex in 0 until renderer.pageCount) {
                try {
                    val page = renderer.openPage(pageIndex)
                    // High-res multiplier for crisp landscape expansion & zoom
                    val scale = 2.5f
                    val width = if (reqWidth > 0) reqWidth else (page.width * scale).toInt()
                    val height = if (reqHeight > 0) reqHeight else (page.height * scale).toInt()
                    
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bitmap)
                    canvas.drawColor(AndroidColor.WHITE)
                    
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()
                    return@withContext PageContent.PdfPage(pageIndex, bitmap)
                } catch (e: Exception) {
                    Log.e("BookReaderEngine", "Error rendering PDF page $pageIndex", e)
                }
            }
        }

        if (parsedImageBitmaps.isNotEmpty() && pageIndex in parsedImageBitmaps.indices) {
            return@withContext PageContent.ImagePage(pageIndex, parsedImageBitmaps[pageIndex])
        }

        if (parsedTextPages.isNotEmpty() && pageIndex in parsedTextPages.indices) {
            return@withContext PageContent.TextPage(pageIndex, parsedTextPages[pageIndex])
        }

        return@withContext null
    }

    fun getTextPages(): List<String> = parsedTextPages

    fun close() {
        try {
            pdfRenderer?.close()
            pdfRenderer = null
            fileDescriptor?.close()
            fileDescriptor = null
            parsedTextPages = emptyList()
            parsedImageBitmaps.forEach { if (!it.isRecycled) it.recycle() }
            parsedImageBitmaps = emptyList()
        } catch (e: Exception) {
            Log.e("BookReaderEngine", "Error closing reader resources", e)
        }
    }

    private fun parseEpubPages(file: File): List<String> {
        val extractedTexts = mutableListOf<String>()
        try {
            ZipInputStream(file.inputStream()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val name = entry.name.lowercase()
                    if ((name.endsWith(".html") || name.endsWith(".xhtml") || name.endsWith(".htm"))
                        && !name.contains("toc") && !name.contains("nav")) {
                        val text = zip.readBytes().toString(Charsets.UTF_8)
                        val cleanText = stripHtmlTags(text)
                        if (cleanText.isNotBlank()) {
                            extractedTexts.add(cleanText)
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        } catch (e: Exception) {
            Log.e("BookReaderEngine", "Failed to unzip EPUB", e)
        }

        if (extractedTexts.isEmpty()) {
            return listOf("Não foi possível extrair o texto do livro EPUB.")
        }

        val fullText = extractedTexts.joinToString("\n\n--- Capítulo ---\n\n")
        return splitTextIntoPages(fullText, charsPerPage = 1200)
    }

    private fun parseCbzBitmaps(file: File): List<Bitmap> {
        val bitmaps = mutableListOf<Bitmap>()
        try {
            ZipInputStream(file.inputStream()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val name = entry.name.lowercase()
                    if (name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".png") || name.endsWith(".webp")) {
                        val bytes = zip.readBytes()
                        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        if (bitmap != null) {
                            bitmaps.add(bitmap)
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        } catch (e: Exception) {
            Log.e("BookReaderEngine", "Failed to parse CBZ", e)
        }
        return bitmaps
    }

    private fun stripHtmlTags(html: String): String {
        return html
            .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), "")
            .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), "")
            .replace(Regex("<[^>]*>"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace(Regex("\n\\s*\n"), "\n\n")
            .trim()
    }

    private fun parseDocxPages(file: File): List<String> {
        val paragraphs = mutableListOf<String>()
        try {
            ZipInputStream(file.inputStream()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name.equals("word/document.xml", ignoreCase = true)) {
                        val xmlText = zip.readBytes().toString(Charsets.UTF_8)
                        val pRegex = Regex("<w:p[ >][\\s\\S]*?</w:p>")
                        val tRegex = Regex("<w:t[ >]([\\s\\S]*?)</w:t>")

                        val pMatches = pRegex.findAll(xmlText)
                        for (pMatch in pMatches) {
                            val pContent = pMatch.value
                            val tMatches = tRegex.findAll(pContent)
                            val paragraphText = tMatches.map { it.groupValues[1] }.joinToString("")
                            if (paragraphText.isNotBlank()) {
                                paragraphs.add(paragraphText.trim())
                            }
                        }
                        if (paragraphs.isEmpty()) {
                            val allT = tRegex.findAll(xmlText).map { it.groupValues[1] }.joinToString(" ")
                            if (allT.isNotBlank()) paragraphs.add(allT)
                        }
                        break
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        } catch (e: Exception) {
            Log.e("BookReaderEngine", "Failed to parse DOCX", e)
        }

        if (paragraphs.isEmpty()) {
            return parseLegacyDocPages(file)
        }

        val fullText = paragraphs.joinToString("\n\n")
        return splitTextIntoPages(fullText, charsPerPage = 1200)
    }

    private fun parsePptxPages(file: File): List<String> {
        val slideTexts = mutableMapOf<Int, String>()
        try {
            ZipInputStream(file.inputStream()).use { zip ->
                var entry = zip.nextEntry
                val slidePattern = Regex("ppt/slides/slide(\\d+)\\.xml", RegexOption.IGNORE_CASE)
                while (entry != null) {
                    val match = slidePattern.find(entry.name)
                    if (match != null) {
                        val slideNum = match.groupValues[1].toIntOrNull() ?: 1
                        val xmlText = zip.readBytes().toString(Charsets.UTF_8)
                        val tRegex = Regex("<a:t[ >]([\\s\\S]*?)</a:t>")
                        val text = tRegex.findAll(xmlText).map { it.groupValues[1] }.joinToString("\n")
                        if (text.isNotBlank()) {
                            slideTexts[slideNum] = text.trim()
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        } catch (e: Exception) {
            Log.e("BookReaderEngine", "Failed to parse PPTX", e)
        }

        if (slideTexts.isEmpty()) {
            return parseLegacyDocPages(file)
        }

        val sortedSlides = slideTexts.entries.sortedBy { it.key }
        val pages = mutableListOf<String>()
        for ((num, text) in sortedSlides) {
            pages.add("--- Slide $num ---\n\n$text")
        }
        return pages
    }

    private fun parseOdtPages(file: File): List<String> {
        val paragraphs = mutableListOf<String>()
        try {
            ZipInputStream(file.inputStream()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name.equals("content.xml", ignoreCase = true)) {
                        val xmlText = zip.readBytes().toString(Charsets.UTF_8)
                        val clean = stripHtmlTags(xmlText)
                        if (clean.isNotBlank()) {
                            paragraphs.add(clean)
                        }
                        break
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        } catch (e: Exception) {
            Log.e("BookReaderEngine", "Failed to parse ODT", e)
        }
        val fullText = paragraphs.joinToString("\n\n")
        return if (fullText.isNotBlank()) splitTextIntoPages(fullText, charsPerPage = 1200) else parseLegacyDocPages(file)
    }

    private fun parseRtfPages(file: File): List<String> {
        return try {
            val rtfContent = file.readText(Charsets.UTF_8)
            val cleanText = rtfContent
                .replace(Regex("\\\\[a-zA-Z0-9]+\\s*"), " ")
                .replace(Regex("[{}]+"), "")
                .replace(Regex("\\s+"), " ")
                .trim()
            splitTextIntoPages(cleanText, charsPerPage = 1200)
        } catch (e: Exception) {
            parseLegacyDocPages(file)
        }
    }

    private fun parseLegacyDocPages(file: File): List<String> {
        return try {
            val bytes = file.readBytes()
            val sb = StringBuilder()
            var currentChunk = StringBuilder()
            for (b in bytes) {
                val char = b.toInt().toChar()
                if (char in ' '..'~' || char in 'À'..'ÿ' || char == '\n' || char == '\r' || char == '\t') {
                    currentChunk.append(char)
                } else {
                    if (currentChunk.length >= 4) {
                        val str = currentChunk.toString().trim()
                        if (str.isNotBlank()) {
                            sb.append(str).append(" ")
                        }
                    }
                    currentChunk = StringBuilder()
                }
            }
            if (currentChunk.length >= 4) {
                sb.append(currentChunk.toString().trim())
            }
            val cleanResult = sb.toString().replace(Regex("\\s+"), " ").trim()
            if (cleanResult.isNotBlank()) {
                splitTextIntoPages(cleanResult, charsPerPage = 1200)
            } else {
                listOf("Não foi possível extrair o texto formatado deste arquivo.")
            }
        } catch (e: Exception) {
            listOf("Não foi possível ler o conteúdo deste documento.")
        }
    }

    private fun splitTextIntoPages(text: String, charsPerPage: Int = 1200): List<String> {
        if (text.isBlank()) return listOf("Livro sem conteúdo de texto.")
        val pages = mutableListOf<String>()
        val paragraphs = text.split("\n")
        var currentChunk = StringBuilder()

        for (p in paragraphs) {
            if (currentChunk.length + p.length > charsPerPage && currentChunk.isNotEmpty()) {
                pages.add(currentChunk.toString().trim())
                currentChunk = StringBuilder()
            }
            currentChunk.append(p).append("\n")
        }
        if (currentChunk.isNotEmpty()) {
            pages.add(currentChunk.toString().trim())
        }
        return if (pages.isEmpty()) listOf(text) else pages
    }
}
