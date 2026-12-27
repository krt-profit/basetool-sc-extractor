package com.basetool.bpextractor.refinery

import java.awt.image.BufferedImage
import kotlin.math.abs

/** Checks material-list coverage using a bright scrollbar thumb on a continuous, dimmer track. */
internal object ScrollCoverage {
    private const val RIGHT_EDGE = 0.9
    private val DIM_TRACK_TOP = 0.38..0.48
    private val DIM_TRACK_BOTTOM = 0.68..0.82
    private enum class Contrast(val track: Int, val thumb: Int) {
        BRIGHT(64, 180),
        DIM(34, 64),
    }

    private const val TRACK_PROBE_HEIGHT = 0.55
    private const val MIN_TRACK_HEIGHT = 0.18
    private const val MAX_TRACK_HEIGHT = 0.38
    private const val MAX_TRACK_WIDTH = 0.01
    private val THUMB_FRACTION = 0.1..0.9
    private const val EDGE_TOLERANCE = 0.025
    private const val LENGTH_TOLERANCE = 0.15

    /** Thumb coordinates relative to the track, independent of panel position and scale. */
    private data class Window(val start: Double, val end: Double) {
        val size get() = end - start

        fun agreesWith(other: Window): Boolean =
            abs(start - other.start) <= EDGE_TOLERANCE && abs(end - other.end) <= EDGE_TOLERANCE
    }

    /** Requires a consistent measurement for every capture and at least one uncovered row. */
    fun hasGap(reads: List<ImageRead>, panels: Map<String, BufferedImage>, disjoint: Boolean): Boolean {
        if (reads.isEmpty() || panels.size != reads.size) return false
        val windows = reads.map { read ->
            val panel = panels[read.imageName] ?: return false
            window(panel) ?: return false
        }.sortedBy { it.start }
        val longest = windows.maxOf { it.size }
        if (windows.minOf { it.size } < longest * (1 - LENGTH_TOLERANCE)) return false
        val visibleRows = reads.minOf { it.panel.rows.count { row -> !row.partial } }
        if (visibleRows == 0) return false
        val minGap = longest / visibleRows + EDGE_TOLERANCE
        if (windows.first().start > minGap || 1 - windows.maxOf { it.end } > minGap) return true
        if (!disjoint) return false
        var covered = windows.first().end
        for (next in windows.drop(1)) {
            if (next.start - covered > minGap) return true
            covered = maxOf(covered, next.end)
        }
        return false
    }

    private data class Track(val top: Int, val bottom: Int, val start: Int, val end: Int, val contrast: Contrast) {
        fun window(): Window {
            val length = (bottom - top).toDouble()
            return Window((start - top) / length, (end - top) / length)
        }
    }

    /** Only one narrow band of adjacent columns may describe the scrollbar. */
    private fun window(panel: BufferedImage): Window? {
        val tracks = mutableListOf<Track>()
        var previousX = -1
        for (x in panel.width / 2 until panel.width) {
            val candidate = column(panel, x, Contrast.BRIGHT)
                ?: if (x >= panel.width * RIGHT_EDGE) column(panel, x, Contrast.DIM) else null
            if (candidate == null) continue
            if (previousX >= 0 && x != previousX + 1) return null
            tracks += candidate
            previousX = x
        }
        if (tracks.size < 2 || tracks.size > panel.height * MAX_TRACK_WIDTH) return null
        val first = tracks.first().window()
        if (tracks.all { first.agreesWith(it.window()) }) return first
        if (previousX - tracks.lastIndex < panel.width * RIGHT_EDGE) return null
        return fadedWindow(tracks, panel.height)
    }

    /** A fading edge can shorten the track while the bright thumb stays at the same pixel coordinates. */
    private fun fadedWindow(tracks: List<Track>, height: Int): Window? {
        if (tracks.any { it.contrast != Contrast.BRIGHT }) return null
        val start = tracks.minOf { it.start }
        val end = tracks.maxOf { it.end }
        val spanning = tracks.filter { it.top <= start && end <= it.bottom }
        if (spanning.size <= tracks.size / 2) return null
        val tolerance = height * EDGE_TOLERANCE
        if (spanning.any { it.start - start > tolerance || end - it.end > tolerance }) return null

        // Each endpoint must be visible in a strict majority of columns spanning the thumb.
        val middle = spanning.size / 2
        val top = spanning.map { it.top }.sorted()[middle]
        val bottom = spanning.map { it.bottom }.sortedDescending()[middle]
        if (bottom - top < height * MIN_TRACK_HEIGHT || bottom - top > height * MAX_TRACK_HEIGHT) return null
        return Track(top, bottom, start, end, Contrast.BRIGHT).window().takeIf { it.size in THUMB_FRACTION }
    }

    /** The materials track straddles the middle of SETUP, below the method and above the costs. */
    private fun column(panel: BufferedImage, x: Int, contrast: Contrast): Track? {
        val height = panel.height
        val middle = (height * TRACK_PROBE_HEIGHT).toInt()
        if (intensity(panel, x, middle) < contrast.track) return null
        var top = middle
        while (top > 0 && intensity(panel, x, top - 1) >= contrast.track) top--
        var bottom = middle + 1
        while (bottom < height && intensity(panel, x, bottom) >= contrast.track) bottom++
        val length = (bottom - top).toDouble()
        if (length / height !in MIN_TRACK_HEIGHT..MAX_TRACK_HEIGHT) return null
        if (contrast == Contrast.DIM &&
            (top.toDouble() / height !in DIM_TRACK_TOP || bottom.toDouble() / height !in DIM_TRACK_BOTTOM)
        ) return null
        var start = top
        while (start < bottom && intensity(panel, x, start) < contrast.thumb) start++
        if (start == bottom) return null
        var end = start + 1
        while (end < bottom && intensity(panel, x, end) >= contrast.thumb) end++
        if ((end until bottom).any { intensity(panel, x, it) >= contrast.thumb }) return null
        return Track(top, bottom, start, end, contrast).takeIf { (end - start) / length in THUMB_FRACTION }
    }

    private fun intensity(panel: BufferedImage, x: Int, y: Int): Int {
        val rgb = panel.getRGB(x, y)
        return minOf((rgb shr 16) and 255, (rgb shr 8) and 255, rgb and 255)
    }
}
