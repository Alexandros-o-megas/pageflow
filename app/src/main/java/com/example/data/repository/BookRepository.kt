package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.db.BookDao
import com.example.data.db.BookEntity
import com.example.data.db.NoteDao
import com.example.data.db.NoteEntity
import com.example.reader.BookReaderEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class BookRepository(
    private val context: Context,
    private val bookDao: BookDao,
    private val noteDao: NoteDao
) {
    val allBooks: Flow<List<BookEntity>> = bookDao.getAllBooks()

    suspend fun getBookById(id: Long): BookEntity? = bookDao.getBookById(id)

    fun observeBookById(id: Long): Flow<BookEntity?> = bookDao.observeBookById(id)

    fun getNotesForBook(bookId: Long): Flow<List<NoteEntity>> = noteDao.getNotesForBook(bookId)

    suspend fun insertBook(book: BookEntity): Long = bookDao.insertBook(book)

    suspend fun updateReadingProgress(id: Long, page: Int, totalPages: Int) {
        val safeTotal = if (totalPages > 0) totalPages else 1
        val progress = (page + 1).toFloat() / safeTotal.toFloat()
        bookDao.updateReadingProgress(id, page, progress.coerceIn(0f, 1f))
    }

    suspend fun updateBookTheme(id: Long, themeId: String) {
        bookDao.updateBookTheme(id, themeId)
    }

    suspend fun updateBookOrientation(id: Long, orientation: String) {
        bookDao.updateBookOrientation(id, orientation)
    }

    suspend fun updateBookMode(id: Long, mode: String) {
        bookDao.updateBookMode(id, mode)
    }

    suspend fun updateFontSize(id: Long, sizeSp: Int) {
        bookDao.updateFontSize(id, sizeSp)
    }

    suspend fun deleteBook(book: BookEntity) {
        withContext(Dispatchers.IO) {
            try {
                val file = File(book.filePath)
                if (file.exists() && file.parentFile?.name == "imported_books") {
                    file.delete()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
            bookDao.deleteBook(book)
        }
    }

    suspend fun insertNote(bookId: Long, pageNumber: Int, content: String, colorHex: String = "#FFEB3B"): Long {
        val note = NoteEntity(
            bookId = bookId,
            pageNumber = pageNumber,
            content = content,
            colorHex = colorHex
        )
        return noteDao.insertNote(note)
    }

    suspend fun deleteNote(note: NoteEntity) {
        noteDao.deleteNote(note)
    }

    suspend fun importBookFromUri(uri: Uri): BookEntity? = withContext(Dispatchers.IO) {
        try {
            var fileName = "livro_${System.currentTimeMillis()}"
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1 && cursor.moveToFirst()) {
                    fileName = cursor.getString(nameIndex)
                }
            }

            val booksDir = File(context.filesDir, "imported_books")
            if (!booksDir.exists()) booksDir.mkdirs()

            val destinationFile = File(booksDir, "${System.currentTimeMillis()}_$fileName")
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                FileOutputStream(destinationFile).use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
            }

            val ext = destinationFile.extension.uppercase()
            val format = when (ext) {
                "PDF" -> "PDF"
                "EPUB" -> "EPUB"
                "CBZ" -> "CBZ"
                "DOCX", "DOC" -> "DOCX"
                "PPTX", "PPT" -> "PPTX"
                "ODT" -> "ODT"
                "RTF" -> "RTF"
                "MD" -> "MD"
                "HTML", "HTM" -> "HTML"
                else -> if (ext.isNotBlank()) ext else "TXT"
            }

            val title = fileName.substringBeforeLast(".")
            val engine = BookReaderEngine(context)
            val totalPages = engine.openBook(destinationFile.absolutePath, format)
            engine.close()

            val coverColors = listOf("#4A90E2", "#E11D48", "#8C5A2B", "#10B981", "#6366F1", "#8B5CF6")
            val randomColor = coverColors.random()

            val newBook = BookEntity(
                title = title,
                author = "Autor Desconhecido",
                filePath = destinationFile.absolutePath,
                format = format,
                coverColorHex = randomColor,
                totalPages = if (totalPages > 0) totalPages else 1,
                currentPage = 0,
                progressPercent = 0f,
                lastReadTimestamp = System.currentTimeMillis()
            )

            val id = bookDao.insertBook(newBook)
            return@withContext newBook.copy(id = id)
        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext null
        }
    }

    suspend fun seedSampleBooksIfEmpty() = withContext(Dispatchers.IO) {
        val existing = bookDao.getAllBooks().first()
        if (existing.isNotEmpty()) return@withContext

        val booksDir = File(context.filesDir, "sample_books")
        if (!booksDir.exists()) booksDir.mkdirs()

        // Sample 1: Dom Casmurro
        val domCasmurroText = """
            DOM CASMURRO
            Machado de Assis

            CAPÍTULO I - DO TÍTULO

            Uma noite destas, vindo da Cidade para o Engenho Novo, encontrei no trem da Central um rapaz aqui do bairro, que eu conheço de vista e de chapéu. Cumprimentou-me, sentou-se ao meu lado, falou da lua e dos ministros, e acabou recitando-me versos. A viagem era curta, e os versos pode ser que não fossem maus, mas eu estava cansado, fechei os olhos, cochilei. Aconteceu que o rapaz parou a recitação e sacudiu-me o braço.

            — Desculpe, disse ele; percebi que o senhor estava dormindo.
            — Não senhor, respondi com desdém; não estava dormindo, mas meditando...

            No dia seguinte, entrou na minha casa um dos vizinhos que me deu o apelido de "Dom Casmurro". O título ficou-me para sempre, e é por isso que resolvi dar este nome ao livro da minha vida.

            CAPÍTULO II - DO CORAÇÃO E DA MEMÓRIA

            Meu fim evidente era atar as duas pontas da vida, e restaurar na velhice a adolescência. Pois, senhor, não consegui recompor o que foi nem o que fui. Em tudo, a memória é como um espelho de sombras, onde reaparecem as figuras amadas de outrora.

            E Capitu? Ah, Capitu! Olhos de ressaca, olhos de cigana oblíqua e dissimulada. Eu pretendia olhar para ela e ver a verdade, mas o mar dos seus olhos arrastava tudo para o fundo.

            CAPÍTULO III - A PROMESSA DE D. GLÓRIA

            Minha mãe era mulher de alta virtude e piedade sincera. Quando eu era ainda pequeno, prometeu a Deus que eu seria padre. Essa promessa pesou sobre toda a minha juventude como um manto sagrado e solene. Mas meu coração já pertencia a Capitu, e o seminário era a minha prisão antecipada.
        """.trimIndent()

        val domFile = File(booksDir, "dom_casmurro.txt")
        domFile.writeText(domCasmurroText)
        val engine1 = BookReaderEngine(context)
        val pages1 = engine1.openBook(domFile.absolutePath, "TXT")
        engine1.close()

        bookDao.insertBook(
            BookEntity(
                title = "Dom Casmurro",
                author = "Machado de Assis",
                filePath = domFile.absolutePath,
                format = "TXT",
                coverColorHex = "#8C5A2B",
                totalPages = if (pages1 > 0) pages1 else 3,
                currentPage = 0,
                preferredThemeId = "SEPIA"
            )
        )

        // Sample 2: O Príncipe
        val principeText = """
            O PRÍNCIPE
            Nicolau Maquiavel

            CAPÍTULO I - DOS DIVERSOS TIPOS DE PRINCIPADOS

            Todos os Estados, todos os domínios que exerceram e exercem poder sobre os homens, foram e são repúblicas ou principados. Os principados são ou hereditários, quando o sangue do seu senhor já é nobre há muito tempo, ou novos.

            Os novos ou são inteiramente novos, como foi Milão para Francesco Sforza, ou são como membros adicionados ao Estado hereditário do príncipe que os adquire, como é o reino de Nápoles para o rei da Espanha.

            CAPÍTULO II - DOS PRINCIPADOS HEREDITÁRIOS

            Digo, pois, que nos Estados hereditários e acostumados ao sangue dos seus príncipes, as dificuldades para mantê-los são muito menores do que nos novos.

            Basta ao príncipe não transgredir os costumes dos seus antepassados e adaptar-se às circunstâncias que surgirem; assim, com ordinária indústria, ele se manterá sempre no poder, a menos que uma força extraordinária e excessiva o prive dele.

            CAPÍTULO III - DOS PRINCIPADOS MISTOS

            Mas é no principado novo que residem as dificuldades. Primeiramente, se ele não é totalmente novo, mas sim um membro adicionado, as suas variações nascem principalmente de uma natural dificuldade que existe em todos os principados novos: a de que os homens mudam de bom grado de senhor, acreditando melhorar.
        """.trimIndent()

        val principeFile = File(booksDir, "o_principe.txt")
        principeFile.writeText(principeText)
        val engine2 = BookReaderEngine(context)
        val pages2 = engine2.openBook(principeFile.absolutePath, "TXT")
        engine2.close()

        bookDao.insertBook(
            BookEntity(
                title = "O Príncipe",
                author = "Nicolau Maquiavel",
                filePath = principeFile.absolutePath,
                format = "TXT",
                coverColorHex = "#10B981",
                totalPages = if (pages2 > 0) pages2 else 3,
                currentPage = 0,
                preferredThemeId = "LIGHT"
            )
        )

        // Sample 3: A Arte da Guerra
        val arteText = """
            A ARTE DA GUERRA
            Sun Tzu

            CAPÍTULO I - PLANEJAMENTO

            Sun Tzu disse: A arte da guerra é de vital importância para o Estado. É uma questão de vida ou morte, um caminho tanto para a segurança quanto para a ruína. Portanto, é um assunto de estudo que não pode em hipótese alguma ser negligenciado.

            A arte da guerra, então, é governada por cinco fatores constantes, que devem ser levados em consideração em suas deliberações, ao procurar determinar as condições no campo:
            1. A Lei Moral;
            2. O Céu;
            3. A Terra;
            4. O Comandante;
            5. Método e Disciplina.

            CAPÍTULO II - CONDUÇÃO DA GUERRA

            Sun Tzu disse: Na operação da guerra, onde há no campo mil carros rápidos, mil carros pesados e cem mil soldados vestidos de cota de malha, com provisões suficientes para carregar mil léguas, as despesas em casa e na frente serão altíssimas.

            Nenhum país jamais se beneficiou de uma guerra prolongada. Somente aquele que conhece minuciosamente os males da guerra pode compreender a maneira rentável de levá-la a cabo.
        """.trimIndent()

        val arteFile = File(booksDir, "a_arte_da_guerra.txt")
        arteFile.writeText(arteText)
        val engine3 = BookReaderEngine(context)
        val pages3 = engine3.openBook(arteFile.absolutePath, "TXT")
        engine3.close()

        bookDao.insertBook(
            BookEntity(
                title = "A Arte da Guerra",
                author = "Sun Tzu",
                filePath = arteFile.absolutePath,
                format = "TXT",
                coverColorHex = "#E11D48",
                totalPages = if (pages3 > 0) pages3 else 2,
                currentPage = 0,
                preferredThemeId = "FLORES"
            )
        )
    }
}
