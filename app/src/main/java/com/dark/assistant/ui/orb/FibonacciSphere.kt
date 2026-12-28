package com.dark.assistant.ui.orb

import kotlin.math.*

class Point3(val x: Float, val y: Float, val z: Float)

// Evenly spaced points on a unit sphere.
fun fibonacciSphere(count: Int = 700): List<Point3> {
    val goldenAngle = PI * (3.0 - sqrt(5.0))
    return List(count) { i ->
        val y = 1.0 - 2.0 * (i + 0.5) / count
        val r = sqrt(1.0 - y * y)
        val a = i * goldenAngle
        Point3((cos(a) * r).toFloat(), y.toFloat(), (sin(a) * r).toFloat())
    }
}
