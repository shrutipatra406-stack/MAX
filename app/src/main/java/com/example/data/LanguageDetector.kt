package com.example.data

enum class DetectedLanguage(
  val displayLabel: String,
  val ttsLocaleTag: String,
  val styleInstruction: String,
  val isBengaliFamily: Boolean = false,
  val isHindiFamily: Boolean = false,
  val isRomanized: Boolean = false,
  val isMixedWithEnglish: Boolean = false
) {
  BENGALI_SCRIPT(
    displayLabel = "Bengali",
    ttsLocaleTag = "bn-IN",
    styleInstruction = "Bengali script (বাংলা). Reply strictly in natural Bengali script.",
    isBengaliFamily = true
  ),
  BENGALI_ROMAN(
    displayLabel = "Bengali",
    ttsLocaleTag = "bn-IN",
    styleInstruction = "Bengali Roman (Banglish, written in English/Latin letters like 'Bhalo achi bhai, tui bol'). NEVER reply in Bengali Unicode script or pure English; ALWAYS reply in natural Romanized Bengali.",
    isBengaliFamily = true,
    isRomanized = true
  ),
  BENGALI_ENGLISH_MIX(
    displayLabel = "Bengali / English",
    ttsLocaleTag = "bn-IN",
    styleInstruction = "Bengali + English mix. Reply in the exact same natural Bengali + English code-switched mix.",
    isBengaliFamily = true,
    isRomanized = true,
    isMixedWithEnglish = true
  ),
  HINDI_SCRIPT(
    displayLabel = "Hindi",
    ttsLocaleTag = "hi-IN",
    styleInstruction = "Hindi Devanagari script (हिंदी). Reply strictly in natural Hindi Devanagari.",
    isHindiFamily = true
  ),
  HINDI_ROMAN(
    displayLabel = "Hindi",
    ttsLocaleTag = "hi-IN",
    styleInstruction = "Hindi Roman (Hinglish, written in English/Latin letters like 'Main badhiya hu bhai'). NEVER reply in Devanagari script or pure English; ALWAYS reply in natural Romanized Hindi.",
    isHindiFamily = true,
    isRomanized = true
  ),
  HINDI_ENGLISH_MIX(
    displayLabel = "Hindi / English",
    ttsLocaleTag = "hi-IN",
    styleInstruction = "Hindi + English mix. Reply in the exact same natural Hindi + English code-switched mix.",
    isHindiFamily = true,
    isRomanized = true,
    isMixedWithEnglish = true
  ),
  ENGLISH(
    displayLabel = "English",
    ttsLocaleTag = "en-US",
    styleInstruction = "English. Reply strictly in natural English."
  )
}

object LanguageDetector {

  private val bengaliRomanWords = setOf(
    "kemon", "achis", "acho", "achen", "achi", "bhalo", "valo", "tui", "tumi", "apni",
    "ami", "amra", "tomar", "tor", "apnar", "amar", "korchis", "korcho", "korchen",
    "korbo", "kori", "khobor", "khabar", "kothay", "kothai", "jacchis", "jacho",
    "jabo", "asche", "asbo", "bol", "bolo", "bolun", "bolchis", "shuno", "shun",
    "ekdom", "darun", "oshadharon", "dhonnobad", "nomoshkar", "nomoskar", "dada",
    "didi", "bondhu", "ki", "keno", "kobe", "kivabe", "koto", "eta", "ota", "seta",
    "ekhane", "okhane", "hoyeche", "hoise", "hobe", "parbo", "pari", "parchis",
    "chai", "lagbe", "bujhlam", "bujhchis", "bujhte", "jani", "jano", "janina",
    "thik", "thak", "thako", "mon", "bhabchi", "dekh", "dekho", "dekhi", "khub",
    "onek", "ektu", "sob", "shob", "ar", "ebong", "kintu", "jodi", "tobe", "tahole",
    "aaj", "kal", "ekhon", "pore", "abar", "cholo", "jai", "eso", "asho", "bhul",
    "mishti", "bhat", "mach", "ilish", "shorshe", "bangla", "kolkata", "dhaka",
    "kharap", "sundor", "shundor", "mojadar", "koutuk", "hashi", "ranna", "recipe"
  )

