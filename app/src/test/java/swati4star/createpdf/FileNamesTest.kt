package swati4star.createpdf

import org.junit.Assert.*
import org.junit.Test
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class FileNamesTest {
    @get:Rule val temp=TemporaryFolder()
    @Test fun chineseNameAndExtensionAreNormalized() {
        assertEquals("旅行相册.pdf",FileNames.normalize(" 旅行相册 "))
        assertEquals("moutain.pdf",FileNames.normalize("moutain.PDF"))
        assertEquals("2026.12.15.pdf",FileNames.normalize("2026.12.15"))
    }
    @Test fun rejectsEmptyAndPathTraversal() {
        listOf("","   ",".pdf","../escape","..",".","/outside","a/b","a\\b").forEach(::reject)
    }
    @Test fun rejectsControlCharactersAndReservedNames() {
        listOf("a\u0000b","a\nb","a\tb","a\u007fb","CON","nul.pdf","COM1","a:b","a?b","a|b","a*b","a<b","a\"b").forEach(::reject)
    }
    @Test fun rejectsHiddenAndTrailingDotNames() {listOf(".hidden","photo.","photo .pdf").forEach(::reject)}
    @Test fun usesUtf8ByteLimitForChineseAndEmoji() {
        assertTrue(FileNames.normalize("中".repeat(58)).toByteArray().size<=180)
        reject("中".repeat(60));reject("a".repeat(177));reject("😀".repeat(45))
    }
    @Test fun resolvedTargetStaysInsideDocumentDirectory() {
        val directory=temp.newFolder("documents")
        assertEquals(directory.canonicalFile,FileNames.target(directory,"新文档").canonicalFile.parentFile)
    }
    private fun reject(value:String) {
        try {FileNames.normalize(value);fail("Expected rejection: $value")}catch(_:IllegalArgumentException){}
    }
}
