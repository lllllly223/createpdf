package swati4star.createpdf

import android.content.Context
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.net.Uri
import java.io.File
import java.io.IOException
import java.nio.file.Files

class PdfStore(private val context: Context, val directory: File = File(context.filesDir, "documents")) {
    fun ensureDirectory() { if (!directory.isDirectory && !directory.mkdirs()) throw IOException("无法创建保存目录，请检查设备存储空间") }
    fun list(): List<File> { ensureDirectory(); return directory.listFiles()?.filter { it.isFile && it.extension.equals("pdf", true) }?.sortedByDescending { it.lastModified() } ?: throw IOException("无法读取文件目录") }
    fun target(raw: String): File { ensureDirectory(); return FileNames.target(directory, raw) }
    fun checkAvailable(file: File, original: File? = null) {
        require(list().none { it != original && it.name.equals(file.name, true) }) { "文件名已存在，请使用其他名称" }
    }
    fun inspect(uri: Uri): BitmapFactory.Options {
        if (uri.scheme == "demo") return BitmapFactory.Options().apply { outWidth=900;outHeight=650 }
        require(uri.scheme == "content") { "请选择设备中的图片" }
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "图片不可读取，请重新导入" }
            BitmapFactory.decodeStream(input, null, opts)
        }
        require(opts.outWidth > 0 && opts.outHeight > 0) { "文件不是有效图片或已损坏" }
        return opts
    }
    fun bitmap(uri: Uri, bound: Int = 1600): Bitmap {
        if (uri.scheme == "demo") {
            val original=sample()
            if(bound>=900)return original
            val scaled=Bitmap.createScaledBitmap(original,bound,maxOf(1,(650f*bound/900).toInt()),true)
            original.recycle();return scaled
        }
        val opts=inspect(uri)
        opts.inSampleSize=1
        while(maxOf(opts.outWidth,opts.outHeight)/opts.inSampleSize > bound) opts.inSampleSize *= 2
        opts.inJustDecodeBounds=false
        return context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it,null,opts) }
            ?: throw IOException("无法读取图片，请重新导入")
    }
    fun create(raw: String, sources: List<Uri>, a4: Boolean): File {
        require(sources.isNotEmpty()) { "请至少选择一张图片" }
        require(sources.size <= 30) { "每次最多选择 30 张图片" }
        val target=target(raw);checkAvailable(target)
        val temporary=File.createTempFile("creating-", ".tmp", directory)
        val doc=PdfDocument()
        try {
            sources.forEachIndexed { index,uri ->
                if(Thread.currentThread().isInterrupted) throw IOException("操作已取消")
                val b=bitmap(uri)
                try {
                    val w=if(a4)595 else b.width;val h=if(a4)842 else b.height
                    val page=doc.startPage(PdfDocument.PageInfo.Builder(w,h,index+1).create())
                    try {
                        page.canvas.drawColor(Color.WHITE)
                        val scale=minOf(w.toFloat()/b.width,h.toFloat()/b.height)
                        val bw=b.width*scale;val bh=b.height*scale
                        page.canvas.drawBitmap(b,null,RectF((w-bw)/2,(h-bh)/2,(w+bw)/2,(h+bh)/2),Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                    } finally { doc.finishPage(page) }
                } finally { b.recycle() }
            }
            temporary.outputStream().use { doc.writeTo(it) }
            checkAvailable(target)
            // No REPLACE_EXISTING: a competing file must never be overwritten.
            Files.move(temporary.toPath(),target.toPath())
            return target
        } finally { doc.close();temporary.delete() }
    }
    fun rename(original: File, raw: String): File {
        require(original.isFile) { "文件已不存在，请返回列表刷新" }
        val target=target(raw)
        if(target==original)return original
        checkAvailable(target,original)
        Files.move(original.toPath(),target.toPath())
        return target
    }
    companion object {
        fun sample(): Bitmap {
            val b=Bitmap.createBitmap(900,650,Bitmap.Config.ARGB_8888);val c=Canvas(b);val p=Paint(3)
            c.drawColor(Color.rgb(220,235,249));p.color=Color.rgb(249,192,103);c.drawCircle(700f,140f,65f,p)
            p.color=Color.rgb(85,118,145);c.drawPath(Path().apply{moveTo(0f,650f);lineTo(350f,120f);lineTo(800f,650f);close()},p)
            p.color=Color.rgb(44,77,108);c.drawPath(Path().apply{moveTo(280f,650f);lineTo(660f,250f);lineTo(900f,650f);close()},p)
            return b
        }
    }
}
