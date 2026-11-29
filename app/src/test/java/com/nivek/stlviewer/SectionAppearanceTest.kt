package com.nivek.stlviewer

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.LinearLayout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SectionAppearanceTest {
    @Test fun compactControlsRemainAccessibleInBothOrientations() {
        val controller=Robolectric.buildActivity(MainActivity::class.java).create();val activity=controller.get()
        fun view(name: String)=MainActivity::class.java.getDeclaredField(name).apply { isAccessible=true }.get(activity) as View
        try {
            view("empty").visibility=View.GONE
            view("sectionPanel").visibility=View.VISIBLE
            val root=view("rootLayout")
            val actions=view("sectionActions") as LinearLayout
            for((label,w,h) in listOf(Triple("landscape",800,380),Triple("portrait",380,800))) {
                activity.onConfigurationChanged(Configuration(activity.resources.configuration).apply {
                    orientation=if(w>h)Configuration.ORIENTATION_LANDSCAPE else Configuration.ORIENTATION_PORTRAIT
                    screenWidthDp=w;screenHeightDp=h
                })
                root.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY))
                root.layout(0,0,w,h)
                assertEquals(LinearLayout.HORIZONTAL,actions.orientation)
                for(i in 1..3) {
                    assertTrue(actions.getChildAt(i).height>=48)
                    assertFalse(actions.getChildAt(i).contentDescription.isNullOrEmpty())
                }
                if(w>h) { assertEquals(64,view("sectionSlider").width);assertNull(view("sectionPanel").background) }
                val output=File(File(requireNotNull(System.getProperty("cad.outputDir"))).parentFile,"ui/section-$label.png")
                requireNotNull(output.parentFile).mkdirs()
                val bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
                root.draw(Canvas(bitmap));output.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) };bitmap.recycle()
            }
        } finally {controller.destroy()}
    }
}
