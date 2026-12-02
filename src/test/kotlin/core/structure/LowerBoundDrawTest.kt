package core.structure

import core.structure.layer.mutable.AbstractMutableLayer
import core.structure.layer.mutable.DoubleRandParameter
import core.structure.layer.mutable.LowerBound
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * Lamella #64, suspect B-10 (owner decision 01.12.2026): a drawn negative value of a field >= 0 is cut to 0; the number of
 * the random numbers is not changed. A drawn value <= 0 of a field > 0 is an error of the parameter.
 */
internal class LowerBoundDrawTest {

  private fun rands(text: String) = (text.buildMutableStructure().blocks.first().layers.first() as AbstractMutableLayer)
    .variableParameters().filterIsInstance<DoubleRandParameter>()

  @Test
  fun `the bound of the field is set by the parser`() {
    assertEquals(LowerBound.NON_NEGATIVE, rands("material: custom, eps: 4, d: var(1, 0.5);").single().lowerBound)
    // d (>= 0), df (no bound), g (> 0) in the order of variableParameters()
    assertEquals(
      listOf(LowerBound.NON_NEGATIVE, LowerBound.ANY, LowerBound.POSITIVE),
      rands("material: GaAs, eps: tanguy_1995, df: var(0.1, 0.01), g: var(1, 0.1), d: var(1, 0.5);").map { it.lowerBound }
    )
  }

  @Test
  fun `a drawn negative thickness is cut to zero`() {
    val d = rands("material: custom, eps: 4, d: var(0.5, 1);").single()
    assertEquals(0.0, d.drawn(-1.0))        // -0.5 -> 0
    assertEquals(1.5, d.drawn(1.0))
    assertEquals(0.5, d.drawn(0.0))
  }

  @Test
  fun `a field without a bound keeps a negative value`() {
    val df = rands("material: GaAs, eps: adachi_simple, df: var(0.5, 1), d: 5;").single()
    assertEquals(-0.5, df.drawn(-1.0))
  }

  @Test
  fun `a drawn value not above zero of a field above zero is an error`() {
    val g = rands("material: GaAs, eps: tanguy_1995, df: 0, g: var(0.5, 1), d: 5;").single()
    assertEquals(1.5, g.drawn(1.0))
    assertFailsWith<IllegalStateException> { g.drawn(-1.0) }
    assertFailsWith<IllegalStateException> { g.drawn(-0.5) }
  }
}
