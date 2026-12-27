package com.sona.assistant

import android.content.Context

/** Short phrases for the built-in replies (maths and weather) in each language. */
data class LocalPhrases(
    val answer: String,
    val divideByZero: String,
    val badSum: String,
    val cityAsk: String,
    val notFound: String,
    val weatherFail: String,
    val clear: String,
    val cloudy: String,
    val fog: String,
    val drizzle: String,
    val rain: String,
    val snow: String,
    val storm: String
)

/** Local words for maths, weather, and jokes, with English as the safe fallback. */
object LocalText {

    private val english = LocalPhrases(
        answer = "Answer",
        divideByZero = "I cannot divide by zero.",
        badSum = "I could not solve that sum. Try a simpler one.",
        cityAsk = "Tell me a city. Say: weather in Delhi.",
        notFound = "Not found:",
        weatherFail = "I could not check the weather. Check the internet connection and try again.",
        clear = "clear",
        cloudy = "cloudy",
        fog = "foggy",
        drizzle = "drizzle",
        rain = "rain",
        snow = "snow",
        storm = "thunderstorm"
    )

    private fun p(
        answer: String,
        divideByZero: String,
        badSum: String,
        cityAsk: String,
        notFound: String,
        weatherFail: String,
        clear: String,
        cloudy: String,
        fog: String,
        drizzle: String,
        rain: String,
        snow: String,
        storm: String
    ) = LocalPhrases(answer, divideByZero, badSum, cityAsk, notFound, weatherFail, clear, cloudy, fog, drizzle, rain, snow, storm)

