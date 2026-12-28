package com.sona.assistant

import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.Base64
import java.util.Locale
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Pure helpers for the ten improvements. Unit-tested without Android. */

/** Removes markdown, code fences and bracket words before Sona shows or speaks a reply. */
object ReplyText {
    fun clean(text: String): String {
        var s = text
        // Code blocks and inline code.
        s = s.replace(Regex("```[\\s\\S]*?```"), " ")
        s = s.replace(Regex("`([^`]*)`"), "$1")
        // Markdown links and images.
        s = s.replace(Regex("!\\[[^\\]]*\\]\\([^)]*\\)"), " ")
        s = s.replace(Regex("\\[([^\\]]*)\\]\\([^)]*\\)"), "$1")
        // Remove every bracket mark but keep the words inside, so no bracket reaches the voice.
        s = s.replace(Regex("[\\[\\]{}<>]"), " ")
        // Markdown marks and rule lines.
        s = s.replace(Regex("[*_#~|]"), " ")
        s = s.replace(Regex("\\s+"), " ").trim()
        // A removed bracket must not leave a space before a full stop or comma.
        return s.replace(Regex("\\s+([.,!?;:])"), "$1").trim()
    }
}

object AiErrorText {
    /** Turns a raw network or API error into a short, clear sentence with its own reason. */
    fun friendly(raw: String): String {
        val t = raw.lowercase(Locale.US)
        val serverCode = Regex("\\b5\\d\\d\\b").find(raw)?.value
        return when {
            t.contains("local-only") -> raw
            t.contains("add a model key") -> raw
            t.contains("update") || t.contains("too old") -> raw
            t.contains("429") || t.contains("rate limit") || t.contains("quota") ||
                t.contains("resource_exhausted") ->
                "The free AI limit is full for now. Wait a minute and try again. Device commands still work."
            t.contains("402") || t.contains("insufficient balance") || t.contains("payment required") ||
                t.contains("credit") ->
                "The AI key has no credit left. Add credit or use another key in Settings. Device commands still work."
            t.contains("401") || t.contains("403") || t.contains("invalid api key") ||
                t.contains("api key not valid") || t.contains("unauthorized") ||
                t.contains("permission denied") ->
                "The model key did not work because the AI service refused it. Check the key and AI service in Settings."
            t.contains("not activated") || t.contains("activate the model") ||
                t.contains("modelnotopen") || t.contains("model not open") ->
                "The BytePlus account has not turned on this model. Turn it on in the BytePlus ModelArk console, " +
                    "or use Google Gemini in Settings."
            t.contains("404") || t.contains("model not found") || t.contains("not found for api version") ||
                t.contains("does not exist") || t.contains("invalid model") ||
                t.contains("invalid name") ->
                "The model name is not right, so the AI service did not find it. Check the model name in Settings."
            serverCode != null || t.contains("internal server error") || t.contains("service unavailable") ||
                t.contains("bad gateway") ->
                "The AI service had a server problem" + (if (serverCode != null) " (Error $serverCode)" else "") +
                    ". Wait a moment and try again. Device commands still work."
            t.contains("ssl") || t.contains("certificate") || t.contains("certpath") ->
                "The secure connection to the AI service failed. Check the date and time on your phone and try again."
            t.contains("timed out") || t.contains("timeout") ->
                "The AI service took too long to answer. Check your internet connection and try again."
            t.contains("400") || t.contains("bad request") || t.contains("invalid argument") ->
                "The AI service did not accept the request. Try different words, or check the model name in Settings."
            t.contains("unknownhost") || t.contains("unable to resolve host") ||
                t.contains("no address associated") || t.contains("failed to connect") ||
                t.contains("connectexception") || t.contains("network is unreachable") ||
                t.contains("socket") || t.contains("econnrefused") || t.contains("no internet") ->
                "No internet connection. Check Wi-Fi or mobile data, then try again. " +
                    "Device commands still work."
            t.contains("no ai provider") ->
                "No AI service has a key. Add a model key in Settings. Device commands still work."
            else ->
                "The AI service is not working right now. It gave an unknown error. Check your internet connection " +
                    "and model key in Settings. Device commands still work. Say help to see them."
        }
    }
}

