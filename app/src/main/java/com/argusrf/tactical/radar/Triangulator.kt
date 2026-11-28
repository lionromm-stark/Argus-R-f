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
        val lat0 = obs.first().first; val lon0 = obs.first().second
        val pts = mutableListOf<DoubleArray>()
        for (i in obs.indices) for (j in i + 1 until obs.size) {
            val a = enu(obs[i].first, obs[i].second, lat0, lon0)
            val b = enu(obs[j].first, obs[j].second, lat0, lon0)
            val u1 = doubleArrayOf(sin(Math.toRadians(obs[i].third)), cos(Math.toRadians(obs[i].third)))
            val u2 = doubleArrayOf(sin(Math.toRadians(obs[j].third)), cos(Math.toRadians(obs[j].third)))
            val den = u1[0] * u2[1] - u1[1] * u2[0]
            if (abs(den) < 0.02) continue
            val d = doubleArrayOf(b[0] - a[0], b[1] - a[1])
            val t = (d[0] * u2[1] - d[1] * u2[0]) / den
            if (t < 0 || t > 4000) continue
            pts += doubleArrayOf(a[0] + t * u1[0], a[1] + t * u1[1])
        }
        if (pts.isEmpty()) return null
        val cx = pts.map { it[0] }.average(); val cy = pts.map { it[1] }.average()
        val cep = sqrt(pts.sumOf { (it[0] - cx).pow(2) + (it[1] - cy).pow(2) } / pts.size)
        return Fix(lat0 + Math.toDegrees(cy / R), lon0 + Math.toDegrees(cx / (R * cos(Math.toRadians(lat0)))), cep, pts.size)
    }
}
