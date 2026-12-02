import kotlin.math.*

/*
 * Smoothing of Im(eps) of ADACHI_MOD_GAUSS at the critical point E0 (Lamella #63, suspects A-B18 and B-21, owner
 * decision 2026-12-01). The smoothed value is a function of the wavelength: every step works on the internal grid of
 * the model (nodes criticalWavelength + k * h), not on the grid of the computation, so the result at a wavelength does
 * not depend on the grid, and the main window, Range and Randomization give the same values.
 */

/** The step h of the internal grid of the model, nm. */
const val SMOOTHING_GRID_STEP_NM = 1.0

/** How far to the left of the critical point the intersection is searched, nm. */
const val INTERSECTION_SEARCH_NM = 200.0

/** The half width W of the sigmoid of a step, nm. */
const val STEP_HALF_WIDTH_NM = 10.0

/** The range of the linear fit to the right of the critical point, nm. */
const val LINEAR_FIT_RANGE_NM = 50.0

/** The replacement of Im(eps) near the critical point; [at] gives the value at a wavelength. */
sealed class Smoothed {
  abstract fun at(wl: Double, raw: Double): Double

  /** No replacement: the line does not cross the spectrum within [INTERSECTION_SEARCH_NM]. */
  object None : Smoothed() {
    override fun at(wl: Double, raw: Double) = raw
  }

  /** A step down at the critical point: a sigmoid on (critical - W, critical + W). */
  data class Step(val critical: Double, val before: Double, val after: Double) : Smoothed() {
    override fun at(wl: Double, raw: Double): Double {
      val from = critical - STEP_HALF_WIDTH_NM
      if (!(wl > from && wl < critical + STEP_HALF_WIDTH_NM)) return raw
      val t = (wl - from) / (2.0 * STEP_HALF_WIDTH_NM)
      val sigmoid = 1.0 / (1.0 + exp(-10.0 * (t - 0.5)))
      return before + (after - before) * sigmoid
    }
  }

  /** A dip: the line fitted to the right of the critical point on (from, critical). */
  data class Line(val from: Double, val critical: Double, val slope: Double, val intercept: Double) : Smoothed() {
    override fun at(wl: Double, raw: Double) = if (wl > from && wl < critical) slope * wl + intercept else raw
  }
}

/**
 * Builds the replacement once for a layer: [modelIm] is Im(eps) of the model at a wavelength, nm.
 * The branch: Im(eps) at critical - h larger than at critical + h is a step, else a dip.
 */
fun smoothedImaginary(modelIm: (Double) -> Double, criticalWavelength: Double): Smoothed {
  val h = SMOOTHING_GRID_STEP_NM
  val node = { k: Int -> criticalWavelength + k * h }

  if (modelIm(node(-1)) > modelIm(node(1))) {
    return Smoothed.Step(
      criticalWavelength,
      modelIm(criticalWavelength - STEP_HALF_WIDTH_NM),
      modelIm(criticalWavelength + STEP_HALF_WIDTH_NM)
    )
  }

  // the nodes in (critical, critical + 50 nm]
  val fitCount = (LINEAR_FIT_RANGE_NM / h).toInt()
  val xs = (1..fitCount).map(node)
  val (slope, intercept) = linearRegression(xs, xs.map(modelIm))

  // the intersection to the left, from the critical point down to critical - L: the node before it
  val searchCount = (INTERSECTION_SEARCH_NM / h).toInt()
  for (k in 1 until searchCount) {
    val wl = node(-k)
    val wlPrev = node(-(k + 1))
    val diff = modelIm(wl) - (slope * wl + intercept)
    val diffPrev = modelIm(wlPrev) - (slope * wlPrev + intercept)
    if (diff * diffPrev <= 0) {
      return Smoothed.Line(wlPrev, criticalWavelength, slope, intercept)
    }
  }
  return Smoothed.None
}

/**
 * Least squares: (slope, intercept) of y = slope * x + intercept
 */
private fun linearRegression(x: List<Double>, y: List<Double>): Pair<Double, Double> {
  val n = x.size

  val sumX = x.sum()
  val sumY = y.sum()
  val sumXY = x.zip(y).sumOf { it.first * it.second }
  val sumX2 = x.sumOf { it * it }

  val slope = (n * sumXY - sumX * sumY) / (n * sumX2 - sumX * sumX)
  val intercept = (sumY - slope * sumX) / n

  return Pair(slope, intercept)
}
