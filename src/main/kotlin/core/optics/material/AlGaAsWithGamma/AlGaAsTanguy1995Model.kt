package core.optics.material.AlGaAsWithGamma

import core.math.Complex
import core.math.digamma.Digamma


/**
 * Phys. Rev. Lett. 75, 4090, 1995, "Optical Dispersion by Wannier Excitons" Christian Tanguy
 * https://doi.org/10.1103/PhysRevLett.75.4090
 *
 * [infraredPermittivity] and [dipoleMatrixElementSq] are fitted to the simple Adachi model (`adachi_simple`, df = 0)
 * at cAl = 0, 0.15, 0.3, 0.45, 0.6, 0.75, 1.0 (Lamella #62, owner decision 2026-12-01; the fit is
 * `crates/lamella-core/examples/tanguy_fit.rs` of Lamella): Re eps and Im eps together, equal weights, least squares,
 * the energies 0.5 eV ... E0(cAl) with the step 0.005 eV, G = 0.005 eV, the model with the true digamma and without the
 * division by eps_infra; then a line through the 7 values of eps_infra and a cubic through the 7 values of the matrix
 * element.
 *
 * [infraredPermittivity] is expressed as:
 *   infraredPermittivity = -4.904777116963069 * cAl + 10.46069979908363
 * [dipoleMatrixElementSq] is expressed as:
 *   dipoleMatrixElementSq = 3.256122186611784E-20 + 6.650020353506322E-20 * cAl - 1.8398628577839145E-20 * cAl^2
 *     + 6.117120773460565E-21 * cAl^3
 */
class AlGaAsTanguy1995Model(
  private val cAl: Double,
  private val G: Double, // Gamma, Г
): AbstractAlGaAsTanguyModel(cAl, G) {

  override fun gFunc(ksi: Complex): Complex {
    val s1 = Complex.of(2.0) * ksi.log()
    val s2 = Complex.of(-2.0 * Math.PI) * with(ksi * Math.PI) { tan().pow(-1.0) }
    val s3 = Complex.of(-2.0) * Digamma.get(ksi)
    val s4 = Complex.of(-1.0) / ksi

    return s1 + s2 + s3 + s4
  }

  override fun ksi(z: Complex, branch: Branch): Complex {
    val R = Complex.of(hhExcitonRydberg())

    return radicand(R / (EgComplex - z), branch, 1.0).sqrt()
  }

  /**
   * Such a linear function might give value less than 1.0 which is non-physical, so we additionally check it
   */
  override fun infraredPermittivity(): Double {
    (-4.904777116963069 * cAl + 10.46069979908363).apply {
      if (this <= 1.0) {
        return 1.0
      }
      return this
    }
  }

  /**
   * The cubic of the fit (Lamella #62)
   */
  override fun dipoleMatrixElementSq() =
    3.256122186611784E-20 + 6.650020353506322E-20 * cAl - 1.8398628577839145E-20 * cAl * cAl +
      6.117120773460565E-21 * cAl * cAl * cAl
}
