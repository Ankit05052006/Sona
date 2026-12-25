package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 5: banking, payment, password and OTP screens are always refused. */
class ScreenGuardTest {

    @Test
    fun bankingAndPaymentPackagesAreForbidden() {
        assertTrue(ScreenGuard.isForbiddenPackage("com.paytm"))
        assertTrue(ScreenGuard.isForbiddenPackage("net.one97.paytm"))
        assertTrue(ScreenGuard.isForbiddenPackage("com.phonepe.app"))
        assertTrue(ScreenGuard.isForbiddenPackage("com.google.android.apps.nbu.paisa.user"))
        assertTrue(ScreenGuard.isForbiddenPackage("in.org.npci.upiapp"))
        assertTrue(ScreenGuard.isForbiddenPackage("com.sbi.upi"))
        assertFalse(ScreenGuard.isForbiddenPackage("com.android.settings"))
        assertFalse(ScreenGuard.isForbiddenPackage("com.whatsapp"))
    }

    @Test
    fun passwordOtpAndPaymentScreensAreForbidden() {
        assertTrue(ScreenGuard.isForbiddenScreen("com.android.settings", "Enter your PIN"))
        assertTrue(ScreenGuard.isForbiddenScreen("com.whatsapp", "Your OTP is 123456"))
        assertTrue(ScreenGuard.isForbiddenScreen("com.chrome", "Enter CVV"))
        assertTrue(ScreenGuard.isForbiddenScreen("com.vendor.app", "UPI PIN"))
        assertTrue(ScreenGuard.isForbiddenScreen("com.vendor.app", "Make payment now"))
        assertFalse(ScreenGuard.isForbiddenScreen("com.android.settings", "Wi-Fi Settings"))
        assertFalse(ScreenGuard.isForbiddenScreen("com.whatsapp", "Chat with Mum"))
    }

    @Test
    fun refusalExplainsWhyAndNullWhenSafe() {
        val refusal = ScreenGuard.refusal("com.phonepe.app", "Home")
        assertNotNull(refusal)
        assertTrue(refusal!!.contains("banking, payment, password or OTP"))
        assertNull(ScreenGuard.refusal("com.android.settings", "Wi-Fi Settings"))
    }

    @Test
    fun irreversibleLabelsAreFound() {
        assertTrue(ScreenGuard.isIrreversible("Send"))
        assertTrue(ScreenGuard.isIrreversible("Delete"))
        assertTrue(ScreenGuard.isIrreversible("Pay now"))
        assertTrue(ScreenGuard.isIrreversible("Confirm order"))
        assertTrue(ScreenGuard.isIrreversible("Uninstall"))
        assertTrue(ScreenGuard.isIrreversible("Transfer"))
        assertFalse(ScreenGuard.isIrreversible("Settings"))
        assertFalse(ScreenGuard.isIrreversible("Next"))
        assertFalse(ScreenGuard.isIrreversible("Wi-Fi"))
    }

    @Test
    fun packagePrefixDoesNotMatchUnrelatedNames() {
        // A package that only starts with the letters must not be blocked.
        assertFalse(ScreenGuard.isForbiddenPackage("com.sbix.notes"))
        assertEquals(false, ScreenGuard.isForbiddenPackage("com.whatsapp"))
    }
}
