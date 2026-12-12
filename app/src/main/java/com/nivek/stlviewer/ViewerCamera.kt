package com.nivek.stlviewer

import kotlin.math.cos
import kotlin.math.sin

/** Shared orthographic navigation for every importer. All distances are in normalized model space. */
internal class ViewerCamera {
    var pitch = -62.0
    var yaw = -28.0
    var panX = 0.0
    var panY = 0.0
    var zoom = 1.0
        private set
    var aspect = 1f

    fun reset(flat: Boolean = false) {
        pitch = if (flat) 0.0 else -62.0
        yaw = if (flat) 0.0 else -28.0
        panX = 0.0; panY = 0.0; zoom = 1.0
    }

    fun verticalExtent(): Float = (1.9 / minOf(1f, aspect) / zoom).toFloat()

    fun snapshot() = floatArrayOf(pitch.toFloat(), yaw.toFloat(), panX.toFloat(), panY.toFloat(), zoom.toFloat())

    fun restore(state: FloatArray?) {
        if (state == null || state.size != 5 || state.any { !it.isFinite() } || !validZoom(state[4].toDouble())) return
        pitch = state[0].toDouble(); yaw = state[1].toDouble()
        panX = state[2].toDouble(); panY = state[3].toDouble(); zoom = state[4].toDouble()
    }

    // Reject only values the Float projection/state cannot represent, not a magnification cutoff.
    private fun validZoom(value: Double): Boolean {
        val extent = (1.9 / minOf(1f, aspect) / value).toFloat()
        return value > 0 && value.toFloat().isFinite() && extent > 0f &&
            extent.isFinite() && (extent * aspect).isFinite()
    }

    /** Keep the same model point under the moving pinch midpoint, including simultaneous pan. */
    fun pinch(oldX: Float, oldY: Float, x: Float, y: Float, factor: Float, width: Int, height: Int) {
        if (width <= 0 || height <= 0 || !factor.isFinite() || factor <= 0f) return
        val before = verticalExtent().toDouble()
        val next = zoom * factor
        if (validZoom(next)) zoom = next
        val after = verticalExtent().toDouble()
        panX += (2.0 * x / width - 1) * after * aspect - (2.0 * oldX / width - 1) * before * aspect
        panY += (1 - 2.0 * y / height) * after - (1 - 2.0 * oldY / height) * before
    }

    /** Orbit around the viewport center at model-center depth. Scale angular motion with zoom
     * so nearby detail cannot sweep across the screen with a tiny drag. This is constant-time:
     * no ray-cast over a large mesh on each gesture, and it also works for drawings/point clouds. */
    fun rotate(dx: Float, dy: Float, width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        val p = Math.toRadians(pitch); val y = Math.toRadians(yaw)
        val cp = cos(p); val sp = sin(p); val cy = cos(y); val sy = sin(y)
        // Inverse rotation of (-panX, -panY, 0): the current viewport center in model space.
        val fx = -panX * cy - panY * cp * sy
        val fy = panX * sy - panY * cp * cy
        val fz = panY * sp
        val degreesPerPixel = 180.0 / minOf(width, height) / maxOf(1.0, zoom)
        yaw = (yaw + dx * degreesPerPixel) % 360.0
        pitch = (pitch + dy * degreesPerPixel) % 360.0
        val np = Math.toRadians(pitch); val ny = Math.toRadians(yaw)
        panX = -(cos(ny) * fx - sin(ny) * fy)
        panY = -(cos(np) * (sin(ny) * fx + cos(ny) * fy) - sin(np) * fz)
    }

    /** Same matrix for drawing and section picking; calculate in Double before the GPU upload. */
    fun modelMatrix(out: FloatArray) {
        val p = Math.toRadians(pitch); val y = Math.toRadians(yaw)
        val cp = cos(p); val sp = sin(p); val cy = cos(y); val sy = sin(y)
        out.fill(0f)
        out[0] = cy.toFloat(); out[1] = (cp * sy).toFloat(); out[2] = (sp * sy).toFloat()
        out[4] = (-sy).toFloat(); out[5] = (cp * cy).toFloat(); out[6] = (sp * cy).toFloat()
        out[9] = (-sp).toFloat(); out[10] = cp.toFloat()
        out[12] = panX.toFloat(); out[13] = panY.toFloat(); out[15] = 1f
    }
}
