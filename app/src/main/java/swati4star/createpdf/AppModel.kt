package swati4star.createpdf

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import androidx.lifecycle.AndroidViewModel
import java.io.File
import java.io.IOException
import java.util.concurrent.Executors

class AppModel(application: Application) : AndroidViewModel(application) {
    val store=PdfStore(application)
    val prefs=application.getSharedPreferences("settings",0)
    val selected=linkedSetOf<Uri>()
    val imported=mutableListOf<Uri>()
    var activityAttached=false
    var screen=if(prefs.getBoolean("intro",false)) "home" else "intro"
    var files: List<File> = emptyList()
    var busy: String?=null
    var message: String?=null
    var listener: (() -> Unit)?=null
    var preview: Bitmap?=null
    var currentFile: File?=null
    var pageIndex=0
    var pageCount=0
    private val executor=Executors.newSingleThreadExecutor()
    private val handler=Handler(Looper.getMainLooper())
    @Volatile private var cleared=false
    private fun update(action: () -> Unit) { handler.post { if(!cleared)action() } }
    init {
        work("正在准备文档…") {
            store.ensureDirectory()
            if(!prefs.getBoolean("seeded",false)) {
                if(!File(store.directory,"欢迎使用.pdf").exists()) store.create("欢迎使用.pdf",listOf(Uri.parse("demo:mountain")),true)
                prefs.edit().putBoolean("seeded",true).apply()
            }
            files=store.list()
        }
    }
    private fun work(label: String, action: () -> Unit) {
        if(busy!=null)return
        busy=label;listener?.invoke()
        executor.execute {
            var failure: String?=null
            try { action() }
            catch(e:OutOfMemoryError) { failure="设备可用内存不足，请减少图片数量或使用较小的文件" }
            catch(e:SecurityException) { failure="文件访问权限已失效，请重新导入图片" }
            catch(e:Exception) { failure=when(e) {
                is IllegalArgumentException -> e.message ?: "输入无效，请检查后重试"
                is IOException -> "文件操作未完成，请检查文件是否存在以及设备存储空间"
                else -> "暂时无法完成操作，请重试或重新选择文件"
            } }
            handler.post {
                if(!cleared) { busy=null;if(failure!=null) message=failure;listener?.invoke() }
            }
        }
    }
    fun refresh() = work("正在读取文件…") {files=store.list()}
    fun create(name:String) {
        val sources=selected.toList();val a4=prefs.getBoolean("a4",true)
        work("正在生成 PDF，请稍候…") {
            store.create(name,sources,a4);val refreshed=store.list();update {files=refreshed;selected.clear();screen="files";message="PDF 已创建，可点击文件名查看或分享"}
        }
    }
    fun importImages(uris:List<Uri>, grantFlags:Int) {
        val next=imported.toMutableList()
        work("正在检查导入图片…") {
        var rejected=0;var added=0
        for(uri in uris.distinct()) {
            if(uri in next)continue
            if(next.size>=30) {rejected++;continue}
            try {
                store.inspect(uri)
                try { getApplication<Application>().contentResolver.takePersistableUriPermission(uri,grantFlags and android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch(_:SecurityException) { /* Temporary access can still be valid for this session. */ }
                next.add(uri);added++
            } catch(_:Exception) {rejected++}
        }
        update {imported.clear();imported.addAll(next);screen="picker";message="已导入 $added 张图片"+if(rejected>0)"，$rejected 个文件无效或超出 30 张上限" else ""}
        }
    }
    fun rename(file:File,name:String)=work("正在重命名…") {store.rename(file,name);files=store.list();screen="files";message="文件已重命名"}
    fun open(file:File,index:Int=0) {
        if(busy!=null)return
        if(currentFile!=file || index==0){preview=null;pageCount=0;pageIndex=0}
        screen="viewer";currentFile=file
        work("正在加载页面…") {
            require(file.isFile && file.length()>0) {"文件不存在或为空，请返回列表刷新"}
            require(file.length()<=50L*1024*1024) {"内置预览支持 50 MB 以内的 PDF"}
            ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { renderer ->
                    require(renderer.pageCount>0) {"PDF 没有可显示的页面"}
                    val pageNumber=index.coerceIn(0,renderer.pageCount-1)
                    renderer.openPage(pageNumber).use {page->
                        val scale=minOf(1200f/page.width,1600f/page.height)
                        val bitmap=Bitmap.createBitmap(maxOf(1,(page.width*scale).toInt()),maxOf(1,(page.height*scale).toInt()),Bitmap.Config.ARGB_8888)
                        try { bitmap.eraseColor(Color.WHITE);page.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY) }
                        catch(e:Exception) {bitmap.recycle();throw e}
                        preview=bitmap;pageIndex=pageNumber;pageCount=renderer.pageCount
                    }
                }
            }
        }
    }
    override fun onCleared() { cleared=true;listener=null;executor.shutdownNow();super.onCleared() }
}
