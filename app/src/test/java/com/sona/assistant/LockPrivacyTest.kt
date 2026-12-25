package com.sona.assistant

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockPrivacyTest {

    @Test
    fun lockedSecurePhoneHidesPrivateContent() {
        assertFalse(LockPrivacy.canShowPrivateContent(locked = true, secure = true))
    }

    @Test
    fun unlockedPhoneShowsPrivateContent() {
        assertTrue(LockPrivacy.canShowPrivateContent(locked = false, secure = true))
        assertTrue(LockPrivacy.canShowPrivateContent(locked = false, secure = false))
    }

    @Test
    fun swipeLockWithNoPinDoesNotHideContent() {
        // A lock screen with no PIN, pattern or password does not protect private data.
        assertTrue(LockPrivacy.canShowPrivateContent(locked = true, secure = false))
    }

    @Test
    fun lockedMessageTellsTheUserWhatToDo() {
        assertTrue(LockPrivacy.LOCKED_MESSAGE.contains("locked"))
        assertTrue(LockPrivacy.LOCKED_MESSAGE.contains("Unlock"))
    }
}
