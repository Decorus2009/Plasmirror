package core.math.digamma

import core.math.Complex

/**
 * The digamma function psi(z) (Lamella #62, suspect A-B1, owner decision 2026-12-01): reflection
 * psi(z) = psi(1 - z) - pi / tan(pi z) for Re z < 0.5, the shift psi(z) = psi(z + 1) - 1 / z up to Re z >= 10, then the
 * asymptotic series ln z - 1 / (2z) - sum B2k / (2k z^2k) with the Bernoulli numbers B2 ... B14 (Abramowitz & Stegun
 * 6.3.5, 6.3.7, 6.3.18). The same operations in the same order as `digamma` of Lamella `crates/lamella-core/src/digamma.rs`.
 */
object Digamma {
  // B2k / (2k)
  private val B = doubleArrayOf(
    1.0 / 6.0 / 2.0,
    -1.0 / 30.0 / 4.0,
    1.0 / 42.0 / 6.0,
    -1.0 / 30.0 / 8.0,
    5.0 / 66.0 / 10.0,
    -691.0 / 2730.0 / 12.0,
    7.0 / 6.0 / 14.0
  )

  fun get(z: Complex): Complex {
    if (z.real < 0.5) {
      val tan = (z * Math.PI).tan()
      // Lamella #65, suspect A-B30 (owner decision 2026-12-02): at a pole of tan (a real z = n + 1/2 in doubles, the
      // denominator cos 2x + cosh 2y of the complex tan is 0 and tan is NaN) pi / tan(pi z) is its limit 0
      val refl =
        if (z.imaginary == 0.0 && z.real.isFinite() && tan.isNaN) Complex.ZERO else Complex.of(Math.PI) / Complex.of(tan)
      return get(Complex.ONE - z) - refl
    }
    var w = z
    var shift = Complex.ZERO
    while (w.real < 10.0) {
      shift = shift + Complex.ONE / w
      w = w + 1.0
    }
    val inv2 = Complex.ONE / (w * w)
    var power = inv2
    var series = Complex.ZERO
    for (b in B) {
      series = series + power * b
      power = power * inv2
    }
    return Complex.of(w.log()) - Complex.ONE / (w * 2.0) - series - shift
  }
}
