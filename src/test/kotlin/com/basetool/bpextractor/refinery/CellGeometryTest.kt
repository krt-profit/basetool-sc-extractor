package com.basetool.bpextractor.refinery

import com.basetool.bpextractor.refinery.TextDetector.Box
import java.awt.Color
import java.awt.image.BufferedImage
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class CellGeometryTest {
    private val image = BufferedImage(200, 80, BufferedImage.TYPE_INT_RGB)
    private val left = Box(10, 10, 30, 30)
    private val box = Box(70, 15, 130, 35)
    private val right = Box(170, 20, 190, 40)

    @Test
    fun `a sloping baseline becomes horizontal between two consistent neighbours`() {
        for (x in box.x0 until box.x1) {
            val rise = ((x - left.cx) / 16.0).roundToInt()
            image.setRGB(x, 20 + rise, Color.WHITE.rgb)
        }
        val crop = assertNotNull(CellGeometry.rectify(image, box, left, right))
        for (x in 0 until crop.width) assertEquals(Color.WHITE.rgb, crop.getRGB(x, 10))
    }

    @Test
    fun `unreliable corners and extrapolated cells retain the original crop`() {
        assertNull(CellGeometry.rectify(image, box, left, right.copy(y0 = 10, y1 = 30)))
        assertNull(CellGeometry.rectify(image, box, left, right.copy(y1 = 28)))
        assertNull(CellGeometry.rectify(image, box, left, right.copy(y0 = 15)))
        assertNull(CellGeometry.rectify(image, left, box, right))
    }
}
