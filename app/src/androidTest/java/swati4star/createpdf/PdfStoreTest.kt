package swati4star.createpdf

import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.core.content.FileProvider
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class PdfStoreTest {
    private val context=InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var directory:File
    private lateinit var store:PdfStore
    @Before fun prepare(){directory=File(context.cacheDir,"pdf-test-${UUID.randomUUID()}");store=PdfStore(context,directory);store.ensureDirectory()}
    @After fun clean(){directory.listFiles()?.forEach {it.delete()};directory.delete()}
    @Test fun createsTwoPagesAndNeverOverwritesDuplicate() {
        val uri=Uri.parse("demo:mountain")
        val file=store.create("两页文档",listOf(uri,uri),true)
        val bytes=file.readBytes()
        ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY).use {fd->PdfRenderer(fd).use {assertEquals(2,it.pageCount)}}
        try {store.create("两页文档",listOf(uri),true);fail("Duplicate accepted")}catch(_:IllegalArgumentException){}
        assertArrayEquals(bytes,file.readBytes())
        assertEquals(listOf(file),store.list())
    }
    @Test fun renameRejectsExistingNameAndMissingSource() {
        val uri=Uri.parse("demo:mountain")
        val first=store.create("first",listOf(uri),false)
        val second=store.create("second",listOf(uri),true)
        try {store.rename(first,"second");fail("Duplicate rename accepted")}catch(_:IllegalArgumentException){}
        assertTrue(first.exists());assertTrue(second.exists())
        val target=store.rename(first,"moutain.pdf");assertTrue(target.exists());assertFalse(first.exists())
        try {store.rename(first,"missing");fail("Missing source accepted")}catch(_:IllegalArgumentException){}
    }
    @Test fun corruptImageFailureLeavesNoPdfOrTemporaryFile() {
        val sharedDir=File(context.filesDir,"documents").apply{mkdirs()}
        val broken=File(sharedDir,"test-corrupt-${UUID.randomUUID()}.png")
        try {
            assertTrue(broken.createNewFile());broken.writeText("not an image")
            val uri=FileProvider.getUriForFile(context,"${context.packageName}.files",broken)
            try {store.create("must-not-exist",listOf(Uri.parse("demo:mountain"),uri),true);fail("Corrupt image accepted")}catch(_:IllegalArgumentException){}
            assertTrue(directory.listFiles().orEmpty().isEmpty())
        } finally {broken.delete()}
    }
    @Test fun emptyAndOversizedSelectionDoNotCreateFiles() {
        listOf(emptyList<Uri>(),List(31){Uri.parse("demo:mountain")}).forEach {uris->
            try {store.create("invalid",uris,true);fail("Invalid selection accepted")}catch(_:IllegalArgumentException){}
        }
        assertTrue(directory.listFiles().orEmpty().isEmpty())
    }
}
