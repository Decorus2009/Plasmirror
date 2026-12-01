package core.math

import core.math.digamma.Digamma
import org.junit.Test
import kotlin.math.abs
import kotlin.math.ln
import kotlin.test.assertTrue

/**
 * Lamella #62 (suspect A-B1, owner decision 2026-12-01): Digamma.get is the true psi(z). Sources of truth: the textbook
 * values psi(1) = -gamma, psi(2) = 1 - gamma, psi(1/2) = -gamma - 2 ln 2 (Abramowitz & Stegun 6.3.2, 6.3.3), psi(10) and
 * psi(2 + i) (A&S 6.3.2, 6.3.17), the recurrence psi(z + 1) = psi(z) + 1/z (A&S 6.3.5) and the reflection
 * psi(1 - z) - psi(z) = pi cot(pi z) (A&S 6.3.7).
 */
internal class DigammaTest {
  private val gamma = 0.5772156649015329

  private fun close(a: Complex, re: Double, im: Double, tol: Double = 1e-12) =
    abs(a.real - re) <= tol && abs(a.imaginary - im) <= tol

  @Test
  fun `known values`() {
    assertTrue(close(Digamma.get(Complex.of(1.0)), -gamma, 0.0))
    assertTrue(close(Digamma.get(Complex.of(2.0)), 1.0 - gamma, 0.0))
    assertTrue(close(Digamma.get(Complex.of(0.5)), -gamma - 2.0 * ln(2.0), 0.0))
    assertTrue(close(Digamma.get(Complex.of(10.0)), 2.251752589066721, 0.0))
    assertTrue(close(Digamma.get(Complex.of(2.0, 1.0)), 0.594650320622477, 0.5766740474685812))
  }

  @Test
  fun `recurrence and reflection`() {
    val points = listOf(
      Complex.of(0.3, 0.7), Complex.of(2.5, -1.5), Complex.of(-0.4, 0.9), Complex.of(-2.3, -0.6),
      Complex.of(1.0, 1.0), Complex.of(7.0, -2.0), Complex.of(0.1, -0.2), Complex.of(-3.7, 1.2)
    )
    points.forEach { z ->
      val shift = Digamma.get(z + 1.0) - Digamma.get(z)
      val inv = Complex.ONE / z
      assertTrue(close(shift, inv.real, inv.imaginary), "shift $z: $shift")
      val refl = Digamma.get(Complex.ONE - z) - Digamma.get(z)
      val want = Complex.of(Math.PI) / Complex.of((z * Math.PI).tan())
      assertTrue(close(refl, want.real, want.imaginary), "reflection $z: $refl")
    }
  }

  @Test
  fun `pole at zero`() {
    val near = Digamma.get(Complex.of(1e-8, 0.0))
    assertTrue(abs(near.real) > 1e7, "psi(1e-8) = $near")
  }
}
