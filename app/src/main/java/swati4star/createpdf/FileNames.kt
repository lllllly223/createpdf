package swati4star.createpdf

import java.io.File

object FileNames {
    fun normalize(raw: String): String {
        val name = raw.trim()
        require(name.isNotEmpty()) { "请输入文件名" }
        require(name.none { it.code < 32 || it.code == 127 || it in "/\\:*?\"<>|" }) { "文件名不能包含控制字符或 / \\ : * ? \" < > |" }
        val stem = if (name.endsWith(".pdf", true)) name.dropLast(4) else name
        require(stem.isNotBlank() && !stem.startsWith('.') && !stem.endsWith('.') && !stem.endsWith(' ')) { "请输入有效名称，不能以点开头或以空格、点结尾" }
        require(!Regex("(?i)^(con|prn|aux|nul|com[1-9]|lpt[1-9])(?:\\..*)?$").matches(stem)) { "请换一个文件名，此名称为系统保留名称" }
        val result = "$stem.pdf"
        require(result.toByteArray(Charsets.UTF_8).size <= 180) { "文件名过长，请缩短后重试" }
        return result
    }

    fun target(directory: File, raw: String): File {
        val file = File(directory, normalize(raw))
        require(file.canonicalFile.parentFile == directory.canonicalFile) { "文件名无效" }
        return file
    }
}
