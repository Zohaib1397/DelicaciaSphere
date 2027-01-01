package com.backcaps.delicaciasphere

import com.backcaps.delicaciasphere.core.isPng
import com.backcaps.delicaciasphere.partner.*
import com.backcaps.delicaciasphere.ui.hexColor
import org.junit.Assert.*
import org.junit.Test

class OfferFormTest {
    private val offer = ShopOffer(1, "offer", "Eid", discountPercent = "20", colorFrom = "#fde047", colorTo = "#fb923c", shadeColor = "#5b0000", targetType = "product", targetId = 17, targetUrl = "https://old.example")

    @Test fun onlyWhatTheStyleUsesIsSent() {
        assertEquals("#fde047", offer.body(false)["color_from"]); assertNull(offer.body(false)["shade_color"])
        val picture = offer.copy(style = "background").body(false)
        assertNull(picture["color_from"]); assertNull(picture["color_to"]); assertEquals("#5b0000", picture["shade_color"])
    }
    /** Promotions inform; only offers take money off. */
    @Test fun aPromotionTakesNothingOff() = assertNull(offer.copy(type = "promotion").body(false)["discount_percent"])
    @Test fun onlyTheChosenTargetIsSent() {
        assertEquals(17, offer.body(false)["target_id"]); assertNull(offer.body(false)["target_url"])
        val web = offer.copy(targetType = "url").body(false)
        assertNull(web["target_id"]); assertEquals("https://old.example", web["target_url"])
    }
    @Test fun saysWhatIsMissing() {
        assertNull(offer.problem(false))
        assertEquals("Choose a picture for this banner.", offer.copy(style = "picture").problem(false))
        assertEquals("Enter a discount from 1 to 100 percent.", offer.copy(discountPercent = "120").problem(false))
        assertEquals("Choose what the banner points at.", offer.copy(targetId = null).problem(false))
        assertEquals("Enter a web page address that starts with https://.", offer.copy(targetType = "url", targetUrl = "http://a.b").problem(false))
        assertEquals("Write a color like #c2410c.", offer.copy(colorTo = "#12").problem(false))
        assertEquals("The end must come after the start.", offer.copy(validFrom = "2027-01-05T09:00", validTo = "2027-01-04T09:00").problem(false))
    }
    @Test fun readsColorsAndPictures() { assertNull(hexColor("c2410c")); assertNotNull(hexColor("#C2410c")); assertTrue(byteArrayOf(0x89.toByte(), 80, 78, 71, 13).isPng) }
}
