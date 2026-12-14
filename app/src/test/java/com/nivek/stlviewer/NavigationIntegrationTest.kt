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
    @Test fun orbitPicksFrontSurfaceAndHonorsSectionCutAndFlip() {
        val controller=Robolectric.buildActivity(MainActivity::class.java).create()
        try {
            val view=MainActivity::class.java.getDeclaredField("model").apply { isAccessible=true }.get(controller.get()) as ModelView
            val scene=ModelView::class.java.getDeclaredField("scene").apply { isAccessible=true }.get(view)!!
            fun field(name: String)=scene.javaClass.getDeclaredField(name).apply { isAccessible=true }
            val mesh=StlParser.Mesh(floatArrayOf(-1f,-1f,1f,1f,-1f,1f,0f,1f,1f,
                -1f,-1f,-1f,1f,-1f,-1f,0f,1f,-1f),18)
            view.layout(0,0,1000,1000)
            fun flush() {
                val done=CountDownLatch(1); view.queueEvent { done.countDown() }
                assertTrue(done.await(10,TimeUnit.SECONDS))
            }
            var time=1000L
            for((enabled,sign,z) in listOf(Triple(false,1f,1f),Triple(true,1f,-1f),Triple(true,-1f,1f))) {
                view.restore(floatArrayOf(0f,0f,0f,0f,300f))
                view.queueEvent {
                    field("mesh").set(scene,mesh)
                    field("clipEnabled").set(scene,enabled); field("clipSign").set(scene,sign)
                    field("clipPlane").set(scene,floatArrayOf(0f,0f,1f,0f))
                }
                flush()
                for((action,y) in listOf(MotionEvent.ACTION_DOWN to 500f, MotionEvent.ACTION_MOVE to 750f, MotionEvent.ACTION_UP to 750f)) {
                    val event=MotionEvent.obtain(time,time,action,500f,y,0)
                    view.onTouchEvent(event); event.recycle(); time+=1000; flush()
                }
                val camera=field("camera").get(scene) as ViewerCamera
                assertEquals(45.0,camera.pitch,1e-8)
                val matrix=FloatArray(16); camera.modelMatrix(matrix)
                val projected=FloatArray(4)
                Matrix.multiplyMV(projected,0,matrix,0,floatArrayOf(0f,0f,z,1f),0)
                assertEquals(0f,projected[0],1e-6f); assertEquals(0f,projected[1],1e-6f)
                assertEquals(enabled,field("clipEnabled").get(scene))
                assertEquals(sign,field("clipSign").get(scene))
            }
        } finally { controller.destroy() }
    }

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
            assertEquals(pinched[1]+.54f,view.camera()[1],1e-5f)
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
            var maximum=0.0
            for(point in points.filterIndexed { i,_ -> i%50==0 }) {
                val camera=ViewerCamera().apply { restore(floatArrayOf(-62f,-28f,.4f,-.3f,zoom)) }
                camera.beginOrbit(point)
                val before=FloatArray(16); camera.modelMatrix(before)
                repeat(10) { camera.rotate(25f,10f,1000,1000) }
                assertEquals(17.0,camera.yaw,1e-8)
                val after=FloatArray(16); camera.modelMatrix(after)
                val a=FloatArray(4); val b=FloatArray(4)
                Matrix.multiplyMV(a,0,before,0,point,0); Matrix.multiplyMV(b,0,after,0,point,0)
                val pixels=hypot((b[0]-a[0]).toDouble(),(b[1]-a[1]).toDouble())*500/camera.verticalExtent()
                maximum=maxOf(maximum,pixels)
            }
            assertTrue("Orbit pivot drifted by $maximum px at ${zoom}x",maximum<.5)
            println("Private orbit regression: ${zoom}x, 45 degree turn, pivot drift $maximum pixels")
        }
    }
}