/** Plain reasons for app faults, so each fault shows what really went wrong. */
object FaultText {
    fun cause(e: Throwable): String {
        val name = e.javaClass.simpleName
        val msg = e.message?.replace(Regex("\\s+"), " ")?.trim()?.take(120)
        return when {
            e is SecurityException ->
                "Sona does not have the needed permission. Check permissions in Settings."
            name == "ActivityNotFoundException" ->
                "No app on this phone can handle that action."
            e is IllegalArgumentException ->
                msg?.takeIf { it.isNotBlank() } ?: "Some details were not valid."
            e is IllegalStateException ->
                msg?.takeIf { it.isNotBlank() } ?: "The app was not ready for this action."
            !msg.isNullOrBlank() -> msg
            else -> "An unexpected app error happened."
        }
    }

    fun actionFailed(action: String, e: Throwable): String =
        "I could not $action. Reason: " + cause(e)
}

object OfflineReplies {
    /** Small local replies used when the AI is not reachable. */
    fun answer(raw: String): String? {
        val t = raw.lowercase(Locale.US).trim().trimEnd('?', '.', '!')
        return when {
            t == "hello" || t == "hi" || t == "hey" || t == "namaste" || t == "namaskar" ->
                "Hello. How can I help?"
            t == "thank you" || t == "thanks" || t == "dhanyavaad" || t == "shukriya" ->
                "You are welcome."
            t == "how are you" -> "I am ready to help."
            t.startsWith("good morning") -> "Good morning."
            t.startsWith("good evening") -> "Good evening."
            t.startsWith("good night") -> "Good night."
            else -> null
        }
    }
}

object MixedLanguage {
    private data class Rule(val regex: Regex, val replacement: String)

