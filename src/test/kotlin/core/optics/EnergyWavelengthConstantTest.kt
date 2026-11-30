package core.optics

import org.junit.Test
import kotlin.test.assertEquals

// Lamella #55, owner decision 2026-11-30: the eV <-> nm constant is the exact hc/e = 1239.8420 everywhere.
class EnergyWavelengthConstantTest {
  @Test
  fun `toEnergy uses hc over e 1239_8420`() {
    assertEquals(1.0, 1239.8420.toEnergy())
    assertEquals(1239.8420 / 870.0, 870.0.toEnergy())
  }

  @Test
  fun `toWavelength uses hc over e 1239_8420`() {
    assertEquals(1239.8420, 1.0.toWavelength())
    assertEquals(1239.8420 / 1.424, 1.424.toWavelength())
  }
}
