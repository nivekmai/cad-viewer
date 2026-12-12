package com.nivek.stlviewer

import android.opengl.Matrix
import android.view.MotionEvent
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.hypot

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class NavigationIntegrationTest {
    @Test fun actualTouchesZoomPastTheCapAndLiftingAFingerDoesNotJump() {
        val controller=Robolectric.buildActivity(MainActivity::class.java).create()
        try {
            val view=MainActivity::class.java.getDeclaredField("model").apply { isAccessible=true }.get(controller.get()) as ModelView
            view.layout(0,0,1000,1000)
            fun flush() {
                val latch=CountDownLatch(1); view.queueEvent { latch.countDown() }
                assertTrue(latch.await(5,TimeUnit.SECONDS))
            }
            var time=1000L
            fun touch(action: Int,vararg x: Float) {
                val props=Array(x.size) { i -> MotionEvent.PointerProperties().apply { id=i; toolType=MotionEvent.TOOL_TYPE_FINGER } }
                val coords=Array(x.size) { i -> MotionEvent.PointerCoords().apply { this.x=x[i]; y=500f; pressure=1f; size=1f } }
                val event=MotionEvent.obtain(1000L,time,action,x.size,props,coords,0,0,1f,1f,0,0,0,0)
                view.onTouchEvent(event); event.recycle(); time+=20; flush()
            }
            view.restore(floatArrayOf(-62f,-28f,0f,0f,30f)); flush()
            touch(MotionEvent.ACTION_DOWN,200f)
            touch(MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),200f,300f)
            touch(MotionEvent.ACTION_MOVE,100f,400f)
            assertEquals(90f,view.camera()[4],1e-4f)
            val pinched=view.camera()
            touch(MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),100f,400f)
            touch(MotionEvent.ACTION_MOVE,400f)
            assertArrayEquals(pinched,view.camera(),0f)
            touch(MotionEvent.ACTION_MOVE,403f)
            assertEquals(pinched[1]+.006f,view.camera()[1],1e-5f)
            touch(MotionEvent.ACTION_UP,403f)
        } finally { controller.destroy() }
    }

    @Test fun cameraMatrixMatchesExistingOrientationAndSectionUnprojection() {
        val camera=ViewerCamera().apply { restore(floatArrayOf(-62f,-28f,.4f,-.3f,100f)) }
        val expected=FloatArray(16)
        Matrix.setIdentityM(expected,0); Matrix.translateM(expected,0,.4f,-.3f,0f)
        Matrix.rotateM(expected,0,-62f,1f,0f,0f); Matrix.rotateM(expected,0,-28f,0f,0f,1f)
        val actual=FloatArray(16); camera.modelMatrix(actual)
        assertArrayEquals(expected,actual,1e-6f)
        camera.pinch(600f,450f,610f,470f,2f,1000,1000)
        camera.rotate(3f,-4f,1000,1000); camera.modelMatrix(actual)
        val inv=FloatArray(16); assertTrue(Matrix.invertM(inv,0,actual,0))
        val point=floatArrayOf(.2f,-.3f,.1f,1f); val eye=FloatArray(4); val restored=FloatArray(4)
        Matrix.multiplyMV(eye,0,actual,0,point,0)
        Matrix.multiplyMV(restored,0,inv,0,eye,0)
        assertArrayEquals(point,restored,1e-6f)
    }

    /** Optional local regression input; private models and derived data are never committed. */
    @Test fun privateConvertedModelHasStableCloseUpNavigation() {
        val path=System.getenv("CAD_NAVIGATION_MODEL")
        assumeTrue(path!=null)
        val mesh=CadMeshParser.read(File(requireNotNull(path)))
        assertTrue(mesh.triangles>0)
        val points=ArrayList<FloatArray>()
        fun sample(data: java.nio.FloatBuffer,first: Int,count: Int,transform: FloatArray?) {
            for(i in 0 until count step maxOf(1,count/256)) {
                val offset=(first+i)*6
                val p=floatArrayOf(data.get(offset),data.get(offset+1),data.get(offset+2),1f)
                if(transform==null) points.add(p) else {
                    val world=FloatArray(4); Matrix.multiplyMV(world,0,transform,0,p,0); points.add(world)
                }
            }
        }
        sample(mesh.data,0,mesh.data.capacity()/6,null)
        mesh.resourceData?.let { data -> for(r in mesh.resources) for(instance in r.instances) sample(data,r.first,r.count,instance) }
        assertTrue(points.isNotEmpty())
        for(zoom in listOf(30f,300f,3000f)) {
            val camera=ViewerCamera().apply { restore(floatArrayOf(-62f,-28f,.4f,-.3f,zoom)) }
            val before=FloatArray(16); camera.modelMatrix(before)
            camera.rotate(3f,2f,1000,1000)
            val after=FloatArray(16); camera.modelMatrix(after)
            val a=FloatArray(4); val b=FloatArray(4)
            var maximum=0.0
            for(point in points) {
                Matrix.multiplyMV(a,0,before,0,point,0); Matrix.multiplyMV(b,0,after,0,point,0)
                val pixels=hypot((b[0]-a[0]).toDouble(),(b[1]-a[1]).toDouble())*500/camera.verticalExtent()
                maximum=maxOf(maximum,pixels)
            }
            assertTrue("A small drag displaced geometry by $maximum px at ${zoom}x",maximum<10)
            println("Private navigation regression: ${zoom}x, maximum displacement $maximum pixels")
        }
    }
}
