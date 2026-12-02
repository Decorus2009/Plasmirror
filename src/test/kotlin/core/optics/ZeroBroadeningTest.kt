package core.optics

import core.math.Complex
import core.optics.material.AlGaAsSb.AlGaAsSbAdachiModelWithTemperatureDependence
import core.optics.material.AlGaAsWithGamma.AlGaAsTanguy1995ManualModel
import core.optics.material.AlGaAsWithGamma.AlGaAsTanguy1995Model
import core.optics.material.tanguy.GeneralTanguy95Model
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max
import kotlin.test.assertTrue

/**
 * Lamella #65 (owner decision 2026-12-02): a zero broadening is the limit broadening -> +0.
 *
 * A-B29: AlGaAsSb, J. Appl. Phys. 102, 014504 (2007): at cAl = 0.5 and cAs = 0 or 1 the broadening of E0 and E0 + Delta0
 * (Table I: 0.001 eV of the four binaries, Table VI: C_A-B = -0.004, C_C-D = 0.010, eq. 17) is exactly 0, and
 * sqrt(1 - z) of eq. 4 must take the side of the cut of any small gamma > 0 (Im eps >= 0).
 *
 * A-B30: the Tanguy models at G = 0 and xi = 1/2 (E = Eg - 4R): cot(pi xi) is the limit G -> +0, i.e. 0, not NaN.
 */
internal class ZeroBroadeningTest {
  private fun relClose(a: Complex, b: Complex, rel: Double): Boolean {
    val scale = max(b.abs(), 1e-300)
    return abs(a.real - b.real) <= rel * scale && abs(a.imaginary - b.imaginary) <= rel * scale
  }

  private fun finite(z: Complex) = z.real.isFinite() && z.imaginary.isFinite()

  private fun algaassb(w: Double, x: Double, y: Double) =
    AlGaAsSbAdachiModelWithTemperatureDependence(w, x, y, 300.0).permittivity()

  @Test
  fun `A-B29 Im eps is not negative at half aluminium on the edges`() {
    listOf(0.0, 1.0).forEach { y ->
      (300..1500).forEach { nm ->
        val eps = algaassb(EV_NM / nm, 0.5, y)
        assertTrue(eps.imaginary >= 0.0, "cAs=$y $nm nm: $eps")
      }
    }
  }

  @Test
  fun `A-B29 Im eps is not negative on the square of compositions`() {
    (0..10).forEach { i ->
      (0..10).forEach { j ->
        listOf(300, 450, 532, 721, 900, 1200).forEach { nm ->
          val eps = algaassb(EV_NM / nm, i / 10.0, j / 10.0)
          assertTrue(eps.imaginary >= 0.0, "x=${i / 10.0} y=${j / 10.0} $nm nm: $eps")
        }
      }
    }
  }

  @Test
  fun `A-B29 half aluminium has no jump towards a small positive broadening`() {
    // x = 0.5 + 1e-6: the broadening of E0 is 0.004 * 1e-12 > 0, the other parameters move by about 1e-6
    listOf(0.0, 1.0).forEach { y ->
      listOf(450, 532, 721, 900).forEach { nm ->
        val w = EV_NM / nm
        val zero = algaassb(w, 0.5, y)
        val near = algaassb(w, 0.5 + 1e-6, y)
        assertTrue(relClose(zero, near, 1e-4), "cAs=$y $nm nm: $zero vs $near")
      }
    }
  }

  @Test
  fun `A-B30 the general model is finite at xi one half`() {
    // Eg = 2, R = 0.25: xi = sqrt(R / (Eg - E)) = 1/2 at E = 1
    val model = GeneralTanguy95Model(5.7e-32, 4.6e-31, 0.25, 2.0, 0.0, 1.0e-48, 9.0)
    val at = model.permittivity(1.0)
    assertTrue(finite(at), "E = 1: $at")
    listOf(1.0 - 1e-6, 1.0 + 1e-6).forEach { w ->
      assertTrue(relClose(at, model.permittivity(w), 1e-6), "E = $w")
    }
  }

  @Test
  fun `A-B30 tanguy_1995 is finite and continuous at xi one half`() {
    // cAl = 0: Eg = 1.425, R = 4.7 meV, E = Eg - 4R = 1.4062 eV
    listOf(AlGaAsTanguy1995Model(0.0, 0.0), AlGaAsTanguy1995ManualModel(0.0, 0.0, 2.4e-19, 9.2)).forEach { model ->
      val at = model.permittivity(1.4062)
      assertTrue(finite(at), "${model.javaClass.simpleName}: $at")
      listOf(1.4062 - 1e-6, 1.4062 + 1e-6).forEach { w ->
        assertTrue(relClose(at, model.permittivity(w), 1e-4), "${model.javaClass.simpleName} E = $w")
      }
    }
  }
}
