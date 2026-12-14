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
    private var orbitPoint: DoubleArray? = null

    fun reset(flat: Boolean = false) {
        pitch = if (flat) 0.0 else -62.0
        yaw = if (flat) 0.0 else -28.0
        panX = 0.0; panY = 0.0; zoom = 1.0; orbitPoint = null
    }

    fun verticalExtent(): Float = (1.9 / minOf(1f, aspect) / zoom).toFloat()

    fun snapshot() = floatArrayOf(pitch.toFloat(), yaw.toFloat(), panX.toFloat(), panY.toFloat(), zoom.toFloat())

    fun restore(state: FloatArray?) {
        if (state == null || state.size != 5 || state.any { !it.isFinite() } || !validZoom(state[4].toDouble())) return
        pitch = state[0].toDouble(); yaw = state[1].toDouble()
        panX = state[2].toDouble(); panY = state[3].toDouble(); zoom = state[4].toDouble(); orbitPoint = null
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

    /** Select once per drag. Empty space uses the viewport center at the last focus depth. */
    fun beginOrbit(point: FloatArray?) {
        if (point != null) {
            orbitPoint = DoubleArray(3) { point[it].toDouble() }
            return
        }
        val p = Math.toRadians(pitch); val y = Math.toRadians(yaw)
        val cp = cos(p); val sp = sin(p); val cy = cos(y); val sy = sin(y)
        val depth = orbitPoint?.let { sp * (sy * it[0] + cy * it[1]) + cp * it[2] } ?: 0.0
        orbitPoint = doubleArrayOf(
            -panX * cy - panY * cp * sy + depth * sp * sy,
            panX * sy - panY * cp * cy + depth * sp * cy,
            panY * sp + depth * cp
        )
    }

    /** Constant angular response at every zoom, keeping the picked detail at its screen position. */
    fun rotate(dx: Float, dy: Float, width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        if (orbitPoint == null) beginOrbit(null)
        val focus = requireNotNull(orbitPoint)
        val fx = focus[0]; val fy = focus[1]; val fz = focus[2]
        val p = Math.toRadians(pitch); val y = Math.toRadians(yaw)
        val oldX = cos(y) * fx - sin(y) * fy
        val oldY = cos(p) * (sin(y) * fx + cos(y) * fy) - sin(p) * fz
        val degreesPerPixel = 180.0 / minOf(width, height)
        yaw = (yaw + dx * degreesPerPixel) % 360.0
        pitch = (pitch + dy * degreesPerPixel) % 360.0
        val np = Math.toRadians(pitch); val ny = Math.toRadians(yaw)
        panX += oldX - (cos(ny) * fx - sin(ny) * fy)
        panY += oldY - (cos(np) * (sin(ny) * fx + cos(ny) * fy) - sin(np) * fz)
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
