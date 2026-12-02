package core.optics.material.tanguy

import core.math.Complex
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Lamella #62 (owner decision 2026-12-01), PRL 75, 4090 (1995) eq. 4 and PRB 60, 10660 (1999):
 * eps = eps_infra + A sqrt(R) / (E + iG)^2 [g(xi(E + iG)) + g(xi(-E - iG)) - 2 g(xi(0))], the exciton term is not divided
 * by eps_infra; G = 0 is the limit G -> +0 ([radicand]).
 */
abstract class AbstractTanguyModel(
  private val G: Double, // Gamma, Г
) {
  /** Which argument of xi: z = E + iG, z = -E - iG or z = 0. */
  enum class Branch { PLUS, MINUS, ZERO }

  fun permittivity(w: Double): Complex {
    val infraredPermittivity = infraredPermittivity()
    val common = Complex.of(w) + Complex.of(0.0, G) // E + iГ
    val product1 = A() * sqrt(hhExcitonRydberg()) / common.pow(2.0)
    val product2 =
      gFunc(ksi(common, Branch.PLUS)) + gFunc(ksi(-common, Branch.MINUS)) - gFunc(ksi(Complex.ZERO, Branch.ZERO)) * 2.0

    return product1 * product2 + infraredPermittivity
  }

  /**
   * G = 0 is the limit G -> +0: the sign of a zero imaginary part is lost in the complex division, so it is put on the
   * radicand right before each sqrt, only when G = 0 and the imaginary part is zero. [plusSign] is the sign for
   * z = E + iG; z = -E - iG takes the opposite one; xi(0) is not touched.
   */
  protected fun radicand(arg: Complex, branch: Branch, plusSign: Double): Complex {
    if (G != 0.0 || arg.imaginary != 0.0) return arg
    return when (branch) {
      Branch.PLUS -> Complex.of(arg.real, Math.copySign(0.0, plusSign))
      Branch.MINUS -> Complex.of(arg.real, Math.copySign(0.0, -plusSign))
      Branch.ZERO -> arg
    }
  }

  /**
   * cot(pi xi) = tan(pi xi)^-1 of the Coulomb g. Lamella #65, suspect A-B30 (owner decision 2026-12-02): at a pole of tan
   * (G = 0 and a real xi = n + 1/2, e.g. E = Eg - 4R: the denominator cos 2x + cosh 2y of the complex tan is 0 and tan is
   * NaN) the value is the limit G -> +0, which is 0.
   */
  protected fun cotPi(ksi: Complex): Complex {
    val tan = (ksi * Math.PI).tan()
    if (ksi.imaginary == 0.0 && ksi.real.isFinite() && tan.isNaN) return Complex.ZERO
    return Complex.of(tan.pow(-1.0))
  }

  abstract fun gFunc(ksi: Complex): Complex

  abstract fun ksi(z: Complex, branch: Branch): Complex

  /**
   * See the Origin project for details
   */
  abstract fun infraredPermittivity(): Double

  /**
   * See the Origin project for details
   */
  abstract fun dipoleMatrixElementSq(): Double

  // meV, 4.1 + 5.5 * cAl + 4.4 * cAl * cAl - Seysyan
  abstract fun hhExcitonRydberg(): Double

  abstract fun Eg(): Double

  abstract fun m_e(): Double

  abstract fun m_hh(): Double

  private fun reducedMass(): Double = m_e() * m_hh() / (m_e() + m_hh()) // for heavy hole

  private fun A(): Complex {
    val coefBeforeMatrixEl =
      h_bar * h_bar * q * q / (2.0 * Math.PI * eps_0 * m_0 * m_0) * (2.0 * reducedMass() / (h_bar * h_bar)).pow(1.5)

    return Complex.of(coefBeforeMatrixEl * dipoleMatrixElementSq())
  }

  //@formatter:off
  protected val m_0 = 9.1093837015E-31     // [kg]
  private val h = 6.62607015E-34           // [kg * m^2 / s]
  private val h_bar = h / (2.0 * Math.PI)  // [kg * m^2 / s]
  private val q = 1.602176634E-19          // [C]
  private val eps_0 = 8.85418781762039E-12 // [m^-3 * kg^-1 * s^4 * A^2] or [F / m]
  //@formatter:on
}