    private val rules = listOf(
        Rule(Regex("^(?:please\\s+|pls\\s+)?(?:call|phone)\\s+(?:karo|kar do|karna)\\s+(.+)$", RegexOption.IGNORE_CASE), "call $1"),
        Rule(Regex("^(.+?)\\s+ko\\s+(?:call|phone)\\s+(?:karo|kar do|karna)$", RegexOption.IGNORE_CASE), "call $1"),
        Rule(Regex("^(?:whatsapp|whats app)\\s+(?:karo|kar do)\\s+(.+)$", RegexOption.IGNORE_CASE), "whatsapp $1"),
        Rule(Regex("^(.+?)\\s+ko\\s+whatsapp\\s+(?:karo|kar do)$", RegexOption.IGNORE_CASE), "whatsapp $1"),
        Rule(Regex("^(?:kitne baje hain|kitna time hua|samay kya hai|time kya hai)$", RegexOption.IGNORE_CASE), "what time is it"),
        Rule(Regex("^(?:aaj kya din hai|aaj ki tarikh|aaj ki date)$", RegexOption.IGNORE_CASE), "what is the date"),
        Rule(Regex("^(?:aaj ka mausam|mausam kaisa hai|weather kaisa hai)$", RegexOption.IGNORE_CASE), "weather"),
        Rule(Regex("^(?:battery kitni hai|battery kitni bachi hai)$", RegexOption.IGNORE_CASE), "battery"),
        Rule(Regex("^(?:torch|flashlight)\\s+(?:on|chalu)(?:\\s+karo|\\s+kar do)?$", RegexOption.IGNORE_CASE), "flashlight on"),
        Rule(Regex("^(?:torch|flashlight)\\s+(?:off|band)(?:\\s+karo|\\s+kar do)?$", RegexOption.IGNORE_CASE), "flashlight off"),
        Rule(Regex("^volume\\s+(?:badhao|badha do|up karo)$", RegexOption.IGNORE_CASE), "volume up"),
        Rule(Regex("^volume\\s+(?:kam karo|ghatao|down karo)$", RegexOption.IGNORE_CASE), "volume down"),
        Rule(Regex("^(?:alarm|ghanti)\\s+(?:laga do|lagaao|set karo)\\s+(.+)$", RegexOption.IGNORE_CASE), "set an alarm for $1"),
        Rule(Regex("^timer\\s+(?:laga do|lagao|chalu karo)\\s+(.+)$", RegexOption.IGNORE_CASE), "timer $1"),
        Rule(Regex("^(?:photo|selfie|tasveer)\\s+(?:kheencho|kheench do|lo)$", RegexOption.IGNORE_CASE), "open camera"),
        Rule(Regex("^camera\\s+(?:kholo|on karo|chalu karo)$", RegexOption.IGNORE_CASE), "open camera"),
        Rule(Regex("^gaana\\s+(?:bajao|chalao)\\s+(.+)$", RegexOption.IGNORE_CASE), "play $1"),
        Rule(Regex("^(?:kya kar sakte ho|kya kar sakti ho|madad chahiye)$", RegexOption.IGNORE_CASE), "what can you do"),
        Rule(Regex("^(?:dhanyavaad|shukriya|thank u)$", RegexOption.IGNORE_CASE), "thank you"),
        Rule(Regex("^(?:namaste|namaskar)$", RegexOption.IGNORE_CASE), "hello"),
        // Hindi commands.
        Rule(Regex("^(?:गैलरी|फ़ोटो गैलरी|फोटो गैलरी)\\s+(?:खोलो|खोल दो|दिखाओ|खोलिए)$"), "open gallery"),
        Rule(Regex("^(?:कैमरा|कैमरा ऐप)\\s+(?:खोलो|खोल दो|चालू करो)$"), "open camera"),
        Rule(Regex("^(?:समय क्या है|कितने बजे हैं|कितना समय हुआ)$"), "what time is it"),
        Rule(Regex("^(?:आज की तारीख|आज कौन सी तारीख है|आज क्या दिन है)$"), "what is the date"),
        Rule(Regex("^(?:टॉर्च|फ्लैशलाइट)\\s+(?:जलाओ|चालू करो|ऑन करो)$"), "flashlight on"),
        Rule(Regex("^(?:टॉर्च|फ्लैशलाइट)\\s+(?:बंद करो|बुझाओ|ऑफ करो)$"), "flashlight off"),
        Rule(Regex("^(?:आवाज़|वॉल्यूम)\\s+(?:बढ़ाओ|बढ़ा दो)$"), "volume up"),
        Rule(Regex("^(?:आवाज़|वॉल्यूम)\\s+(?:कम करो|घटाओ)$"), "volume down"),
        Rule(Regex("^(?:मौसम कैसा है|आज का मौसम)$"), "weather"),
        // Bengali commands.
        Rule(Regex("^(?:গ্যালারি|ফটো গ্যালারি|ছবির গ্যালারি)\\s+(?:খোলো|খুলে দাও|দেখাও|খুলুন)$"), "open gallery"),
        Rule(Regex("^(?:ক্যামেরা|ক্যামেরা অ্যাপ)\\s+(?:খোলো|খুলে দাও|চালু করো)$"), "open camera"),
        Rule(Regex("^(?:সময় কত|কয়টা বাজে|এখন কয়টা বাজে)$"), "what time is it"),
        Rule(Regex("^(?:আজকের তারিখ|আজ কী তারিখ|আজ কী দিন)$"), "what is the date"),
        Rule(Regex("^(?:টর্চ|ফ্ল্যাশলাইট)\\s+(?:জ্বালাও|চালু করো|অন করো)$"), "flashlight on"),
        Rule(Regex("^(?:টর্চ|ফ্ল্যাশলাইট)\\s+(?:নেভাও|বন্ধ করো|অফ করো)$"), "flashlight off"),
        Rule(Regex("^(?:ভলিউম|আওয়াজ)\\s+(?:বাড়াও|বাড়িয়ে দাও)$"), "volume up"),
        Rule(Regex("^(?:ভলিউম|আওয়াজ)\\s+(?:কমাও|কমিয়ে দাও)$"), "volume down"),
        Rule(Regex("^(?:আবহাওয়া কেমন|আজকের আবহাওয়া)$"), "weather"),
        Rule(Regex("^(?:বন্ধু|নমস্কার)$"), "hello")
    )

