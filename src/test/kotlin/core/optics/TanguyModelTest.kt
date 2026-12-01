package core.optics

import core.math.Complex
import core.optics.material.AlGaAsWithGamma.AlGaAsTanguy1995ManualModel
import core.optics.material.AlGaAsWithGamma.AlGaAsTanguy1995Model
import core.optics.material.AlGaAsWithGamma.AlGaAsTanguy1999Model
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Lamella #62 (owner decision 2026-12-01): the Tanguy models as in PRL 75, 4090 (1995) eq. 4 and PRB 60, 10660 (1999):
 * the exciton term is not divided by eps_infra, Gamma = 0 is the limit Gamma -> +0, g_param <= 0 is an error.
 */
internal class TanguyModelTest {
  private fun relClose(a: Complex, b: Complex, rel: Double): Boolean {
    val scale = max(b.abs(), 1e-300)
    return abs(a.real - b.real) <= rel * scale && abs(a.imaginary - b.imaginary) <= rel * scale
  }

  @Test
  fun `the exciton term is not divided by eps_infra`() {
    // eps = eps_infra + A sqrt(R) / (E + iG)^2 [ ... ]: eps - eps_infra does not depend on eps_infra
    listOf(1.2, 1.43, 1.6).forEach { w ->
      val a = AlGaAsTanguy1995ManualModel(0.0, 0.005, 2.4e-19, 2.0).permittivity(w) - 2.0
      val b = AlGaAsTanguy1995ManualModel(0.0, 0.005, 2.4e-19, 8.0).permittivity(w) - 8.0
      assertTrue(relClose(a, b, 1e-12), "E = $w: $a vs $b")
    }
  }

  @Test
  fun `gamma zero is the limit gamma to plus zero, 1995`() {
    // below the edge (outside the poles Eg - R / n^2) and above it; Eg(0) = 1.425
    listOf(1.2, 1.40, 1.5, 1.8).forEach { w ->
      val zero = AlGaAsTanguy1995Model(0.0, 0.0).permittivity(w)
      val tiny = AlGaAsTanguy1995Model(0.0, 1e-12).permittivity(w)
      assertTrue(relClose(zero, tiny, 1e-6), "E = $w: $zero vs $tiny")
    }
  }

  @Test
  fun `gamma zero is the limit gamma to plus zero, 1999`() {
    listOf(1.2, 1.40, 1.5, 1.8).forEach { w ->
      val zero = AlGaAsTanguy1999Model(0.0, 0.0, 10.0, 2.4e-19, 9.2).permittivity(w)
      val tiny = AlGaAsTanguy1999Model(0.0, 1e-12, 10.0, 2.4e-19, 9.2).permittivity(w)
      assertTrue(relClose(zero, tiny, 1e-6), "E = $w: $zero vs $tiny")
    }
  }

  @Test
  fun `the coefficients of tanguy_1995 are the fit of Lamella 62`() {
    // crates/lamella-core/examples/tanguy_fit.rs of Lamella: adachi_simple with df = 0, Re and Im together,
    // 0.5 eV ... E0(cAl) step 0.005 eV, G = 0.005 eV (owner decision 2026-12-01)
    listOf(0.0, 0.3, 1.0).forEach { x ->
      val model = AlGaAsTanguy1995Model(x, 0.005)
      assertTrue(model.infraredPermittivity() == -4.904777116963069 * x + 10.46069979908363, "eps_infra($x)")
      val m = 3.256122186611784E-20 + 6.650020353506322E-20 * x - 1.8398628577839145E-20 * x * x +
        6.117120773460565E-21 * x * x * x
      assertTrue(model.dipoleMatrixElementSq() == m, "matr_el($x)")
    }
  }

  @Test
  fun `g_param must be positive`() {
    listOf(0.0, -1.0).forEach { g ->
      assertFailsWith<IllegalStateException> {
        AlGaAsTanguy1999Model(0.0, 0.005, g, 2.4e-19, 9.2).permittivity(1.5)
      }
    }
  }
}
