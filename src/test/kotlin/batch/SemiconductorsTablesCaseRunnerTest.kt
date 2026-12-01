package batch

import core.optics.Mode
import core.optics.particles.BiCardonaAdachiWerner
import core.optics.particles.SbPallik
import core.util.importMaybeComplexData
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.test.assertTrue

/**
 * Lamella #63 (owner decisions 2026-12-01, Lamella #5, #40): the model adachi_1989 is removed (an unknown model), the
 * smoothing of Im eps of adachi_mod_gauss is a function of the wavelength (suspects A-B18, B-21: the same in the main
 * window, Range and Randomization, independent of the grid), a table row without values is ignored (A-B15), the Bi
 * table has no space inside the numbers (A-B16).
 */
internal class SemiconductorsTablesCaseRunnerTest {

  @get:Rule
  val tmp = TemporaryFolder()

  private fun run(case: BatchCase) = runCase(case, tmp.newFolder(), testOptions)

  @Test
  fun `adachi_1989 is an unknown model`() {
    val result = run(
      testCase(mode = Mode.PERMITTIVITY, structure = "material: AlGaAs, eps: adachi_1989, cAl: 0.3, G: 0.005, d: 100;")
    )
    assertThat(result.status, equalTo("error"))
    assertThat(result.error!!.header, equalTo("Structure description error"))
    assertThat(result.error!!.stage, equalTo("validation"))
  }

  private val grids = listOf(600.0 to 900.0, 750.0 to 900.0, 600.0 to 880.0, 750.0 to 880.0, 869.0 to 871.0)

  private fun modGauss(cAl: String, df: String, d: String) =
    "material: AlGaAs, eps: adachi_mod_gauss, cAl: $cAl, df: $df, d: $d;"

  private fun imaginary(kind: CaseKind, structure: String, from: Double, to: Double): Map<Double, Long> {
    val multi = when (kind) {
      CaseKind.SINGLE -> null
      CaseKind.RANGE -> MultiParams(parallel = false, iterations = null, parallelism = null)
      else -> MultiParams(parallel = null, iterations = "2", parallelism = "1")
    }
    val result = run(
      testCase(
        kind = kind, mode = Mode.PERMITTIVITY, structure = structure, start = "$from", end = "$to", step = "1.0",
        multi = multi
      )
    )
    assertThat("$kind ${result.error}", result.status, equalTo("ok"))
    val series = result.series.first()
    return series.x.indices.associate { series.x[it] to java.lang.Double.doubleToRawLongBits(series.yIm!![it]) }
  }

  @Test
  fun `the smoothing of adachi_mod_gauss does not depend on the grid in the three windows`() {
    // a step (df = 0), a dip with the line from 809.7 nm (df = 0.05) and from 604.4 nm (cAl = 0.1, df = 0.1), nothing to
    // replace (df = 0.5: the line does not cross the spectrum within 200 nm)
    listOf("0.0" to "0.0", "0.0" to "0.05", "0.1" to "0.1", "0.0" to "0.5").forEach { (cAl, df) ->
      val single = modGauss(cAl, df, "100")
      val reference = imaginary(CaseKind.SINGLE, single, 600.0, 900.0)
      listOf(
        CaseKind.SINGLE to single,
        CaseKind.RANGE to modGauss(cAl, df, "range(100, 200, 100)"),
        CaseKind.RANDOMIZATION to modGauss(cAl, df, "var(100, 10)")
      ).forEach { (kind, structure) ->
        grids.forEach { (from, to) ->
          val got = imaginary(kind, structure, from, to)
          got.forEach { (wl, im) ->
            assertThat("cAl=$cAl df=$df $kind $from-$to wl=$wl", im, equalTo(reference.getValue(wl)))
          }
        }
      }
    }
  }

  private fun table(text: String): File = tmp.newFile().also { it.writeText(text) }

  @Test
  fun `a table row without values is ignored`() {
    val with = table("1.0 2.0 0.1\n1.5 -- --\n2.0 3.0 0.2\n2.5 4.0 0.3\n").importMaybeComplexData().data
    val without = table("1.0 2.0 0.1\n2.0 3.0 0.2\n2.5 4.0 0.3\n").importMaybeComplexData().data
    assertThat(bits(with.x), equalTo(bits(without.x)))
    assertThat(bits(with.yReal), equalTo(bits(without.yReal)))
    assertThat(bits(with.yImaginary), equalTo(bits(without.yImaginary)))
  }

  @Test
  fun `a table row with one value after x is kept as before`() {
    val data = table("1.0 2.0 0.1\n1.5 -- 0.9\n2.0 3.0 0.2\n").importMaybeComplexData().data
    assertThat(data.x, equalTo(listOf(1.0, 1.5, 2.0)))
    assertTrue(data.yReal[1].isNaN() && data.yImaginary[1].isNaN(), "${data.yReal} ${data.yImaginary}")
  }

  @Test
  fun `the Bi table reads the exponent of the imaginary part`() {
    val eps = BiCardonaAdachiWerner.CardonaAdachiOrthogonal.permittivity(2.61727)
    assertThat(eps.imaginary, equalTo(0.00521))
    assertThat(BiCardonaAdachiWerner.CardonaAdachiOrthogonal.permittivity(12.9321).imaginary, equalTo(0.0901))
  }

  @Test
  fun `the Sb table of Pallik is finite near its row without values`() {
    listOf(2.0, 2.02913, 2.1, 2.2, 2.27904, 2.3, 2.33045, 2.4).forEach { wl ->
      val eps = SbPallik.permittivity(wl)
      assertTrue(eps.real.isFinite() && eps.imaginary.isFinite(), "wl=$wl: $eps")
    }
  }
}
