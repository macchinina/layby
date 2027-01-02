package app.layby

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** Must stay in step with getlayby.com/car (car.js, "pairing with a code"). */
class PairSendTest {
    @Test fun codeFromWhatPeopleType() {
        assertEquals("GDXR5GVD", PairSend.code("gdxr-5gvd"))
        assertEquals("GDXR5GVD", PairSend.code(" GDXR 5GVD "))
        assertEquals("GDXR5GVD", PairSend.code("https://getlayby.com/car/#send=GDXR5GVD"))
        assertEquals("GDXR5GVD", PairSend.code("https://getlayby.com/car/send/#GDXR5GVD"))
        assertNull(PairSend.code("GDXR-5GV"))      // too short
        assertNull(PairSend.code("GDXR-5GV0"))     // 0 isn't in the car's alphabet
    }

    @Test fun boxIdMatchesTheWebPage() =
        assertEquals("d7412aabb9d864568fa89675ebd44c749da9a84d8220e3d3e08fc5ff06d3276f", PairSend.boxId("GDXR5GVD"))
}