    /** Returns an English command for common mixed Hindi-English phrases, or null. */
    fun normalize(raw: String): String? {
        val t = raw.trim().trimEnd('?', '.', '!')
        if (t.isBlank()) return null
        for (rule in rules) {
            val m = rule.regex.matchEntire(t) ?: continue
            val any = m.groupValues.getOrNull(1)?.trim().orEmpty()
            val out = rule.replacement.replace("\$1", any).trim()
            if (out.isNotBlank()) return out
        }
        return null
    }
}

object Corrections {
    private val remember = Regex(
        "^(?:remember|note)(?:\\s+that)?\\s+(.+?)\\s+(?:as|means|is)\\s+(.+)$",
        RegexOption.IGNORE_CASE
    )

    /** "remember Reetam as Ritam" -> alias to contact name. Personal facts are not matched. */
    fun parseRemember(raw: String): Pair<String, String>? {
        val t = raw.trim()
        if (t.lowercase(Locale.US).startsWith("remember that my ")) return null
        val m = remember.matchEntire(t) ?: return null
        val alias = m.groupValues[1].trim().trim('"', '\'')
        val target = m.groupValues[2].trim().trim('"', '\'')
        if (alias.length < 2 || target.length < 2) return null
        // "remember Ritam is my friend" is a statement, not a name correction.
        if (target.lowercase(Locale.US).startsWith("my ")) return null
        if (alias.lowercase(Locale.US).let { it.startsWith("this ") || it.startsWith("that ") }) return null
        return alias to target
    }

    /** Uses a saved alias when the spoken name matches it. */
    fun applyAlias(query: String, aliases: Map<String, String>): String {
        val key = ContactMatch.spokenNorm(query)
        if (key.isBlank()) return query
        return aliases[key]?.takeIf { it.isNotBlank() } ?: query
    }

    fun encodeAliases(map: Map<String, String>): String =
        map.entries.joinToString("\n") { (k, v) ->
            b64(k) + "\t" + b64(v)
        }

    fun decodeAliases(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        raw.split("\n").forEach { line ->
            val parts = line.split("\t")
            if (parts.size != 2) return@forEach
            val k = unb64(parts[0]) ?: return@forEach
            val v = unb64(parts[1]) ?: return@forEach
            if (k.isNotBlank() && v.isNotBlank()) out[k] = v
        }
        return out
    }

    private fun b64(s: String) = Base64.getEncoder().encodeToString(s.toByteArray(Charsets.UTF_8))
    private fun unb64(s: String): String? = try {
        String(Base64.getDecoder().decode(s), Charsets.UTF_8)
    } catch (_: Exception) {
        null
    }
}

/** Splits a streaming reply into sentences, so the first sentence can be spoken early. */
class SentenceStream {
    private val buffer = StringBuilder()

    fun feed(delta: String): List<String> {
        if (delta.isNotEmpty()) buffer.append(delta)
        val out = ArrayList<String>()
        while (true) {
            val end = firstSentenceEnd() ?: break
            val sentence = buffer.substring(0, end + 1).trim()
            buffer.delete(0, end + 1)
            if (sentence.isNotEmpty()) out.add(sentence)
        }
        return out
    }

    fun flush(): String {
        val rest = buffer.toString().trim()
        buffer.setLength(0)
        return rest
    }

    private fun firstSentenceEnd(): Int? {
        for (i in buffer.indices) {
            val ch = buffer[i]
            if (ch == '.' || ch == '!' || ch == '?') {
                val next = buffer.getOrNull(i + 1)
                // Wait for more text if a decimal point could still be coming.
                if (ch == '.' && next != null && next.isDigit()) continue
                if (i >= 1) return i
            }
        }
        return null
    }
}

/** Server-sent event helpers and stream assembly, kept pure for tests. */
object SseParser {
    /** Returns the data part of an SSE line, or null for comments, blanks, and [DONE]. */
    fun dataPayload(line: String): String? {
        val t = line.trim()
        if (!t.startsWith("data:")) return null
        val data = t.removePrefix("data:").trim()
        return if (data.isEmpty() || data == "[DONE]") null else data
    }
}

data class StreamDelta(
    val content: String = "",
    val toolIndex: Int = -1,
    val toolName: String = "",
    val toolArguments: String = ""
)

data class ParsedTool(val name: String, val arguments: String)

