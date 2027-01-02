package app.layby

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.json.JSONArray
import org.json.JSONObject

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

    @Test fun fitKeepsTheBoxUnderTheServerLimitEvenWithNonLatinNames() {
        val name = "東京ラジオ".repeat(20) // 3 bytes a character in UTF-8
        val rs = JSONArray().apply { repeat(300) { put(JSONObject().put("id", "id$it").put("n", name).put("u", "https://x/$it").put("l", "https://x/logo$it.png")) } }
        val pt = JSONArray().apply { repeat(300) { put(JSONObject().put("f", "https://x/f$it").put("t", name).put("i", "https://x/i$it.png")) } }
        val out = PairSend.fit(JSONObject().put("v", 1).put("rs", rs).put("pt", pt).put("r", JSONArray()).put("p", JSONArray()))
        assertTrue(out.toByteArray().size <= 140_000)
        assertTrue(JSONObject(out).has("v"))
    }
}