    private val map: Map<String, LocalPhrases> = mapOf(
        "hi-IN" to p(
            "उत्तर", "शून्य से भाग नहीं दे सकती।", "यह सवाल हल नहीं कर सकी।",
            "शहर बताइए। कहिए: दिल्ली में मौसम।", "नहीं मिला:",
            "मौसम नहीं देख सकी। इंटरनेट जाँचिए और फिर कोशिश कीजिए।",
            "साफ़", "बादल", "कोहरा", "फुहार", "बारिश", "बर्फ़", "आंधी-तूफ़ान"
        ),
        "as-IN" to p(
            "উত্তৰ", "শূন্যৰে ভাগ কৰিব নোৱাৰোঁ।", "এই যোগফলটো সমাধান কৰিব নোৱাৰিলোঁ।",
            "নগৰৰ নাম কওক। কওক: দিল্লীত বতৰ।", "পোৱা নগ'ল:",
            "বতৰ চাব নোৱাৰিলোঁ। ইণ্টাৰনেট পৰীক্ষা কৰি পুনৰ চেষ্টা কৰক।",
            "পৰিষ্কাৰ", "মেঘলা", "কুঁৱলী", "সৰু বৰষুণ", "বৰষুণ", "বৰফ", "ধুমুহা-বজ্ৰপাত"
        ),
        "bn-IN" to p(
            "উত্তর", "শূন্য দিয়ে ভাগ করতে পারি না।", "এই অঙ্কটি সমাধান করতে পারিনি।",
            "শহরের নাম বলুন। বলুন: দিল্লিতে আবহাওয়া।", "খুঁজে পাইনি:",
            "আবহাওয়া দেখতে পারিনি। ইন্টারনেট দেখে আবার চেষ্টা করুন।",
            "পরিষ্কার", "মেঘলা", "কুয়াশা", "গুঁড়ি গুঁড়ি বৃষ্টি", "বৃষ্টি", "বরফ", "বজ্রঝড়"
        ),
        "brx-IN" to p(
            "जवाब", "शून्यजों बागान नागोन।", "बे जवाब लाभो नागोन।",
            "शहरजों बुं। बुं: दिल्लीआव मौसम।", "गैया:",
            "मौसम निखालाबाय नागोन। इन्टारनेट नायग्रा आरो फुन थाबाय।",
            "परिष्कार", "मेघ", "कुवारी", "गुंथि हाबा", "हाबा", "बरफ", "फुं-बज्र"
        ),
        "doi-IN" to p(
            "जवाब", "सिफर नाल भाग नेईं देई।", "एह् सवाल हल नेईं करी।",
            "शैहर दस्सो। आखो: दिल्ली च मौसम।", "नहीं लब्भा:",
            "मौसम नेईं दिक्खी। इंटरनेट दिक्खो ते फिर कोशिश करो।",
            "साफ", "बदल", "धुंद", "फुहार", "बरसात", "बर्फ", "तूफान"
        ),
        "gu-IN" to p(
            "જવાબ", "શૂન્યથી ભાગી શકતી નથી.", "આ સવાલ ઉકેલી શકી નથી.",
            "શહેર કહો. કહો: દિલ્હીમાં હવામાન.", "મળ્યું નહીં:",
            "હવામાન જોઈ શકી નથી. ઇન્ટરનેટ તપાસો અને ફરી પ્રયત્ન કરો.",
            "સાફ", "વાદળ", "ધુમ્મસ", "ઝરમર", "વરસાદ", "બરફ", "વાવાઝોડું"
        ),
        "kn-IN" to p(
            "ಉತ್ತರ", "ಸೊನ್ನೆಯಿಂದ ಭಾಗಿಸಲು ಆಗುವುದಿಲ್ಲ.", "ಈ ಲೆಕ್ಕ ಬಿಡಿಸಲು ಆಗಲಿಲ್ಲ.",
            "ನಗರ ಹೇಳಿ. ಹೇಳಿ: ದೆಹಲಿಯಲ್ಲಿ ಹವಾಮಾನ.", "ಸಿಗಲಿಲ್ಲ:",
            "ಹವಾಮಾನ ನೋಡಲು ಆಗಲಿಲ್ಲ. ಇಂಟರ್ನೆಟ್ ಪರೀಕ್ಷಿಸಿ ಮತ್ತೆ ಪ್ರಯತ್ನಿಸಿ.",
            "ಸ್ವಚ್ಛ", "ಮೋಡ", "ಮಂಜು", "ತುಂತುರು", "ಮಳೆ", "ಮಂಜುಗಡ್ಡೆ", "ಗುಡುಗು ಸಿಡಿಲು"
        ),
        "ks-IN" to p(
            "جواب", "صفر سٟتھ ونٛڈ نہ کران۔", "یہ سوال حل نہ کران۔",
            "شہر ونیو۔ ونیو: دلی منز موسم۔", "نہ لبنہ:",
            "موسم نہ وچھان۔ انٹرنیٹ وچھیو تہ پتہ کوشش کریو۔",
            "صاف", "ابر", "دود", "پھوار", "بارش", "برف", "طوفان"
        ),
        "kok-IN" to p(
            "जाप", "शून्यान भाग दिवंक शकना.", "हो सवाल सोडोवंक शकलों ना.",
            "शहर सांगात. सांगात: दिल्लीत हवामान.", "मेळूंक ना:",
            "हवामान पळोवंक शकलों ना. इंटरनेट पळयात आनी परत प्रयत्न करात.",
            "स्वच्छ", "ढग", "धुकें", "रिमझिम", "पावस", "बर्फ", "वादळ"
        ),
        "mai-IN" to p(
            "उत्तर", "सुन्न सँ भाग नहिं दऽ सकैत छी।", "ई सवाल हल नहिं कऽ सकलहुँ।",
            "शहर कहू। कहू: दिल्ली में मौसम।", "नहिं भेटल:",
            "मौसम नहिं देखि सकलहुँ। इंटरनेट देखू आ फेर कोशिश करू।",
            "साफ", "बादल", "कुहासा", "फुहार", "बरखा", "बर्फ", "आंधी-तूफान"
        ),
        "ml-IN" to p(
            "ഉത്തരം", "പൂജ്യം കൊണ്ട് ഹരിക്കാൻ കഴിയില്ല.", "ഈ കണക്ക് പരിഹരിക്കാൻ കഴിഞ്ഞില്ല.",
            "നഗരം പറയൂ. പറയൂ: ഡൽഹിയിലെ കാലാവസ്ഥ.", "കണ്ടെത്തിയില്ല:",
            "കാലാവസ്ഥ നോക്കാൻ കഴിഞ്ഞില്ല. ഇന്റർനെറ്റ് പരിശോധിച്ച് വീണ്ടും ശ്രമിക്കുക.",
            "തെളിഞ്ഞ", "മേഘാവൃതം", "മൂടൽമഞ്ഞ്", "ചാറ്റൽമഴ", "മഴ", "മഞ്ഞ്", "ഇടിമിന്നൽ"
        ),
        "mni-IN" to p(
            "উত্তর", "শূন্য দিয়ে ভাগ করবা জাগৈ নং।", "মসি সমাধান করবা ফংদে।",
            "শহর হায়বিয়ু। হায়বিয়ু: দিল্লিদা মৌসম।", "ফংদে:",
            "মৌসম য়াওবা ফংদে। ইন্টারনেট থি থি ফিরি হন্দোক।",
            "মপুং", "মপুং-মরোল", "মোং", "নৌথা-নৌথা নং", "নং", "ইচিন", "থৌ-নংথা"
        ),
        "mr-IN" to p(
            "उत्तर", "शून्याने भाग देऊ शकत नाही.", "हे गणित सोडवता आले नाही.",
            "शहर सांगा. म्हणा: दिल्लीत हवामान.", "सापडले नाही:",
            "हवामान पाहता आले नाही. इंटरनेट तपासा आणि पुन्हा प्रयत्न करा.",
            "स्वच्छ", "ढगाळ", "धुके", "रिमझिम", "पाऊस", "बर्फ", "वादळ"
        ),
        "ne-IN" to p(
            "उत्तर", "शून्यले भाग गर्न सक्दिनँ।", "यो सवाल हल गर्न सकिनँ।",
            "शहर भन्नुहोस्। भन्नुहोस्: दिल्लीमा मौसम।", "भेटिएन:",
            "मौसम हेर्न सकिनँ। इन्टरनेट जाँचेर फेरि प्रयास गर्नुहोस्।",
            "सफा", "बादल", "कुहिरो", "फ्याट्ट", "वर्षा", "हिउँ", "चट्याङसहित आँधी"
        ),
        "or-IN" to p(
            "ଉତ୍ତର", "ଶୂନ୍ୟରେ ଭାଗ କରିପାରିବି ନାହିଁ।", "ଏହି ପ୍ରଶ୍ନ ସମାଧାନ କରିପାରିଲି ନାହିଁ।",
            "ସହର କୁହନ୍ତୁ। କୁହନ୍ତୁ: ଦିଲ୍ଲୀରେ ପାଗ।", "ମିଳିଲା ନାହିଁ:",
            "ପାଗ ଦେଖିପାରିଲି ନାହିଁ। ଇଣ୍ଟରନେଟ୍ ଦେଖି ପୁଣି ଚେଷ୍ଟା କରନ୍ତୁ।",
            "ପରିଷ୍କାର", "ମେଘୁଆ", "କୁହୁଡ଼ି", "ଝିପିଝିପି", "ବର୍ଷା", "ତୁଷାର", "ବଜ୍ରପାତ"
        ),
        "pa-IN" to p(
            "ਜਵਾਬ", "ਸਿਫ਼ਰ ਨਾਲ ਭਾਗ ਨਹੀਂ ਦੇ ਸਕਦੀ।", "ਇਹ ਸਵਾਲ ਹੱਲ ਨਹੀਂ ਕਰ ਸਕੀ।",
            "ਸ਼ਹਿਰ ਦੱਸੋ। ਕਹੋ: ਦਿੱਲੀ ਵਿੱਚ ਮੌਸਮ।", "ਨਹੀਂ ਮਿਲਿਆ:",
            "ਮੌਸਮ ਨਹੀਂ ਦੇਖ ਸਕੀ। ਇੰਟਰਨੈੱਟ ਵੇਖੋ ਅਤੇ ਫਿਰ ਕੋਸ਼ਿਸ਼ ਕਰੋ।",
            "ਸਾਫ਼", "ਬੱਦਲ", "ਧੁੰਦ", "ਫੁਹਾਰ", "ਮੀਂਹ", "ਬਰਫ਼", "ਤੂਫ਼ਾਨ"
        ),
        "sa-IN" to p(
            "उत्तरम्", "शून्येन भागः न शक्यः।", "एतत् गणितं सोद्धुं न शक्नोमि।",
            "नगरं वद। वद: देहल्यां वायुः।", "न प्राप्तम्:",
            "वायुं द्रष्टुं न शक्नोमि। अन्तर्जालं परीक्षस्व पुनश्च प्रयत्नं कुरु।",
            "स्वच्छ", "मेघाच्छन्न", "नीहार", "क्षुद्रवर्षा", "वर्षा", "हिम", "विद्युत्तूफान"
        ),
        "sat-IN" to p(
            "जवाब", "सुन्न सँ बाँट नाहिं सकै।", "ई सवाल हल नाहिं सकै।",
            "शहर बतावा। बतावा: दिल्ली में मौसम।", "नहिं भेटल:",
            "मौसम देखल नाहिं गेल। इंटरनेट देखा आ फेर कोशिश करा।",
            "साफ", "बादल", "कुहासा", "फुहार", "बरखा", "बर्फ", "आंधी-तूफान"
        ),
        "sd-IN" to p(
            "جواب", "ٻڙيءَ سان ونڊ نٿي ڪري سگھان.", "هي سوال حل نٿي ڪري سگھان.",
            "شهر ٻڌايو. چئو: دلي ۾ موسم.", "نه مليو:",
            "موسم نٿي ڏسي سگھان. انٽرنيٽ ڏسو ۽ ٻيهر ڪوشش ڪريو.",
            "صاف", "ڪڪر", "ڌنڌ", "پڻسي", "مينهن", "برف", "طوفان"
        ),
        "ta-IN" to p(
            "பதில்", "பூஜ்ஜியத்தால் வகுக்க முடியாது.", "இந்தக் கணக்கைத் தீர்க்க முடியவில்லை.",
            "நகரத்தைச் சொல்லுங்கள். சொல்லுங்கள்: டெல்லியில் வானிலை.", "கிடைக்கவில்லை:",
            "வானிலையைப் பார்க்க முடியவில்லை. இணையத்தைச் சரிபார்த்து மீண்டும் முயற்சிக்கவும்.",
            "தெளிவாக", "மேகமூட்டம்", "பனிமூட்டம்", "சாரல்", "மழை", "பனி", "இடியுடன் கூடிய புயல்"
        ),
        "te-IN" to p(
            "సమాధానం", "సున్నాతో భాగించలేను.", "ఈ లెక్కను పరిష్కరించలేకపోయాను.",
            "నగరం చెప్పండి. చెప్పండి: ఢిల్లీలో వాతావరణం.", "కనుగొనలేదు:",
            "వాతావరణం చూడలేకపోయాను. ఇంటర్నెట్ తనిఖీ చేసి మళ్లీ ప్రయత్నించండి.",
            "స్పష్టంగా", "మేఘావృతం", "పొగమంచు", "చిరుజల్లు", "వర్షం", "మంచు", "తుఫాను"
        ),
        "ur-IN" to p(
            "جواب", "صفر سے تقسیم نہیں کر سکتی۔", "یہ سوال حل نہیں کر سکی۔",
            "شہر بتائیں۔ کہیں: دہلی میں موسم۔", "نہیں ملا:",
            "موسم نہیں دیکھ سکی۔ انٹرنیٹ دیکھیں اور پھر کوشش کریں۔",
            "صاف", "بادل", "دھند", "پھوار", "بارش", "برف", "طوفان"
        )
    )