/** Joins streaming text chunks and tool call argument chunks into one reply. */
class StreamAssembler {
    private val text = StringBuilder()
    private val toolNames = HashMap<Int, String>()
    private val toolArgs = HashMap<Int, StringBuilder>()

    fun add(delta: StreamDelta) {
        if (delta.content.isNotEmpty()) text.append(delta.content)
        if (delta.toolIndex >= 0) {
            if (delta.toolName.isNotBlank()) toolNames[delta.toolIndex] = delta.toolName
            if (delta.toolArguments.isNotEmpty()) {
                toolArgs.getOrPut(delta.toolIndex) { StringBuilder() }.append(delta.toolArguments)
            }
        }
    }

    fun contentText(): String = text.toString().trim()

    fun toolCalls(): List<ParsedTool> = toolNames.keys.sorted().mapNotNull { index ->
        val name = toolNames[index]?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        ParsedTool(name, toolArgs[index]?.toString() ?: "")
    }
}

object ReminderRules {
    /** Past-due reminders fire almost at once when the phone boots or wakes up. */
    fun alarmTime(atMillis: Long, nowMillis: Long): Long =
        if (atMillis > nowMillis) atMillis else nowMillis + 2000L

    fun isOverdue(atMillis: Long, nowMillis: Long, graceMillis: Long = 60_000L): Boolean =
        atMillis < nowMillis - graceMillis
}

object Favourites {
    const val MAX = 5

    fun add(list: List<String>, raw: String): List<String> {
        val name = clean(raw)
        if (name.isBlank()) return list
        val key = ContactMatch.spokenNorm(name)
        if (list.any { ContactMatch.spokenNorm(it) == key }) return list
        return (list + name).take(MAX)
    }

    fun remove(list: List<String>, raw: String): List<String> {
        val key = ContactMatch.spokenNorm(raw)
        return list.filterNot { ContactMatch.spokenNorm(it) == key }
    }

    private fun clean(raw: String): String =
        raw.trim().trim('"', '\'').split(Regex("\\s+")).joinToString(" ") {
            if (it.isEmpty()) it else it.replaceFirstChar { ch -> ch.uppercaseChar() }
        }
}

object WakeTuning {
    /** After two wrong wakes, switch to the stricter keyword file. */
    const val WRONG_WAKES_UNTIL_STRICT = 2

    fun isWrongWake(raw: String): Boolean {
        val t = raw.lowercase(Locale.US).trim().trimEnd('.', '!', '?', ',').replace(",", "")
        return t == "wrong wake" || t == "false wake" || t == "that was a false wake" ||
            t == "that was a wrong wake" || t == "you woke for no reason" ||
            t == "sona wrong wake" || t == "not a real wake" ||
            t.endsWith(" wrong wake") || t.endsWith(" false wake")
    }

    fun nextStrict(count: Int, alreadyStrict: Boolean): Boolean =
        alreadyStrict || count >= WRONG_WAKES_UNTIL_STRICT
}

object OfflineSpeech {
    /** Retry with the phone's own speech recognizer after a network error on Android 13+. */
    fun shouldRetryOnDevice(errorCode: Int, triedOnDevice: Boolean, sdk: Int, available: Boolean): Boolean {
        if (triedOnDevice || sdk < 33 || !available) return false
        return errorCode == android.speech.SpeechRecognizer.ERROR_NETWORK ||
            errorCode == android.speech.SpeechRecognizer.ERROR_NETWORK_TIMEOUT
    }
}

/** Restore rules: future reminders only, safe settings only, known AI providers only. */
data class RestorePlan(val reminders: List<BackupReminder>, val skippedOld: Int)

object BackupRules {
    fun safeSettings(settings: Map<String, String>): Map<String, String> =
        settings.filterKeys { !it.startsWith("api_key") }

    fun providerOrNull(saved: String?, validProviders: Set<String>): String? =
        saved?.takeIf { it in validProviders }

    fun planRestore(data: BackupData, nowMillis: Long, validProviders: Set<String>): RestorePlan {
        val future = ArrayList<BackupReminder>()
        var skipped = 0
        for (r in data.reminders) {
            if (r.atMillis > nowMillis) future.add(r) else skipped++
        }
        return RestorePlan(future, skipped)
    }
}

