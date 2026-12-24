package com.openword.app.ui.art

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BuiltInAvatarTest {
    @Test
    fun `tells collected and custom avatars from uploaded photos`() {
        assertEquals(BuiltInAvatar.Collected(17), BuiltInAvatar.of("https://openword.umarazam.com/avatars/17.webp"))
        assertTrue(BuiltInAvatar.of("https://x.test/avatars/custom/0-0-0-0-0-0-0-0-0-0-0-0.webp") is BuiltInAvatar.Custom)
        assertNull(BuiltInAvatar.of("https://x.test/photos/17.webp"))
        assertNull(BuiltInAvatar.of(""))
    }
}
