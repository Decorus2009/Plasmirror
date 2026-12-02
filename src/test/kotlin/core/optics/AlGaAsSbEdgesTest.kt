package core.optics

import core.optics.material.AlGaAsSb.AlGaAsSbAdachiModelWithTemperatureDependence
import core.optics.material.AlGaAsSb.CriticalPoints
import core.optics.material.AlGaAsSb.Table_II
import core.optics.material.AlGaAsSb.Table_V
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test
import kotlin.math.abs
import kotlin.test.assertTrue

/**
 * Lamella #63, suspect A-B12 (owner decision 2026-12-01, Lamella #5, #40): the critical point energies of
 * Al(x)Ga(1-x)As(y)Sb(1-y), J. Appl. Phys. 102, 014504 (2007): inside the square of compositions eq. (16), on an edge
 * (exactly one of x, y is 0 or 1) the ternary eq. (15), in a corner the binary of Table II (with Varshni); no shift
 * by 1e-7. Source of truth: eq. (15) written here independently and the values of Table II.
 */
internal class AlGaAsSbEdgesTest {

  private val transitions = listOf(
    CriticalPoints.E0, CriticalPoints.E0Delta0, CriticalPoints.E1, CriticalPoints.Delta1,
    CriticalPoints.E1Delta1, CriticalPoints.E2, CriticalPoints.EIndirect
  )
  private val temperatures = listOf(10.0, 300.0)

  private fun energy(transition: String, x: Double, y: Double, t: Double): Double {
    val model = AlGaAsSbAdachiModelWithTemperatureDependence(1.5, x, y, t)
    val method = model.javaClass.getDeclaredMethod("energy", String::class.java).apply { isAccessible = true }
    return method.invoke(model, transition) as Double
  }

  private fun binary(values: Map<String, Table_II.Record>, transition: String, t: Double) =
    values.getValue(transition).energyAt(t)

  /** eq. (15) */
  private fun ternary(f: Double, bAC: Double, bBC: Double, bowing: Double) = f * bAC + (1.0 - f) * bBC - f * (1 - f) * bowing

  private fun edge(transition: String, x: Double, y: Double, t: Double): Double {
    val b = Table_V.values.getValue(transition)
    val alAs = binary(Table_II.AlAsValues, transition, t)
    val alSb = binary(Table_II.AlSbValues, transition, t)
    val gaAs = binary(Table_II.GaAsValues, transition, t)
    val gaSb = binary(Table_II.GaSbValues, transition, t)
    return when {
      y == 1.0 -> ternary(x, alAs, gaAs, b.AlGaAsValue)
      y == 0.0 -> ternary(x, alSb, gaSb, b.AlGaSbValue)
      x == 1.0 -> ternary(y, alAs, alSb, b.AlAsSbValue)
      else -> ternary(y, gaAs, gaSb, b.GaAsSbValue)
    }
  }

  @Test
  fun `a corner is the binary of Table II`() {
    temperatures.forEach { t ->
      transitions.forEach { tr ->
        listOf(
          Triple(1.0, 1.0, Table_II.AlAsValues), Triple(1.0, 0.0, Table_II.AlSbValues),
          Triple(0.0, 1.0, Table_II.GaAsValues), Triple(0.0, 0.0, Table_II.GaSbValues)
        ).forEach { (x, y, values) ->
          assertThat("$tr x=$x y=$y T=$t", energy(tr, x, y, t), equalTo(binary(values, tr, t)))
        }
      }
    }
  }

  @Test
  fun `an edge is the ternary of eq 15`() {
    temperatures.forEach { t ->
      transitions.forEach { tr ->
        listOf(0.3, 0.7).forEach { f ->
          listOf(f to 1.0, f to 0.0, 1.0 to f, 0.0 to f).forEach { (x, y) ->
            assertThat("$tr x=$x y=$y T=$t", energy(tr, x, y, t), equalTo(edge(tr, x, y, t)))
          }
        }
      }
    }
  }

  @Test
  fun `the energies have no jump at an edge`() {
    temperatures.forEach { t ->
      transitions.forEach { tr ->
        listOf(1e-3, 1e-6, 1e-9).forEach { d ->
          listOf(
            Pair(0.4 to 0.0, 0.4 to d), Pair(0.4 to 1.0, 0.4 to 1.0 - d),
            Pair(0.0 to 0.4, d to 0.4), Pair(1.0 to 0.4, 1.0 - d to 0.4)
          ).forEach { (onEdge, inside) ->
            val jump = abs(energy(tr, onEdge.first, onEdge.second, t) - energy(tr, inside.first, inside.second, t))
            assertTrue(jump <= 10.0 * d, "$tr $onEdge -> $inside T=$t: $jump")
          }
        }
      }
    }
  }

  @Test
  fun `a corner is approached from inside`() {
    val d = 1e-12
    temperatures.forEach { t ->
      transitions.forEach { tr ->
        listOf(0.0 to 0.0, 0.0 to 1.0, 1.0 to 0.0, 1.0 to 1.0).forEach { (cx, cy) ->
          val corner = energy(tr, cx, cy, t)
          val toward = { c: Double, s: Double -> if (c == 0.0) s else 1.0 - s }
          listOf(d to d, d to d * d, d * d to d).forEach { (sx, sy) ->
            val near = energy(tr, toward(cx, sx), toward(cy, sy), t)
            assertTrue(abs(near - corner) <= 1e-9 * abs(corner), "$tr ($cx, $cy) by ($sx, $sy) T=$t: $near vs $corner")
          }
        }
      }
    }
  }

  @Test
  fun `a composition of 1e-16 is finite`() {
    transitions.forEach { tr ->
      listOf(1e-16 to 0.4, 0.4 to 1e-16, 1e-16 to 1e-16).forEach { (x, y) ->
        assertTrue(energy(tr, x, y, 300.0).isFinite(), "$tr x=$x y=$y")
      }
    }
  }

  @Test
  fun `the permittivity is finite on the square of compositions with its border`() {
    (0..10).forEach { i ->
      (0..10).forEach { j ->
        listOf(0.8, 1.5, 3.0).forEach { w ->
          val eps = AlGaAsSbAdachiModelWithTemperatureDependence(w, i / 10.0, j / 10.0, 300.0).permittivity()
          assertTrue(eps.real.isFinite() && eps.imaginary.isFinite(), "x=${i / 10.0} y=${j / 10.0} w=$w: $eps")
        }
      }
    }
  }
}
