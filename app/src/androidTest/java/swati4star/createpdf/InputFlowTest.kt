package swati4star.createpdf

import android.graphics.Bitmap
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

/** Exercises real view callbacks on the UI thread, without legacy input injection. */
@RunWith(AndroidJUnit4::class)
class InputFlowTest {
    @Test fun invalidNamesRemainEditableAndValidDocumentSurvivesRecreation() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val prefs=context.getSharedPreferences("settings",0)
        val oldIntro=prefs.getBoolean("intro",false)
        prefs.edit().putBoolean("intro",true).commit()
        val name="界面验证_${UUID.randomUUID()}"
        val renamed="重命名_${UUID.randomUUID()}"
        val created=File(context.filesDir,"documents/$name.pdf")
        val target=File(context.filesDir,"documents/$renamed.pdf")
        try {
            ActivityScenario.launch(MainActivity::class.java).use {scenario->
                waitReady(scenario);screenshot("ui-home.png")
                scenario.onActivity {a->
                    val m=ViewModelProvider(a)[AppModel::class.java];m.screen="create";m.listener?.invoke()
                    assertFalse(a.findViewById<View>(R.id.pdfCreate).isEnabled)
                    a.findViewById<View>(R.id.addImages).performClick()
                    a.findViewById<CheckBox>(R.id.check_view).performClick()
                    a.findViewById<View>(R.id.button_apply).performClick()
                    a.findViewById<View>(R.id.pdfCreate).performClick()
                    val input=a.dialog!!.findViewById<EditText>(android.R.id.input)!!
                    input.setText("   ");a.dialog!!.getButton(-1).performClick()
                    assertEquals("请输入文件名",input.error.toString());assertTrue(a.dialog!!.isShowing)
                    input.setText("../escape");a.dialog!!.getButton(-1).performClick()
                    assertNotNull(input.error);assertTrue(a.dialog!!.isShowing)
                }
                screenshot("ui-invalid-name.png")
                scenario.onActivity {a->
                    val input=a.dialog!!.findViewById<EditText>(android.R.id.input)!!
                    input.setText(name);a.dialog!!.getButton(-1).performClick()
                    // Repeated submissions cannot start a second job.
                    ViewModelProvider(a)[AppModel::class.java].create(name)
                }
                waitReady(scenario);assertTrue(created.exists())
                scenario.onActivity {a->
                    find(a.window.decorView,"$name.pdf").performClick()
                    find(a.dialog!!.window!!.decorView,"打开文件").performClick()
                }
                waitReady(scenario)
                scenario.onActivity { assertEquals(1,ViewModelProvider(it)[AppModel::class.java].pageCount) }
                scenario.recreate();waitReady(scenario)
                scenario.onActivity {a->assertEquals("第 1 / 1 页",(find(a.window.decorView,"第 1 / 1 页") as TextView).text.toString())}
                screenshot("ui-viewer.png")
                scenario.onActivity {it.onBackPressedDispatcher.onBackPressed()}
                waitReady(scenario)
                scenario.onActivity {a->
                    find(a.window.decorView,"$name.pdf").performClick()
                    find(a.dialog!!.window!!.decorView,"重命名文件").performClick()
                    val renameInput=a.dialog!!.findViewById<EditText>(android.R.id.input)!!
                    renameInput.setText(renamed)
                    assertNull("Rename validation: ${renameInput.error}",renameInput.error)
                    a.dialog!!.getButton(-1).performClick()
                    assertFalse("Rename dialog did not submit: ${renameInput.error}",a.dialog!!.isShowing)
                }
                waitReady(scenario);assertFalse("Original remains after rename",created.exists());assertTrue("Renamed target missing",target.exists())
            }
        } finally {created.delete();target.delete();prefs.edit().putBoolean("intro",oldIntro).commit()}
    }
    private fun find(root:View,label:String):View {
        fun visit(view:View):View? {
            if(view is TextView && view.text.toString()==label)return view
            if(view is ViewGroup)for(i in 0 until view.childCount)visit(view.getChildAt(i))?.let {return it}
            return null
        }
        return visit(root) ?: throw AssertionError("Missing visible control: $label")
    }
    private fun screenshot(name:String) {
        val instrumentation=InstrumentationRegistry.getInstrumentation();instrumentation.waitForIdleSync()
        SystemClock.sleep(250)
        val image=instrumentation.uiAutomation.takeScreenshot() ?: return
        try {File(instrumentation.targetContext.getExternalFilesDir(null),name).outputStream().use {image.compress(Bitmap.CompressFormat.PNG,100,it)}}finally {image.recycle()}
    }
    private fun waitReady(scenario:ActivityScenario<MainActivity>) {
        val deadline=SystemClock.uptimeMillis()+15000
        while(SystemClock.uptimeMillis()<deadline) {
            var ready=false
            scenario.onActivity {ready=ViewModelProvider(it)[AppModel::class.java].busy==null}
            if(ready){InstrumentationRegistry.getInstrumentation().waitForIdleSync();return}
            SystemClock.sleep(80)
        }
        fail("Background task did not finish in time")
    }
}