  private val hindiRomanWords = setOf(
    "kaise", "kaisa", "kaisi", "ho", "hai", "hain", "hu", "hoon", "main", "mein",
    "hum", "tum", "aap", "tu", "tera", "mera", "hamara", "tumhara", "aapka",
    "badhiya", "badiya", "theek", "thik", "accha", "acha", "achha", "kya", "kyun",
    "kyu", "kab", "kaha", "kahan", "kaun", "kitna", "kitne", "kar", "rahe", "raha",
    "rahi", "karo", "karna", "karenge", "batao", "bata", "bataiye", "suno", "sunao",
    "bol", "bolo", "boliye", "yaar", "dost", "bhaiya", "behen", "shukriya",
    "dhanyawad", "dhanyavad", "namaste", "namaskar", "haan", "han", "nahi", "nahin",
    "mat", "abhi", "aaj", "kal", "phir", "fir", "chalo", "chalte", "jana", "jao",
    "aao", "aaya", "gaya", "gayi", "dekho", "dekh", "samjhe", "samjha", "pata",
    "malum", "haal", "chal", "sab", "bahut", "bohot", "thoda", "zyada", "jyada",
    "aur", "lekin", "par", "agar", "toh", "kyunki", "isliye", "yahan", "wahan",
    "idhar", "udhar", "mujhe", "tujhe", "hame", "unhe", "khana", "khana", "chaiye",
    "chahiye", "pasand", "majedar", "chutkula", "hasao", "hindi", "zindagi", "kaam"
  )

  // Common English words that clearly indicate English presence (excluding shared slang like "bro", "ok", "hi")
  private val clearEnglishMarkers = setOf(
    "the", "is", "are", "was", "were", "am", "what", "where", "when", "why", "how",
    "who", "which", "that", "this", "these", "those", "have", "has", "had", "will",
    "would", "could", "should", "can", "please", "thank", "thanks", "hello", "good",
    "morning", "evening", "night", "today", "tomorrow", "yesterday", "weather",
    "time", "work", "office", "meeting", "project", "schedule", "make", "tell",
    "give", "explain", "about", "because", "with", "from", "your", "my", "our",
    "you", "they", "them", "very", "much", "nice", "great", "awesome", "help",
    "need", "want", "like", "know", "think", "going", "doing", "feeling", "doing",
    "feeling", "hungry", "tired", "happy", "sad", "funny", "joke", "story", "recipe",
    "cook", "food", "water", "music", "movie", "friend", "life", "day", "week"
  )

  fun detect(text: String, recognizerLocaleHint: String? = null): DetectedLanguage {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) {
      return hintToLanguage(recognizerLocaleHint) ?: DetectedLanguage.ENGLISH
    }

    val hasBengaliScript = trimmed.any { it in '\u0980'..'\u09FF' }
    val hasDevanagariScript = trimmed.any { it in '\u0900'..'\u097F' }

    val tokens = trimmed.lowercase()
      .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
      .split(Regex("""\s+"""))
      .filter { it.isNotBlank() }

    val englishCount = tokens.count { it in clearEnglishMarkers }
    val bengaliRomanHits = tokens.count { it in bengaliRomanWords }
    val hindiRomanHits = tokens.count { it in hindiRomanWords }

    // 1. Native Unicode scripts
    if (hasBengaliScript) {
      val latinWords = tokens.count { token -> token.all { it in 'a'..'z' } && token.length >= 2 }
      return if (englishCount >= 2 || latinWords >= 3) {
        DetectedLanguage.BENGALI_ENGLISH_MIX
      } else {
        DetectedLanguage.BENGALI_SCRIPT
      }
    }

    if (hasDevanagariScript) {
      val latinWords = tokens.count { token -> token.all { it in 'a'..'z' } && token.length >= 2 }
      return if (englishCount >= 2 || latinWords >= 3) {
        DetectedLanguage.HINDI_ENGLISH_MIX
      } else {
        DetectedLanguage.HINDI_SCRIPT
      }
    }

    // 2. Romanized Bengali vs Romanized Hindi vs Mix vs English
    if (bengaliRomanHits > 0 && bengaliRomanHits >= hindiRomanHits) {
      // Check if user mixed Bengali Roman + English
      val nonBengaliEnglishHits = tokens.count { it in clearEnglishMarkers && it !in bengaliRomanWords }
      return if (nonBengaliEnglishHits >= 2) {
        DetectedLanguage.BENGALI_ENGLISH_MIX
      } else {
        DetectedLanguage.BENGALI_ROMAN
      }
    }

    if (hindiRomanHits > 0 && hindiRomanHits > bengaliRomanHits) {
      val nonHindiEnglishHits = tokens.count { it in clearEnglishMarkers && it !in hindiRomanWords }
      return if (nonHindiEnglishHits >= 2) {
        DetectedLanguage.HINDI_ENGLISH_MIX
      } else {
        DetectedLanguage.HINDI_ROMAN
      }
    }

    // 3. Fallback to recognizer locale hint if text had ambiguous/short words (e.g. "hello", "ok")
    if (englishCount == 0) {
      hintToLanguage(recognizerLocaleHint)?.let { return it }
    }

    return DetectedLanguage.ENGLISH
  }

  private fun hintToLanguage(localeHint: String?): DetectedLanguage? {
    val hint = localeHint?.lowercase()?.trim() ?: return null
    return when {
      hint.startsWith("bn") -> DetectedLanguage.BENGALI_SCRIPT
      hint.startsWith("hi") -> DetectedLanguage.HINDI_SCRIPT
      hint.startsWith("en") -> DetectedLanguage.ENGLISH
      else -> null
    }
  }
}
