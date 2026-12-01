package core.structure

import core.structure.layer.immutable.material.GaAs
import org.hamcrest.CoreMatchers.instanceOf
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Lamella #64, suspect B-9 (owner decision 01.12.2026): `df` of `material: GaAs` is needed only by the models that use it,
 * in every window (the main window used to require it always, the windows of multiple computations never did).
 */
internal class GaAsDampingFactorOptionalTest {

  private fun firstLayer(text: String) = text.buildStructure().blocks.first().layers.first()

  @Test
  fun `GaAs without df is parsed in the main window for a model that does not use df`() {
    for (model in listOf("adachi_langer", "adachi_gauss")) {
      val layer = firstLayer("material: GaAs, eps: $model, d: 100;")
      assertThat(layer, instanceOf(GaAs::class.java))
      // the permittivity is computed without df
      layer.permittivity(800.0, 295.0)
    }
  }

  @Test
  fun `GaAs without df names df for a model that needs it`() {
    for (model in listOf("adachi_simple", "adachi_mod_gauss")) {
      val layer = firstLayer("material: GaAs, eps: $model, d: 100;")
      val e = assertFailsWith<IllegalStateException> { layer.permittivity(800.0, 295.0) }
      assertTrue(e.message!!.contains("'df'"), "$model: ${e.message}")
    }
  }

  @Test
  fun `GaAs with df keeps working`() {
    val layer = firstLayer("material: GaAs, eps: adachi_simple, df: 0.5, d: 100;")
    layer.permittivity(800.0, 295.0)
  }
}