/** Backup data kept as plain text. No API key is ever included. */
data class BackupData(
    val settings: Map<String, String> = emptyMap(),
    val notes: List<String> = emptyList(),
    val expenses: List<Pair<Double, String>> = emptyList(),
    val facts: Map<String, String> = emptyMap(),
    val aliases: Map<String, String> = emptyMap(),
    val favourites: List<String> = emptyList(),
    val skills: List<CustomSkill> = emptyList(),
    val reminders: List<BackupReminder> = emptyList()
)

data class BackupReminder(val atMillis: Long, val message: String)

sealed class BackupOpen {
    data class Ok(val data: BackupData) : BackupOpen()
    object NeedPassword : BackupOpen()
    object WrongPassword : BackupOpen()
    object BadFile : BackupOpen()
}

object BackupCodec {
    const val HEADER = "SONA_BACKUP_V1"
    const val LOCKED_HEADER = "SONA_BACKUP_V2_LOCKED"
    private const val ITERATIONS = 120_000
    private const val SALT_BYTES = 16
    private const val NONCE_BYTES = 12

    private fun b64Bytes(bytes: ByteArray) = Base64.getEncoder().encodeToString(bytes)
    private fun unb64Bytes(s: String): ByteArray? = try {
        Base64.getDecoder().decode(s)
    } catch (_: Exception) {
        null
    }

