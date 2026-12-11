package com.example

import com.example.data.ChatMessage
import com.example.data.DetectedLanguage
import com.example.data.LanguageDetector
import com.example.data.auth.PasswordUtils
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun testAutoLanguageDetection() {
    assertEquals(DetectedLanguage.BENGALI_ROMAN, LanguageDetector.detect("Kemon achis?"))
    assertEquals(DetectedLanguage.BENGALI_SCRIPT, LanguageDetector.detect("কেমন আছিস?"))
    assertEquals(DetectedLanguage.HINDI_ROMAN, LanguageDetector.detect("Kaise ho?"))
    assertEquals(DetectedLanguage.HINDI_SCRIPT, LanguageDetector.detect("कैसे हो?"))
    assertEquals(DetectedLanguage.ENGLISH, LanguageDetector.detect("How are you?"))
    assertEquals(
      DetectedLanguage.BENGALI_ENGLISH_MIX,
      LanguageDetector.detect("Kemon achis bro, today the weather is very nice")
    )
    assertEquals(
      DetectedLanguage.HINDI_ENGLISH_MIX,
      LanguageDetector.detect("Kaise ho bro, what is the schedule for today")
    )
  }

  @Test
  fun testPasswordHashingAndVerification() {
    val password = "StrongPassword123!"
    val salt = PasswordUtils.generateSalt()
    val hash = PasswordUtils.hashPassword(password, salt)

    assertTrue(PasswordUtils.verifyPassword(password, salt, hash))
    assertFalse(PasswordUtils.verifyPassword("WrongPassword", salt, hash))
  }

  @Test
  fun testImagePromptExtraction() {
    val messageWithPrompt = "Here is your requested image prompt:\n[IMAGE_PROMPT: A futuristic neon skyline of Kolkata at sunset]\nEnjoy generating it!"
    val extracted = ChatMessage.extractImagePrompt(messageWithPrompt)
    assertNotNull(extracted)
    assertEquals("A futuristic neon skyline of Kolkata at sunset", extracted)
  }
}
