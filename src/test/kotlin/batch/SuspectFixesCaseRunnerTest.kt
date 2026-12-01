package batch

import core.optics.Mode
import core.optics.Polarization
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.math.abs
import kotlin.test.assertTrue

/**
 * Lamella #62 (owner decisions 2026-12-01, Lamella #5, #40): the fixed suspects A-B9, A-B17, A-B14, A-B19 and the
 * g_param check of tanguy_1999, seen through the batch mode. Sources of truth: Born & Wolf 1.5 (T = Re(eta2 / eta1) |t|^2,
 * the normal incidence on a substrate n + ik: T = 4n / ((n + 1)^2 + k^2), R = ((n - 1)^2 + k^2) / ((n + 1)^2 + k^2));
 * total internal reflection gives R = 1, T = 0, A = 0.
 */
internal class SuspectFixesCaseRunnerTest {

  @get:Rule
  val tmp = TemporaryFolder()

  private fun run(case: BatchCase) = runCase(case, tmp.newFolder(), testOptions)

  private fun one(mode: Mode, structure: String, left: String, right: String, angle: String, pol: Polarization) =
    run(
      testCase(
        mode = mode, structure = structure, leftMedium = left, rightMedium = right, angle = angle,
        polarization = pol, start = "500.0", end = "500.0", step = "1.0"
      )
    ).also { assertThat("${it.error}", it.status, equalTo("ok")) }.series.single().y.single()

  @Test
  fun `transmittance into an absorbing substrate takes the real part`() {
    // n = 3.5 + 0.5i: eps = 12 + 3.5i; a layer of air of zero thickness stands for the empty structure
    val air = "material: custom, eps: 1.0, d: 0;"
    val sub = "material: custom, eps: (12, 3.5)"
    listOf(Polarization.S, Polarization.P).forEach { pol ->
      val t = one(Mode.TRANSMITTANCE, air, "material: custom, eps: 1.0", sub, "0.0", pol)
      val r = one(Mode.REFLECTANCE, air, "material: custom, eps: 1.0", sub, "0.0", pol)
      val a = one(Mode.ABSORBANCE, air, "material: custom, eps: 1.0", sub, "0.0", pol)
      assertTrue(abs(t - 14.0 / 20.5) <= 1e-12, "$pol T = $t")
      assertTrue(abs(r - 6.5 / 20.5) <= 1e-12, "$pol R = $r")
      assertTrue(abs(a) <= 1e-12, "$pol A = $a")
    }
  }

  @Test
  fun `total internal reflection gives no transmittance and no absorbance`() {
    val film = "material: custom, eps: 12.25, d: 100;"
    listOf(Polarization.S, Polarization.P).forEach { pol ->
      val left = "material: custom, eps: 12.25"
      val right = "material: custom, eps: 1.0"
      val r = one(Mode.REFLECTANCE, film, left, right, "30.0", pol)
      val t = one(Mode.TRANSMITTANCE, film, left, right, "30.0", pol)
      val a = one(Mode.ABSORBANCE, film, left, right, "30.0", pol)
      assertTrue(abs(r - 1.0) <= 1e-12, "$pol R = $r")
      assertTrue(abs(t) <= 1e-12, "$pol T = $t")
      assertTrue(abs(a) <= 1e-12, "$pol A = $a")
    }
  }

  @Test
  fun `an absorbing or non-positive incidence medium is an error of the computation in R, T and A`() {
    listOf("material: custom, eps: (1, 0.5)", "material: custom, eps: -2", "material: custom, eps: 0").forEach { left ->
      listOf(Mode.REFLECTANCE, Mode.TRANSMITTANCE, Mode.ABSORBANCE).forEach { mode ->
        val result = run(testCase(mode = mode, structure = FILM, leftMedium = left))
        assertThat("$left $mode", result.status, equalTo("error"))
        assertThat("$left $mode", result.error!!.stage, equalTo("compute"))
      }
      // the other modes do not use the left medium
      val eps = run(testCase(mode = Mode.PERMITTIVITY, structure = FILM, leftMedium = left))
      assertThat("$left eps: ${eps.error}", eps.status, equalTo("ok"))
    }
  }

  @Test
  fun `an absorbing incidence medium in the range window is an error of the computation`() {
    val result = run(
      testCase(
        kind = CaseKind.RANGE, mode = Mode.REFLECTANCE, leftMedium = "material: custom, eps: (1, 0.5)",
        structure = "material: custom, eps: 4.0, d: range(10, 30, 10);",
        multi = MultiParams(parallel = false, iterations = null, parallelism = null)
      )
    )
    assertThat(result.status, equalTo("error"))
    assertThat(result.error!!.stage, equalTo("compute"))
  }

  private val exciton = "exciton: { w0: 1.52, g0: 0.002, g: 0.01, wb: 1.6, gb: 0.02, b: 0.5, c: 1 }"

  private fun descriptionError(structure: String, left: String = "material: custom, eps: 1.0") =
    run(testCase(mode = Mode.PERMITTIVITY, structure = structure, leftMedium = left)).error!!

  @Test
  fun `an excitonic layer without thickness or with w0 = 0 is a description error`() {
    val zeroD = descriptionError("type: excitonic, medium: { material: custom, eps: 12.5 }, $exciton, d: 0;")
    assertThat(zeroD.header, equalTo("Structure description error"))
    assertThat(zeroD.stage, equalTo("validation"))
    val zeroW0 = descriptionError(
      "type: excitonic, medium: { material: custom, eps: 12.5 }, " +
        "exciton: { w0: 0, g0: 0.002, g: 0.01, wb: 1.6, gb: 0.02, b: 0.5, c: 1 }, d: 10;"
    )
    assertThat(zeroW0.header, equalTo("Structure description error"))
    // as a medium d is 0 unless written
    val medium = descriptionError(FILM, "type: excitonic, medium: { material: custom, eps: 12.5 }, $exciton")
    assertThat(medium.header, equalTo("Left medium error"))
  }

  private fun lattice(f: String) =
    "type: spheres_lattice, medium: { material: custom, eps: 2.25 }, " +
      "particles: { material: drude, w: 9, g: 0.07, eps_inf: 1 }, lattice_factor: $f, d: 100;"

  @Test
  fun `lattice_factor must be positive`() {
    listOf("0", "-1").forEach { f ->
      val e = descriptionError(lattice(f))
      assertThat(f, e.header, equalTo("Structure description error"))
      assertThat(f, e.cls, equalTo("core.validators.StructureDescriptionException"))
    }
    val overlap = run(testCase(mode = Mode.REFLECTANCE, structure = lattice("1")))
    assertThat("${overlap.error}", overlap.status, equalTo("ok"))
  }

  @Test
  fun `g_param of tanguy_1999 must be positive`() {
    val text = "material: AlGaAs, eps: tanguy_1999, cAl: 0, G: 0.005, g_param: 0, matr_el: 2.4e-19, eps_infra: 9.2, d: 10, df: 0;"
    val result = run(testCase(mode = Mode.PERMITTIVITY, structure = text))
    assertThat(result.status, equalTo("error"))
    assertThat(result.error!!.stage, equalTo("compute"))
  }
}
