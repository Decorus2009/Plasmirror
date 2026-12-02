package core.structure

import core.structure.layer.mutable.AbstractMutableLayer
import core.structure.layer.mutable.DoubleRandParameter
import core.structure.layer.mutable.DoubleRangeParameter
import core.structure.layer.mutable.ExternalFileDoubleRangeParameter
import core.validators.StructureDescriptionException
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Lamella #64, suspect B-7 (owner decision 01.12.2026): `eps: var(...)`, `range(...)`, `external_file_range(...)` of a
 * `material: custom` layer vary the (real) permittivity of the layer; the order of the parameters is `d`, then `eps`.
 * In the main window it is an error like for any other parameter. The particles `particles: { material: custom }` are not
 * changed (they keep the mean).
 */
internal class CustomLayerEpsVariationTest {

  private fun mutableLayer(text: String) = text.buildMutableStructure().blocks.first().layers.first() as AbstractMutableLayer

  @Test
  fun `eps var of a custom layer is a variable parameter after d`() {
    val params = mutableLayer("material: custom, eps: var(12.25, 0.5), d: var(100, 5);").variableParameters()
    val rand = params.filterIsInstance<DoubleRandParameter>()
    // d first, eps second (the imaginary part is the constant 0 and is not variable)
    assertEquals(listOf(100.0, 12.25), rand.map { it.meanValue })
    assertEquals(listOf(5.0, 0.5), rand.map { it.deviation })
    assertTrue(rand.all { it.isVariable })
  }

  @Test
  fun `eps var alone makes the layer variable`() {
    assertTrue(mutableLayer("material: custom, eps: var(12.25, 0.5), d: 100;").isVariable())
  }

  @Test
  fun `eps range and external_file_range of a custom layer are range parameters`() {
    val range = mutableLayer("material: custom, eps: range(10, 12, 0.5), d: 100;").variableParameters()
      .filterIsInstance<DoubleRangeParameter>().single()
    assertEquals(listOf(10.0, 12.0, 0.5), listOf(range.start, range.end, range.step))

    val file = mutableLayer("material: custom, eps: external_file_range(\"sizes.txt\"), d: 100;").variableParameters()
      .filterIsInstance<ExternalFileDoubleRangeParameter>().single()
    assertEquals("sizes.txt", file.path)
  }

  @Test
  fun `constant eps of a custom layer stays constant`() {
    assertTrue(!mutableLayer("material: custom, eps: 12.25, d: 100;").isVariable())
  }

  @Test
  fun `eps var and range of a custom layer are errors in the main window`() {
    for (eps in listOf("var(12.25, 0.5)", "range(10, 12, 0.5)", "external_file_range(\"sizes.txt\")")) {
      assertFailsWith<StructureDescriptionException>(eps) { "material: custom, eps: $eps, d: 100;".buildStructure() }
    }
  }

  @Test
  fun `eps var of custom particles is still the mean`() {
    // not changed by the decision: the particles of a composite layer are outside of the volume of B-7
    val layer = mutableLayer(
      "type: eff_medium, medium: { material: custom, eps: 2.25 }, " +
        "particles: { material: custom, eps: var(12.25, 0.5) }, f: var(0.1, 0.01), d: 100;"
    )
    val means = layer.variableParameters().filterIsInstance<DoubleRandParameter>().map { it.meanValue }
    assertEquals(listOf(0.1), means.filter { it < 1.0 }.take(1))
    assertTrue(12.25 !in means)
  }
}
