package swati4star.createpdf

import android.app.AlertDialog
import android.content.ClipData
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.*
import android.view.*
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModelProvider
import java.io.File
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private lateinit var model: AppModel
    private lateinit var body: LinearLayout
    private val ink=Color.rgb(27,43,66)
    private val muted=Color.rgb(95,111,131)
    private val blue=Color.rgb(47,88,210)
    @Volatile private var revision=0
    private val thumbnails=Executors.newSingleThreadExecutor()
    internal var dialog: AlertDialog?=null
    private val importer=registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if(result.resultCode==RESULT_OK) {
            val data=result.data
            val uris=buildList {
                data?.clipData?.let { clip -> for(i in 0 until minOf(clip.itemCount,60))add(clip.getItemAt(i).uri) }
                if(isEmpty())data?.data?.let {add(it)}
            }
            if(uris.isEmpty())toast("未获取到图片，请重新选择")
            else model.importImages(uris,data?.flags ?: Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        model=ViewModelProvider(this)[AppModel::class.java]
        if(savedInstanceState!=null && !model.activityAttached) {
            model.imported.addAll(savedInstanceState.getStringArrayList("imports").orEmpty().map(Uri::parse).take(30))
            model.selected.addAll(savedInstanceState.getStringArrayList("selected").orEmpty().map(Uri::parse).take(30))
            model.screen=savedInstanceState.getString("screen")?.takeIf {it in listOf("home","create","picker","files","settings")} ?: "files"
        }
        model.activityAttached=true
        onBackPressedDispatcher.addCallback(this,object:OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if(model.busy!=null)toast("正在处理，请稍候")
                else if(model.screen=="home" || model.screen=="intro") {isEnabled=false;onBackPressedDispatcher.onBackPressed();isEnabled=true}
                else back()
            }
        })
    }
    override fun onStart() {super.onStart();model.listener={render();showMessage()};render();showMessage()}
    override fun onStop() {model.listener=null;super.onStop()}
    override fun onDestroy() {revision++;thumbnails.shutdownNow();dialog?.dismiss();dialog=null;super.onDestroy()}
    override fun onSaveInstanceState(out:Bundle) {
        out.putStringArrayList("imports",ArrayList(model.imported.map(Uri::toString)))
        out.putStringArrayList("selected",ArrayList(model.selected.map(Uri::toString)))
        out.putString("screen",model.screen);super.onSaveInstanceState(out)
    }
    private fun showMessage() {model.message?.let {toast(it);model.message=null}}
    private fun dp(value:Int)=(value*resources.displayMetrics.density).toInt()
    private fun rounded(color:Int,radius:Int=20)=GradientDrawable().apply {setColor(color);cornerRadius=dp(radius).toFloat()}
    private fun text(value:String,size:Float=16f,color:Int=ink,bold:Boolean=false)=TextView(this).apply {
        text=value;textSize=size;setTextColor(color);setPadding(0,dp(6),0,dp(6));if(bold)setTypeface(typeface,Typeface.BOLD)
    }
    private fun column()=LinearLayout(this).apply {orientation=LinearLayout.VERTICAL}
    private fun card():LinearLayout=column().apply {
        background=rounded(Color.WHITE);setPadding(dp(20),dp(14),dp(20),dp(16));elevation=dp(1).toFloat()
        body.addView(this,LinearLayout.LayoutParams(-1,-2).apply {bottomMargin=dp(16)})
    }
    private fun action(parent:LinearLayout,label:String,idValue:Int=View.NO_ID,primary:Boolean=false,enabled:Boolean=true,clicked:()->Unit):Button {
        return Button(this).apply {
            id=idValue;text=label;textSize=16f;isAllCaps=false;minHeight=dp(52);minimumWidth=0
            backgroundTintList=ColorStateList.valueOf(if(primary)blue else Color.rgb(234,240,255))
            setTextColor(if(primary)Color.WHITE else blue);isEnabled=enabled;alpha=if(enabled)1f else 0.45f
            setOnClickListener {if(model.busy==null)clicked()}
            parent.addView(this,LinearLayout.LayoutParams(-1,-2).apply {topMargin=dp(8)})
        }
    }
    private fun go(screen:String) {if(model.busy!=null)return;model.screen=screen;if(screen=="files")model.refresh() else render()}
    private fun back() {
        if(model.screen=="settings") {
            dialog=AlertDialog.Builder(this).setMessage("设置已保存，是否返回首页？")
                .setPositiveButton("确定"){_,_->go("home")}.setNegativeButton("取消",null).show()
        } else go(when(model.screen){"viewer"->"files";"picker"->"create";else->"home"})
    }
    private fun render() {
        if(isFinishing || isDestroyed)return
        revision++
        val root=column().apply {setBackgroundColor(Color.rgb(244,247,252));setPadding(dp(20),0,dp(20),0)}
        ViewCompat.setOnApplyWindowInsetsListener(root) {v,insets->
            val bars=insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(dp(20),bars.top,dp(20),bars.bottom);insets
        }
        val titles=mapOf("home" to "PDF 工作台","intro" to "欢迎使用","create" to "图片转 PDF","picker" to "选择图片","files" to "我的文档","settings" to "设置","viewer" to "文档预览")
        val bar=LinearLayout(this).apply {gravity=Gravity.CENTER_VERTICAL;minimumHeight=dp(64)}
        bar.addView(ImageButton(this).apply {
            setImageResource(if(model.screen=="home")android.R.drawable.ic_menu_sort_by_size else android.R.drawable.ic_media_previous)
            contentDescription=if(model.screen=="home")"打开菜单" else "返回"
            background=rounded(Color.WHITE,14);isEnabled=model.busy==null
            setOnClickListener {if(model.screen=="home")menu() else back()}
        },LinearLayout.LayoutParams(dp(44),dp(44)).apply {marginEnd=dp(14)})
        bar.addView(text(titles[model.screen] ?: "PDF 工作台",22f,bold=true),LinearLayout.LayoutParams(0,-2,1f));root.addView(bar)
        body=column().apply {setPadding(0,dp(16),0,dp(20))}
        root.addView(ScrollView(this).apply {isFillViewport=true;addView(body)},LinearLayout.LayoutParams(-1,0,1f))
        if(model.busy==null && model.screen in listOf("home","files","create","settings")) {
            val nav=LinearLayout(this).apply {gravity=Gravity.CENTER;setPadding(0,dp(8),0,dp(8))}
            listOf("home" to "首页","create" to "新建","files" to "文档").forEach {(screen,label)->
                nav.addView(text(label,15f,if(screen==model.screen)blue else muted,screen==model.screen).apply {
                    gravity=Gravity.CENTER;minHeight=dp(48);setOnClickListener {go(screen)}
                },LinearLayout.LayoutParams(0,-2,1f))
            };root.addView(nav)
        }
        setContentView(root);ViewCompat.requestApplyInsets(root)
        model.busy?.let {label->card().apply {addView(ProgressBar(this@MainActivity));addView(text(label,18f,bold=true));addView(text("请保持应用开启。处理完成后会自动更新。",14f,muted))};return}
        when(model.screen){"intro"->intro();"create"->creation();"picker"->picker();"files"->files();"settings"->settings();"viewer"->viewer();else->home()}
    }
    private fun home() {
        val hero=card().apply {background=rounded(blue)}
        hero.addView(text("让每一张照片\n成为清晰的文档",29f,Color.WHITE,true))
        hero.addView(text("本机处理 · 中文界面 · 随时分享",14f,Color.rgb(223,232,255)))
        body.addView(text("今天想做什么？",19f,bold=true))
        card().apply {addView(text("01   图片转 PDF",21f,bold=true));addView(text("导入照片，按选择顺序生成文档。",14f,muted));action(this,"图片转 PDF",R.id.option_name,true){go("create")}}
        card().apply {addView(text("02   我的文档",21f,bold=true));addView(text("已有 ${model.files.size} 份 PDF，可预览、重命名与分享。",14f,muted));action(this,"查看文件",R.id.option_name){go("files")}}
        action(body,"设置",R.id.option_name){go("settings")}
    }
    private fun intro() {
        card().apply {addView(text("把图片变成\n精美文档",32f,bold=true));addView(text("选择照片、生成 PDF，所有文档集中管理。首次使用可直接体验山景示例。",17f,muted))}
        action(body,"跳过",R.id.btn_skip,true) {
            model.prefs.edit().putBoolean("intro",true).apply();go("home")
            dialog=AlertDialog.Builder(this).setTitle("欢迎使用 PDF 制作工具").setMessage("文档保存在应用专属目录。是否先查看页面设置？").setPositiveButton("确定"){_,_->go("settings")}.setNegativeButton("稍后",null).show()
        }
    }
    private fun menu() {
        val list=column().apply{setPadding(dp(20),dp(8),dp(20),dp(12))}
        dialog=AlertDialog.Builder(this).setTitle("工作台菜单").setView(list).create()
        listOf("home" to "首页","create" to "图片转 PDF","files" to "查看文件","settings" to "设置").forEach {(screen,label)->action(list,label,R.id.design_menu_item_text){dialog?.dismiss();go(screen)}};dialog?.show()
    }
    private fun settings() {
        card().apply {
            addView(text("页面与排版",21f,bold=true))
            addView(Switch(this@MainActivity).apply {
                id=android.R.id.switch_widget;text="将图片适配到 A4 页面";textSize=16f;minHeight=dp(64)
                isChecked=model.prefs.getBoolean("a4",true);setOnCheckedChangeListener {_,value->model.prefs.edit().putBoolean("a4",value).apply()}
            })
            addView(text("开启后等比例居中，保留完整图片；关闭后按图片比例创建页面。设置立即保存。",14f,muted))
        }
        card().apply {addView(text("文档保存在本机",20f,bold=true));addView(text("分享时仅向所选应用授权读取。卸载应用会删除应用内的文档，请提前分享备份。",14f,muted))}
    }
    private fun creation() {
        card().apply {
            addView(text("01   选择图片",22f,bold=true));addView(text("已选择 ${model.selected.size} / 30 张",18f,blue,true));addView(text("每张图片一页，按勾选顺序排列。",14f,muted))
            action(this,if(model.selected.isEmpty())"选择图片" else "调整所选图片",R.id.addImages,true){go("picker")}
        }
        card().apply {
            addView(text("02   生成文档",22f,bold=true));addView(text(if(model.prefs.getBoolean("a4",true))"A4 页面 · 等比例适配" else "图片比例页面",14f,muted))
            action(this,"创建 PDF",R.id.pdfCreate,true,model.selected.isNotEmpty()){nameDialog()}
            if(model.selected.isEmpty())addView(text("请先选择至少一张图片。",14f,muted))
        }
    }
    private fun picker() {
        card().apply {addView(text("导入设备照片",21f,bold=true));addView(text("最多导入 30 张图片，不支持的文件会提示并跳过。",14f,muted));action(this,"从设备导入",primary=true){
            try {importer.launch(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {type="image/*";addCategory(Intent.CATEGORY_OPENABLE);putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)})}
            catch(_:Exception) {toast("未找到可用的文件选择器，请稍后重试")}
        }}
        if(model.imported.isNotEmpty())action(body,"移除导入图片，重新选择") {
            model.selected.removeAll(model.imported.toSet());model.imported.clear();render()
        }
        val apply=action(body,"应用(${model.selected.size})",R.id.button_apply,true,model.selected.isNotEmpty()){go("create")}
        (listOf(Uri.parse("demo:mountain"))+model.imported.toList()).forEachIndexed {index,uri->
            val row=card();val line=LinearLayout(this).apply {gravity=Gravity.CENTER_VERTICAL}
            val image=ImageView(this).apply {scaleType=ImageView.ScaleType.CENTER_CROP;background=rounded(Color.rgb(230,237,248),12);contentDescription=if(index==0)"山景示例" else "图片预览"}
            line.addView(image,LinearLayout.LayoutParams(dp(80),dp(80)).apply {marginEnd=dp(12)})
            val check=CheckBox(this).apply {
                id=R.id.check_view;text=if(index==0)"山景 · 示例" else "导入图片 $index";textSize=16f;isChecked=uri in model.selected
                setOnCheckedChangeListener {button,checked->
                    if(checked && model.selected.size>=30) {button.isChecked=false;toast("每次最多选择 30 张图片");return@setOnCheckedChangeListener}
                    if(checked)model.selected.add(uri) else model.selected.remove(uri)
                    apply.text="应用(${model.selected.size})";apply.isEnabled=model.selected.isNotEmpty();apply.alpha=if(apply.isEnabled)1f else 0.45f
                }
            }
            line.addView(check,LinearLayout.LayoutParams(0,-2,1f));row.addView(line);loadThumbnail(uri,image,check)
        }
    }
    private fun loadThumbnail(uri:Uri,image:ImageView,check:CheckBox) {
        val version=revision
        thumbnails.execute {
            if(version!=revision || isDestroyed)return@execute
            val b=try {model.store.bitmap(uri,240)}catch(_:Exception){null}catch(_:OutOfMemoryError){null}
            runOnUiThread {
                if(isDestroyed || version!=revision){b?.recycle();return@runOnUiThread}
                if(b!=null)image.setImageBitmap(b) else {image.setImageResource(android.R.drawable.ic_dialog_alert);check.isChecked=false;check.isEnabled=false;check.text="图片不可用，请重新导入"}
            }
        }
    }
    private fun nameDialog(original:File?=null) {
        val panel=column().apply {setPadding(dp(24),dp(8),dp(24),0)}
        panel.addView(text("支持中文名称；无需填写 .pdf 后缀。",14f,muted))
        val input=EditText(this).apply {
            id=android.R.id.input;setSingleLine();inputType=InputType.TYPE_CLASS_TEXT;filters=arrayOf(InputFilter.LengthFilter(180));hint="输入文档名称"
            setText(original?.nameWithoutExtension ?: "文档_${System.currentTimeMillis()}");setSelectAllOnFocus(true)
        };panel.addView(input)
        val helper=text("",13f,muted);panel.addView(helper)
        val d=AlertDialog.Builder(this).setTitle(if(original==null)"创建 PDF" else "重命名文件").setView(panel).setPositiveButton("确定",null).setNegativeButton("取消",null).create();dialog=d
        fun validate():File? = try {val file=model.store.target(input.text.toString());model.store.checkAvailable(file,original);input.error=null;helper.text="保存为：${file.name}";file}
            catch(e:Exception) {input.error=e.message ?: "文件名无效";helper.text="请修改名称后再确定";null}
        input.addTextChangedListener(object:TextWatcher {
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){validate()}
            override fun afterTextChanged(s:Editable?){}
        })
        d.show()
        run {
            d.getButton(AlertDialog.BUTTON_POSITIVE).apply {
                id=R.id.md_buttonDefaultPositive;setOnClickListener {
                    if(model.busy!=null)return@setOnClickListener
                    val target=validate() ?: return@setOnClickListener
                    d.dismiss();if(original==null)model.create(target.name) else model.rename(original,target.name)
                }
            };validate();input.requestFocus();d.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        }
    }
    private fun files() {
        body.addView(text("${model.files.size} 份文档",25f,bold=true));body.addView(text("点击文件名，预览、重命名或分享。",14f,muted))
        if(model.files.isEmpty())card().apply {addView(text("这里还没有文档",22f,bold=true));addView(text("从一张照片开始，创建你的第一份 PDF。",15f,muted));action(this,"去创建",primary=true){go("create")}}
        model.files.forEach {file->card().apply {
            val row=LinearLayout(this@MainActivity).apply {gravity=Gravity.CENTER_VERTICAL}
            row.addView(CheckBox(this@MainActivity).apply{id=R.id.checkbox;contentDescription="选择 ${file.name}"})
            row.addView(text(file.name,18f,bold=true).apply {id=R.id.fileName;minHeight=dp(48);setOnClickListener {actions(file)}},LinearLayout.LayoutParams(0,-2,1f));addView(row)
            addView(text("PDF  ·  ${maxOf(1,file.length()/1024)} KB  ·  本机保存",13f,muted))
        }}
        action(body,"刷新列表"){model.refresh()}
    }
    private fun actions(file:File) {
        if(!file.isFile){toast("文件已不存在，请刷新列表");model.refresh();return}
        val panel=column().apply{setPadding(dp(20),dp(8),dp(20),dp(16))};dialog=AlertDialog.Builder(this).setTitle(file.name).setView(panel).create()
        listOf("打开文件","重命名文件","分享文件").forEachIndexed {i,label->action(panel,label,R.id.md_title){dialog?.dismiss();when(i){0->model.open(file);1->nameDialog(file);else->share(file)}}};dialog?.show()
    }
    private fun viewer() {
        val file=model.currentFile ?: run {go("files");return};body.addView(text(file.name,21f,bold=true))
        if(model.preview==null || model.pageCount==0) {
            card().apply {addView(text("暂时无法预览",22f,bold=true));addView(text("文件可能已损坏、加密或无法访问。可返回列表重试。",15f,muted));action(this,"返回文档列表"){go("files")}};return
        }
        body.addView(text("第 ${model.pageIndex+1} / ${model.pageCount} 页",15f,blue,true))
        body.addView(ImageView(this).apply {setImageBitmap(model.preview);adjustViewBounds=true;contentDescription="PDF 第 ${model.pageIndex+1} 页"},LinearLayout.LayoutParams(-1,-2))
        action(body,"上一页",enabled=model.pageIndex>0){model.open(file,model.pageIndex-1)}
        action(body,"下一页",enabled=model.pageIndex<model.pageCount-1){model.open(file,model.pageIndex+1)}
        action(body,"分享文件"){share(file)}
    }
    private fun share(file:File) {
        try {
            require(file.isFile && file.length()>0)
            val uri=FileProvider.getUriForFile(this,"$packageName.files",file)
            val intent=Intent(Intent.ACTION_SEND).apply {type="application/pdf";putExtra(Intent.EXTRA_STREAM,uri);clipData=ClipData.newRawUri("PDF",uri);addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)}
            startActivity(Intent.createChooser(intent,"分享文件"))
        } catch(_:Exception) {toast("暂时无法分享，请检查文件是否存在及可用的分享应用")}
    }
    private fun toast(value:String) {if(!isFinishing && !isDestroyed)Toast.makeText(this,value,Toast.LENGTH_LONG).show()}
}