    private fun deriveKey(password: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    /** Encrypts the backup with a password. A wrong password cannot open it. */
    fun encodeLocked(data: BackupData, password: String): String {
        require(password.isNotEmpty()) { "Password is empty" }
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val nonce = ByteArray(NONCE_BYTES).also { SecureRandom().nextBytes(it) }
        val key = deriveKey(password, salt, ITERATIONS)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
        cipher.updateAAD(LOCKED_HEADER.toByteArray(Charsets.UTF_8))
        val encrypted = cipher.doFinal(encodePlain(data).toByteArray(Charsets.UTF_8))
        return listOf(
            LOCKED_HEADER,
            "iter\t$ITERATIONS",
            "salt\t${b64Bytes(salt)}",
            "nonce\t${b64Bytes(nonce)}",
            "data\t${b64Bytes(encrypted)}"
        ).joinToString("\n")
    }

    fun decode(raw: String): BackupData? = (open(raw, null) as? BackupOpen.Ok)?.data

    /** Opens a plain or locked backup file. */
    fun open(raw: String, password: String? = null): BackupOpen {
        val trimmed = raw.trim()
        val first = trimmed.lineSequence().firstOrNull()?.trim()
        return when (first) {
            HEADER -> decodePlain(trimmed)?.let { BackupOpen.Ok(it) } ?: BackupOpen.BadFile
            LOCKED_HEADER -> openLocked(trimmed, password)
            else -> BackupOpen.BadFile
        }
    }

    private fun openLocked(raw: String, password: String?): BackupOpen {
        if (password.isNullOrEmpty()) return BackupOpen.NeedPassword
        val fields = HashMap<String, String>()
        raw.lineSequence().drop(1).forEach { line ->
            if (line.isBlank()) return@forEach
            val p = line.split("\t", limit = 2)
            if (p.size == 2) fields[p[0]] = p[1]
        }
        val iterations = fields["iter"]?.toIntOrNull() ?: return BackupOpen.BadFile
        if (iterations < 10_000 || iterations > 2_000_000) return BackupOpen.BadFile
        val salt = unb64Bytes(fields["salt"] ?: return BackupOpen.BadFile) ?: return BackupOpen.BadFile
        val nonce = unb64Bytes(fields["nonce"] ?: return BackupOpen.BadFile) ?: return BackupOpen.BadFile
        val encrypted = unb64Bytes(fields["data"] ?: return BackupOpen.BadFile) ?: return BackupOpen.BadFile
        if (salt.size < 8 || nonce.size < NONCE_BYTES) return BackupOpen.BadFile
        return try {
            val key = deriveKey(password, salt, iterations)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
            cipher.updateAAD(LOCKED_HEADER.toByteArray(Charsets.UTF_8))
            val plain = String(cipher.doFinal(encrypted), Charsets.UTF_8)
            decodePlain(plain)?.let { BackupOpen.Ok(it) } ?: BackupOpen.BadFile
        } catch (_: AEADBadTagException) {
            BackupOpen.WrongPassword
        } catch (_: GeneralSecurityException) {
            BackupOpen.WrongPassword
        } catch (_: Exception) {
            BackupOpen.BadFile
        }
    }

    private fun b64(s: String) = Base64.getEncoder().encodeToString(s.toByteArray(Charsets.UTF_8))
    private fun unb64(s: String): String? = try {
        String(Base64.getDecoder().decode(s), Charsets.UTF_8)
    } catch (_: Exception) {
        null
    }

    fun encode(data: BackupData): String = encodePlain(data)

    private fun encodePlain(data: BackupData): String {
        val lines = ArrayList<String>()
        lines.add(HEADER)
        data.settings.toSortedMap().forEach { (k, v) -> lines.add("setting\t${b64(k)}\t${b64(v)}") }
        data.notes.forEach { lines.add("note\t${b64(it)}") }
        data.expenses.forEach { (amount, item) -> lines.add("expense\t$amount\t${b64(item)}") }
        data.facts.forEach { (k, v) -> lines.add("fact\t${b64(k)}\t${b64(v)}") }
        data.aliases.forEach { (k, v) -> lines.add("alias\t${b64(k)}\t${b64(v)}") }
        data.favourites.forEach { lines.add("favourite\t${b64(it)}") }
        data.skills.forEach { lines.add("skill\t${b64(it.phrase)}\t${b64(it.target)}") }
        data.reminders.forEach { r -> lines.add("reminder\t${r.atMillis}\t${b64(r.message)}") }
        return lines.joinToString("\n")
    }

    /** Returns null when the text is not a plain Sona backup. */
    private fun decodePlain(raw: String): BackupData? {
        val lines = raw.trim().lines()
        if (lines.firstOrNull()?.trim() != HEADER) return null
        val settings = LinkedHashMap<String, String>()
        val notes = ArrayList<String>()
        val expenses = ArrayList<Pair<Double, String>>()
        val facts = LinkedHashMap<String, String>()
        val aliases = LinkedHashMap<String, String>()
        val favourites = ArrayList<String>()
        val skills = ArrayList<CustomSkill>()
        val reminders = ArrayList<BackupReminder>()
        for (line in lines.drop(1)) {
            if (line.isBlank()) continue
            val p = line.split("\t")
            when (p[0]) {
                "setting" -> if (p.size >= 3) {
                    val k = unb64(p[1]); val v = unb64(p[2])
                    if (k != null && v != null && !k.startsWith("api_key")) settings[k] = v
                }
                "note" -> if (p.size >= 2) unb64(p[1])?.let { notes.add(it) }
                "expense" -> if (p.size >= 3) {
                    val amount = p[1].toDoubleOrNull(); val item = unb64(p[2])
                    if (amount != null && item != null) expenses.add(amount to item)
                }
                "fact" -> if (p.size >= 3) {
                    val k = unb64(p[1]); val v = unb64(p[2])
                    if (k != null && v != null) facts[k] = v
                }
                "alias" -> if (p.size >= 3) {
                    val k = unb64(p[1]); val v = unb64(p[2])
                    if (k != null && v != null) aliases[k] = v
                }
                "favourite" -> if (p.size >= 2) unb64(p[1])?.let { favourites.add(it) }
                "skill" -> if (p.size >= 3) {
                    val a = unb64(p[1]); val b = unb64(p[2])
                    if (a != null && b != null && a.isNotBlank() && b.isNotBlank()) skills.add(CustomSkill(a, b))
                }
                "reminder" -> if (p.size >= 3) {
                    val at = p[1].toLongOrNull(); val msg = unb64(p[2])
                    if (at != null && msg != null && at > 0 && msg.isNotBlank()) reminders.add(BackupReminder(at, msg))
                }
            }
        }
        return BackupData(settings, notes, expenses, facts, aliases, favourites, skills, reminders)
    }
}
