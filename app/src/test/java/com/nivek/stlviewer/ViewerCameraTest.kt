package com.nivek.stlviewer

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.hypot

class ViewerCameraTest {
    private fun camera(zoom: Float = 1f) = ViewerCamera().apply {
        aspect = 1f
        restore(floatArrayOf(-62f, -28f, .4f, -.3f, zoom))
    }

    private fun screen(camera: ViewerCamera, point: FloatArray, width: Int = 1000, height: Int = 1000): DoubleArray {
        val m = FloatArray(16); camera.modelMatrix(m)
        val x = m[0].toDouble()*point[0]+m[4].toDouble()*point[1]+m[8].toDouble()*point[2]+m[12]
        val y = m[1].toDouble()*point[0]+m[5].toDouble()*point[1]+m[9].toDouble()*point[2]+m[13]
        return doubleArrayOf((x/camera.verticalExtent()/camera.aspect+1)*width/2, (1-y/camera.verticalExtent())*height/2)
    }

    @Test fun repeatedPinchesPassOldThirtyTimesCapAndCanZoomBackOut() {
        val c = camera()
        repeat(12) { c.pinch(500f,500f,500f,500f,2f,1000,1000) }
        assertEquals(4096.0,c.zoom,0.0)
        repeat(12) { c.pinch(500f,500f,500f,500f,.5f,1000,1000) }
        assertEquals(1.0,c.zoom,0.0)
        assertEquals(.4,c.panX,1e-7); assertEquals(-.3,c.panY,1e-7)
    }

    @Test fun offCenterPinchAndPanKeepTheModelPointBetweenFingers() {
        for ((width,height) in listOf(600 to 1200,1200 to 600)) {
            val c = camera(100f).apply { aspect=width.toFloat()/height }
            val point = floatArrayOf(.2f,-.3f,.5f)
            // Put this point at a visible off-center location before pinching.
            val first = screen(c,point,width,height)
            val units = c.verticalExtent()*2/height
            c.panX += (width*.7-first[0])*units; c.panY -= (height*.4-first[1])*units
            val before = screen(c,point,width,height)
            c.pinch(before[0].toFloat(),before[1].toFloat(),(before[0]+17).toFloat(),(before[1]-23).toFloat(),1.7f,width,height)
            val after = screen(c,point,width,height)
            assertEquals(before[0]+17,after[0],.01)
            assertEquals(before[1]-23,after[1],.01)
        }
    }

    @Test fun panDistanceStaysInScreenPixelsAtEveryZoom() {
        for (zoom in listOf(1f,30f,300f,3000f)) {
            val c = camera(zoom); val point=floatArrayOf(.3f,.1f,.5f)
            val before=screen(c,point)
            c.pinch(300f,500f,325f,490f,1f,1000,1000)
            val after=screen(c,point)
            assertEquals(25.0,after[0]-before[0],.03)
            assertEquals(-10.0,after[1]-before[1],.03)
        }
    }

    @Test fun closeUpRotationRemainsResponsiveAndKeepsTouchedDetailAnchored() {
        for (zoom in listOf(1f,30f,300f,3000f)) {
            val c=camera(zoom)
            val focus=floatArrayOf(.8f,-.3f,.6f)
            c.beginOrbit(focus)
            val before=screen(c,focus)
            val startYaw=c.yaw
            repeat(10) { c.rotate(25f,10f,1000,1000) }
            assertEquals(45.0,c.yaw-startYaw,1e-9)
            val after=screen(c,focus)
            assertTrue("Touched detail drifted at ${zoom}x",hypot(after[0]-before[0],after[1]-before[1])<.1)
        }
    }

    @Test fun nearbyDetailMovesPredictablyAroundTheSurfacePivot() {
        for(zoom in listOf(30f,300f,3000f)) {
            val c=camera(zoom); val focus=floatArrayOf(.8f,-.3f,.6f)
            c.beginOrbit(focus)
            // Geometry within the current view, rather than the distant corners of the entire model.
            val near=focus.copyOf().apply { this[0]+=(.5/zoom).toFloat() }
            val before=screen(c,near)
            c.rotate(3f,2f,1000,1000)
            val after=screen(c,near)
            assertTrue(hypot(after[0]-before[0],after[1]-before[1])<5)
        }
    }

    @Test fun rotationKeepsTheViewportCenterPivotInPlaceAfterPanning() {
        val c=ViewerCamera().apply { reset(flat=true); panX=-.8; panY=.3 }
        val point=floatArrayOf(.8f,-.3f,0f)
        c.rotate(100f,60f,1000,1000)
        val projected=screen(c,point)
        assertEquals(500.0,projected[0],.001); assertEquals(500.0,projected[1],.001)
    }

    @Test fun equalFractionOfScreenRotatesEquallyAcrossDensities() {
        val a=camera(60f); val b=camera(60f)
        a.rotate(40f,20f,500,1000); b.rotate(120f,60f,1500,3000)
        assertArrayEquals(a.snapshot(),b.snapshot(),1e-6f)
    }

    @Test fun saveRestoreAndResetRemainCompatible() {
        val c=camera(700f); c.rotate(10f,-20f,1000,1000)
        val state=c.snapshot(); val copy=ViewerCamera().apply { restore(state) }
        assertArrayEquals(state,copy.snapshot(),0f)
        copy.reset(flat=true)
        assertArrayEquals(floatArrayOf(0f,0f,0f,0f,1f),copy.snapshot(),0f)
        copy.reset()
        assertArrayEquals(floatArrayOf(-62f,-28f,0f,0f,1f),copy.snapshot(),0f)
    }

    @Test fun malformedGesturesAndSavedStateCannotBreakProjection() {
        val c=camera(); val before=c.snapshot()
        for(factor in listOf(Float.NaN,Float.POSITIVE_INFINITY,0f,-1f)) c.pinch(0f,0f,0f,0f,factor,1000,1000)
        c.restore(floatArrayOf(0f,0f,0f,0f,0f))
        c.restore(floatArrayOf(Float.NaN,0f,0f,0f,1f))
        c.restore(floatArrayOf(1f))
        assertArrayEquals(before,c.snapshot(),0f)
    }
}
