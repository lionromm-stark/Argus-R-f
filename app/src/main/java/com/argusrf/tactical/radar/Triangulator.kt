package com.argusrf.tactical.radar

import kotlin.math.*

data class Fix(val lat: Double, val lon: Double, val cep: Double, val pairs: Int)

object Triangulator {
    private const val R = 6378137.0

    fun enu(lat: Double, lon: Double, lat0: Double, lon0: Double): DoubleArray {
        val x = Math.toRadians(lon - lon0) * R * cos(Math.toRadians(lat0))
        val y = Math.toRadians(lat - lat0) * R
        return doubleArrayOf(x, y)
    }

    fun solve(obs: List<Triple<Double, Double, Double>>): Fix? {
        if (obs.size < 2) return null
        val lat0 = obs.first().first
        val lon0 = obs.first().second
        val pts = mutableListOf<DoubleArray>()
        for (i in obs.indices) for (j in i + 1 until obs.size) {
            val a = enu(obs.get(i).first, obs.get(i).second, lat0, lon0)
            val b = enu(obs.get(j).first, obs.get(j).second, lat0, lon0)
            val u1x = sin(Math.toRadians(obs.get(i).third))
            val u1y = cos(Math.toRadians(obs.get(i).third))
            val u2x = sin(Math.toRadians(obs.get(j).third))
            val u2y = cos(Math.toRadians(obs.get(j).third))
            val den = u1x * u2y - u1y * u2x
            if (abs(den) < 0.02) continue
            val dx = b.get(0) - a.get(0)
            val dy = b.get(1) - a.get(1)
            val t = (dx * u2y - dy * u2x) / den
            if (t < 0 || t > 4000) continue
            pts += doubleArrayOf(a.get(0) + t * u1x, a.get(1) + t * u1y)
        }
        if (pts.isEmpty()) return null
        val cx = pts.map { it.get(0) }.average()
        val cy = pts.map { it.get(1) }.average()
        val cep = sqrt(pts.sumOf { (it.get(0) - cx).pow(2) + (it.get(1) - cy).pow(2) } / pts.size)
        return Fix(lat0 + Math.toDegrees(cy / R), lon0 + Math.toDegrees(cx / (R * cos(Math.toRadians(lat0)))), cep, pts.size)
    }
}
