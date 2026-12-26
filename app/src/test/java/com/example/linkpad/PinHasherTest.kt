package com.example.linkpad

import com.example.linkpad.data.security.PinHasher
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinHasherTest {

    @Test
    fun validatesFourDigitPinFormat() {
        assertTrue(PinHasher.isValidPinFormat("1234"))
        assertTrue(PinHasher.isValidPinFormat("0000"))
        assertFalse(PinHasher.isValidPinFormat("123"))
        assertFalse(PinHasher.isValidPinFormat("12345"))
        assertFalse(PinHasher.isValidPinFormat("12ab"))
    }

    @Test
    fun verifiesMatchingPinAndRejectsWrongPin() {
        val salt = PinHasher.generateSaltHex()
        val hash = PinHasher.hashPin("4829", salt)

        assertTrue(PinHasher.verifyPin("4829", salt, hash))
        assertFalse(PinHasher.verifyPin("4820", salt, hash))
        assertFalse(PinHasher.verifyPin("4829", "wrong_salt", hash))
    }

    @Test
    fun generatesDifferentSaltsAndHashesForSamePin() {
        val saltA = PinHasher.generateSaltHex()
        val saltB = PinHasher.generateSaltHex()

        assertNotEquals(saltA, saltB)
        assertNotEquals(
            PinHasher.hashPin("7391", saltA),
            PinHasher.hashPin("7391", saltB)
        )
    }
}
