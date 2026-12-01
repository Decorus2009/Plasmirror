package core.structure.layer.mutable.composite

import core.math.Complex
import core.math.TransferMatrix
import core.optics.Polarization
import core.optics.composite.SpheresLattice
import core.structure.layer.mutable.AbstractMutableLayer
import core.structure.layer.mutable.VarParameter
import core.structure.layer.mutable.particles.AbstractMutableParticle

data class MutableSpheresLattice(
  override val d: VarParameter<Double>,
  override val medium: AbstractMutableLayer,
  override val particles: AbstractMutableParticle,
  private val latticeFactor: VarParameter<Double>
) : MutableComposite(d, medium, particles) {

  override fun variableParameters() = listOf(d, latticeFactor) + super.variableParameters()

  override fun matrix(wl: Double, pol: Polarization, angle: Double, temperature: Double) = TransferMatrix().apply {
    // Lamella #62 (suspect A-B19, owner decision 2026-12-01): a value of range() reaches the computation
    check(latticeFactor.requireValue() > 0.0) { "Parameter \"lattice_factor\" must be positive" }
    SpheresLattice.rt(
      wl,
      pol,
      angle,
      temperature,
      d.requireValue(),
      latticeFactor.requireValue(),
      mediumPermittivity(wl, temperature),
      particlePermittivity(wl)
    ).let { (r, t) ->
      this@apply[0, 0] = (t * t - r * r) / t
      this@apply[0, 1] = -r / t
      this@apply[1, 0] = r / t
      this@apply[1, 1] = Complex.ONE / t
    }
  }
}