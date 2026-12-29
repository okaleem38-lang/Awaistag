package com.awaistag.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CheckoutValidationTest {
    private val live = ShopProduct("p-1", "Phone Case", 1200.0, "Accessories", 5)

    @Test fun rejectsEmptyCart() {
        assertEquals("Your cart is empty.", checkoutCartIssue(emptyList(), listOf(live)))
    }

    @Test fun rejectsDemoProducts() {
        val demo = ShopProduct("demo-1", "Sample", 100.0, "Demo", 5)
        assertEquals(
            "Demo products cannot be ordered. Please choose a listed seller product.",
            checkoutCartIssue(listOf(demo), listOf(demo))
        )
    }

    @Test fun rejectsProductMissingFromLiveCatalogue() {
        assertEquals(
            "A cart product is no longer available. Remove it and add an available product again.",
            checkoutCartIssue(listOf(live), emptyList())
        )
    }

    @Test fun rejectsInsufficientStockForRepeatedCartItems() {
        val cart = listOf(live, live, live, live, live, live)
        assertEquals(
            "Stock changed for Phone Case. Please review your cart before ordering.",
            checkoutCartIssue(cart, listOf(live))
        )
    }

    @Test fun rejectsPriceChanges() {
        val stale = live.copy(price = 1100.0)
        assertEquals(
            "The price for Phone Case has changed. Remove it and add it again to confirm the current price.",
            checkoutCartIssue(listOf(stale), listOf(live))
        )
    }

    @Test fun acceptsCurrentAvailableProduct() {
        assertNull(checkoutCartIssue(listOf(live, live), listOf(live)))
    }
}
