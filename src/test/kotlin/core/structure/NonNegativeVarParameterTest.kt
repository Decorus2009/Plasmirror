package core.structure

import core.validators.StructureDescriptionException
import core.validators.StructureDescriptionValidator
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Lamella #64, suspects B-10, B-20, B-23 (owner decisions 01.12.2026):
 * - B-10: the check "mean of var() is not negative" never ran (`isVariable` is true for every var()): it runs now;
 * - B-20: a negative start of range() in a field with a bound is an error (the commented checks of `JsonUtil.kt`);
 * - B-23: the second external_file_range of a description is a clear error of the description.
 * Bounds of the fields: `d`, `cAl`, `cAs`, `f`, `lattice_factor`, `w0` are >= 0; `g`, `matr_el`, `g_param`, `eps_infra`,
 * `m_e`, `m_hh`, `exciton_rydberg`, `Eg` of the mutable path are > 0; `df`, `eps`, `G0`, `wb`, ... have no bound.
 */
internal class NonNegativeVarParameterTest {

  private val gaas = { field: String -> "material: GaAs, eps: tanguy_1995, df: 0, $field, d: 5;" }

  private fun parse(text: String) = text.buildMutableStructure()

  @Test
  fun `negative mean of var is an error in a field with a bound`() {
    assertFailsWith<IllegalStateException> { parse("material: custom, eps: 4, d: var(-5, 1);") }
    assertFailsWith<IllegalStateException> { parse("material: AlGaAs, eps: adachi_simple, df: 0, cAl: var(-0.1, 0.1), d: 5;") }
    assertFailsWith<IllegalStateException> { parse(gaas("g: var(-1, 0.1)")) }
    // the field > 0 takes no zero mean either, the field >= 0 does
    assertFailsWith<IllegalStateException> { parse(gaas("g: var(0, 0.1)")) }
    parse("material: custom, eps: 4, d: var(0, 1);")
    parse(gaas("g: var(0.5, 0.1)"))
  }

  @Test
  fun `lattice_factor var with a mean not above zero is an error (A-B19)`() {
    val lattice = { f: String ->
      "type: spheres_lattice, medium: {material: custom, eps: 2.25}, " +
        "particles: {material: drude, w: 9, G: 0.1, eps_inf: 1}, lattice_factor: $f, d: 20;"
    }
    assertFailsWith<StructureDescriptionException> { parse(lattice("var(0, 1)")) }
    assertFailsWith<StructureDescriptionException> { parse(lattice("0")) }
    parse(lattice("var(3, 0.1)"))
  }

  @Test
  fun `negative mean of var is fine in a field without a bound`() {
    parse("material: GaAs, eps: adachi_simple, df: var(-5, 1), d: 5;")
  }

  @Test
  fun `negative start of range is an error in a field with a bound`() {
    assertFailsWith<IllegalStateException> { parse("material: custom, eps: 4, d: range(-5, 5, 1);") }
    assertFailsWith<IllegalStateException> { parse(gaas("g: range(-1, 1, 1)")) }
    // zero is calculated
    parse("material: custom, eps: 4, d: range(0, 10, 5);")
    parse(gaas("g: range(0, 1, 1)"))
    // a field without a bound takes it
    parse("material: GaAs, eps: adachi_simple, df: range(-5, 5, 1), d: 5;")
    parse("material: custom, eps: range(-5, 5, 1), d: 5;")
  }

  @Test
  fun `second external_file_range of a description is a clear error`() {
    val text = "material: custom, eps: 4, d: external_file_range(\"a.txt\"); " +
      "material: custom, eps: 4, d: external_file_range(\"b.txt\");"
    for (mutable in listOf(true, false)) {
      val e = assertFailsWith<StructureDescriptionException> {
        StructureDescriptionValidator.validate(text, isMutable = mutable)
      }
      assertEquals("external_file_range can be used only once in a description", e.message)
    }
    // one is fine
    StructureDescriptionValidator.validate("material: custom, eps: 4, d: external_file_range(\"a.txt\");", isMutable = true)
    assertTrue(true)
  }
}