    /** The reply language: chosen language if the phone has its voice, else English. */
    fun replyLanguage(c: Context): String {
        val chosen = Prefs.language(c)
        if (chosen.startsWith("en", ignoreCase = true)) return "en-US"
        // The voice engine may still be loading. Keep the language; the engine falls back to English.
        if (!SpeechOut.isReady()) return chosen
        return if (SpeechOut.hasVoice(chosen)) chosen else "en-US"
    }

    fun phrases(lang: String): LocalPhrases = map[lang] ?: english

    fun answer(lang: String, value: String): String = "${phrases(lang).answer}: $value"

    fun divideByZero(lang: String): String = phrases(lang).divideByZero

    fun badSum(lang: String): String = phrases(lang).badSum

    fun weatherCondition(lang: String, code: Int): String {
        if (lang.startsWith("en", ignoreCase = true)) return WeatherCode.describe(code)
        val p = phrases(lang)
        return when (code) {
            0, 1 -> p.clear
            2, 3 -> p.cloudy
            45, 48 -> p.fog
            in 51..57 -> p.drizzle
            in 61..67 -> p.rain
            in 71..77 -> p.snow
            in 80..82 -> p.rain
            in 85..86 -> p.snow
            95, 96, 99 -> p.storm
            else -> p.clear
        }
    }

    fun weather(lang: String, name: String, temp: Int, code: Int, hi: Int?, lo: Int?): String {
        if (lang.startsWith("en", ignoreCase = true)) {
            val base = "In $name it is $temp degrees Celsius and ${WeatherCode.describe(code)}."
            return if (hi != null && lo != null) {
                base + " Today's high is $hi and the low is $lo degrees."
            } else base
        }
        val base = "$name: $temp°C, ${weatherCondition(lang, code)}."
        return if (hi != null && lo != null) "$base ↑$hi°C ↓$lo°C" else base
    }

    /** Languages that have their own phrases, plus English. */
    val coveredLanguages: List<String> get() = (listOf("en-US") + map.keys).sorted()
}
