package app.tateyomi

import app.tateyomi.data.ArchiveExtractor
import app.tateyomi.data.BookFormat
import app.tateyomi.data.ComicArchiveParser
import app.tateyomi.data.ContainerFormat
import app.tateyomi.data.ImageBlock
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Development-only regression test for archives larger than the former fixed
 * size caps (1 GiB per comic, 4 GiB per bulk import). Pages stream straight
 * to disk, so only the device's free space limits the import.
 *
 * Needs about 6 GiB of free space in the temp directory. Run with:
 *   TATEYOMI_HEAVY_TESTS=1 gradle testDebugUnitTest --tests '*HeavyArchiveTest*'
 */
class HeavyArchiveTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val heavy: Boolean = System.getenv("TATEYOMI_HEAVY_TESTS") == "1"

    @Test
    fun comicZipLargerThanTheOldTotalCapImports() {
        if (!heavy) return
        val pageSize = 96L * 1024 * 1024
        val zipFile = temporaryFolder.newFile("volumes.cbz")
        ZipOutputStream(zipFile.outputStream().buffered()).use { zip ->
            val chunk = ByteArray(4 * 1024 * 1024)
            repeat(12) { volume ->
                zip.putNextEntry(ZipEntry("volume-%02d/page.png".format(volume)))
                repeat((pageSize / chunk.size).toInt()) { zip.write(chunk) }
                zip.closeEntry()
            }
        }
        // 12 x 96 MiB = 1.125 GiB; the old parser rejected this at 1 GiB.
        val output = temporaryFolder.newFolder("pages")
        val parsed = ComicArchiveParser.parseZip(zipFile, output, BookFormat.CBZ)

        val pages = parsed.chapters[0].blocks.filterIsInstance<ImageBlock>()
        assertEquals(12, pages.size)
        assertEquals(12, parsed.imageFiles.size)
        assertTrue(parsed.imageFiles.values.all { it.isFile && it.length() == pageSize })
    }

    @Test
    fun bulkZipLargerThanTheOldTotalCapExtracts() {
        if (!heavy) return
        val bookSize = 100L * 1024 * 1024
        val zipFile = temporaryFolder.newFile("books.zip")
        ZipOutputStream(zipFile.outputStream().buffered()).use { zip ->
            val chunk = ByteArray(4 * 1024 * 1024)
            repeat(42) { n ->
                zip.putNextEntry(ZipEntry("book-%02d.epub".format(n)))
                repeat((bookSize / chunk.size).toInt()) { zip.write(chunk) }
                zip.closeEntry()
            }
        }
        // 42 x 100 MiB = 4.2 GiB; the old extractor rejected this at 4 GiB.
        val destination = temporaryFolder.newFolder("bulk")
        ArchiveExtractor.extract(zipFile, ContainerFormat.ZIP, destination)

        val books = ArchiveExtractor.findBookFiles(destination)
        assertEquals(42, books.size)
        assertTrue(books.all { it.length() == bookSize })
    }
}
