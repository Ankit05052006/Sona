import json, collections, pathlib, random
random.seed(42)

L2 = {
 "en-US": ["What is the capital of France?", "Who wrote Hamlet?", "What is 15 + 27?", "How do I bake a cake?", "What is a black hole?", "Tell me a joke", "What time is it?", "Should I take an umbrella today?", "Best phone under 30000 rupees", "Latest news headlines", "Translate hello to Spanish", "How many days are in a leap year?", "Who is the prime minister of India?", "What is the weather in Delhi?", "Latest cricket score", "How are you?", "Thank you so much", "Open camera", "Set an alarm for 7:30", "What can you do?"],
 "hi-IN": ["फ्रांस की राजधानी क्या है?", "हमलेट किसने लिखा?", "15 और 27 का जोड़ कितना है?", "केक कैसे बनाऊँ?", "ब्लैक होल क्या है?", "एक चुटकुला सुनाओ", "अभी समय क्या है?", "आज छाता लेना चाहिए?", "30000 रुपये से कम में सबसे अच्छा फ़ोन", "मेरा नाम रमेश है"],
 "bn-IN": ["ফ্রান্সের রাজধানী কী?", "হ্যামলেট কে লিখেছেন?", "১৫ + ২৭ কত?", "কেক কীভাবে বানাব?", "ব্ল্যাক হোল কী?", "একটা কৌতুক শোনাও", "এখন সময় কত?", "আজ ছাতা নেওয়া উচিত?", "আমার নাম রাহুল"],
 "ta-IN": ["பிரான்சின் தலைநகரம் எது?", "ஹாம்லெட்டை எழுதியவர் யார்?", "15 + 27 எவ்வளவு?", "கேக் எப்படி செய்வது?", "கருந்துளை என்றால் என்ன?", "ஒரு நகைச்சுவை சொல்லுங்கள்", "இப்போது மணி என்ன?", "என் பெயர் இராமன்"],
 "te-IN": ["ఫ్రాన్స్ రాజధాని ఏది?", "హ్యామ్లెట్ ఎవరు రాశారు?", "15 + 27 ఎంత?", "కేక్ ఎలా తయారు చేస్తారు?", "బ్లాక్ హోల్ అంటే ఏమిటి?", "ఒక జోక్ చెప్పండి", "ఇప్పుడు సమయం ఎంత?", "నా పేరు రమణ్"],
 "mr-IN": ["फ्रान्सची राजधानी काय आहे?", "हॅमलेट कोणी लिहिले?", "१५ + २७ किती?", "केक कसा बनवायचा?", "ब्लॅक होल म्हणजे काय?", "एक विनोद सांग", "आता वेळ किती वाजले?", "माझे नाव रमेश आहे"],
 "gu-IN": ["ફ્રાન્સની રાજધાની શું છે?", "હેમ્લેટ કોણે લખ્યું?", "૧૫ + ૨૭ કેટલા?", "કેક કેવી રીતે બનાવવી?", "બ્લેક હોલ શું છે?", "એક મજાક કહો", "અત્યારે સમય શું છે?", "મારું નામ રામ છે"],
 "kn-IN": ["ಫ್ರಾನ್ಸ್‌ನ ರಾಜಧಾನಿ ಯಾವುದು?", "ಹ್ಯಾಮ್ಲೆಟ್ ಬರೆದವರು ಯಾರು?", "15 + 27 ಎಷ್ಟು?", "ಕೇಕ್ ಹೇಗೆ ಮಾಡುವುದು?", "ಬ್ಲಾಕ್ ಹೋಲ್ ಎಂದರೇನು?", "ಒಂದು ಹಾಸ್ಯ ಹೇಳಿ", "ಈಗ ಸಮಯ ಎಷ್ಟು?", "ನನ್ನ ಹೆಸರು ರಾಮ"],
 "ml-IN": ["ഫ്രാൻസിന്റെ തലസ്ഥാനം ഏതാണ്?", "ഹാംലെറ്റ് എഴുതിയത് ആരാണ്?", "15 + 27 എത്ര?", "കേക്ക് എങ്ങനെ ഉണ്ടാക്കാം?", "ബ്ലാക്ക് ഹോൾ എന്താണ്?", "ഒരു തമാശ പറയൂ", "ഇപ്പോൾ സമയം എത്ര?", "എന്റെ പേര് രമേശ്"],
 "pa-IN": ["ਫਰਾਂਸ ਦੀ ਰਾਜਧਾਨੀ ਕੀ ਹੈ?", "ਹੈਮਲੈਟ ਕਿਸਨੇ ਲਿਖਿਆ?", "15 + 27 ਕਿੰਨਾ?", "ਕੇਕ ਕਿਵੇਂ ਬਣਾਈਏ?", "ਬਲੈਕ ਹੋਲ ਕੀ ਹੈ?", "ਇੱਕ ਮਜ਼ਾਕ ਸੁਣਾਓ", "ਹੁਣ ਸਮਾਂ ਕਿੰਨਾ ਹੈ?", "ਮੇਰਾ ਨਾਮ ਰਾਮ ਹੈ"],
 "or-IN": ["ଫ୍ରାନ୍ସର ରାଜଧାନୀ କ’ଣ?", "ହ୍ୟାମଲେଟ୍ କିଏ ଲେଖିଛନ୍ତି?", "15 + 27 କେତେ?", "କେକ୍ କିପରି ବନାଇବା?", "ବ୍ଲାକ୍ ହୋଲ୍ କ’ଣ?", "ଗୋଟିଏ ମଜା କୁହ", "ବର୍ତ୍ତମାନ ସମୟ କେତେ?", "ମୋ ନାମ ରହ୍ତ"],
 "as-IN": ["ফ্ৰান্সৰ ৰাজধানী কি?", "হেমলেট কোনে লিখিছে?", "১৫ + ২৭ কিমান?", "কেক কেনেকৈ বনাব?", "ব্লেক হোল কি?", "এটা ধেমালি কোৱা", "এতিয়া সময় কিমান?", "মোৰ নাম ৰহিত"],
 "ur-IN": ["فرانس کا دارالحکومت کیا ہے؟", "ہیملیٹ کس نے لکھا؟", "15 + 27 کتنا ہے؟", "کیک کیسے بنائیں؟", "بلیک ہول کیا ہے؟", "ایک مذاق سناؤ", "اب وقت کیا ہے؟", "میرا نام حسن ہے"],
 "sa-IN": ["फ्रांसस्य राजधानी का?", "हैम्लेटं केन लिखितम्?", "१५ + २७ कः?", "केयकं कथं निर्मापयामि?", "कृष्णविवरं किम्?", "हास्यं वद", "इदानीं समयः कः?", "मम नाम रामः"],
 "ne-IN": ["फ्रान्सको राजधानी के हो?", "ह्याम्लेट कसले लेख्यो?", "१५ + २७ कति हुन्छ?", "केक कसरी बनाउने?", "ब्ल्याक होल के हो?", "एउटा ठट्टा भन", "अहिले समय कति?", "मेरो नाम राम हो"],
 "ks-IN": ["فرانسٗ ہُنٛز دارالخلافت چھُہ کیاہ؟", "ہیملیٹ کوٚسہٕ لؠکھ؟", "15 + 27 کتہٕ؟", "کیٚک کٔسہٕ بناوہ؟", "بلیک ہول کیاہ چھُہ؟", "اکھ ڈڈ سناوہہ", "حٲضہ وَقٕت کیاہ چھُہ؟", "مہے ناو حسن چھُہ"],
 "kok-IN": ["फ्रान्साची राजधानी कसली?", "हॅमलेट कोणें बरोयलें?", "15 + 27 कितले?", "केक कसो काढचो?", "ब्लॅक होल म्हणल्यार कितें?", "एक विनोद सांग", "आतां वेळ कितलो?", "माझें नांव राम"],
 "mai-IN": ["फ्रान्सक राजधानी की अछी?", "हैमलेट के लिखलक?", "१५ + २७ कतेक?", "केक कोना बनाबै?", "ब्लैक होल की छैक?", "एक ठिठोली सुनाऊ", "ऐखन समय कतेक?", "हमर नाम राम अछि"],
 "mni-IN": ["ꯐ꯭ꯔꯥꯟꯁꯤ ꯔꯥꯖꯙꯥꯅꯤ ꯀꯗꯥꯏꯅꯣ?", "ꯍꯦꯃ꯭ꯂꯦꯠ ꯀꯅꯥ ꯏꯕꯝꯝꯤ?", "15 + 27 ꯀꯦꯕꯕ꯭?", "ꯀꯦꯛ ꯀꯦꯟꯅ ꯁꯦꯝꯕꯒꯅꯤ?", "ꯕ꯭ꯂꯦꯛ ꯍꯣꯜ ꯑꯗꯨ ꯀꯔꯤ?", "ꯅꯣꯛꯁꯤꯟꯕ ꯑꯃꯥ ꯍꯥꯏꯌꯦ", "ꯍꯧꯖꯤꯛ ꯃꯇꯝ ꯀꯕ꯭?", "ꯑꯔꯣꯏꯕ ꯃꯤꯡ ꯂꯦꯟꯃꯤꯟ"],
 "brx-IN": ["France ni rajdhani ma?", "Hamlet auni sombo?", "15 + 27 ma?", "Cake ma jaba?", "Black hole ma?", "Ekta gamja buidi ho", "Daboi som ma?", "Ma nang Ram"],
 "doi-IN": ["फ्रांस दी राजधानी की ऐ?", "हैमलेट किसनें लिखिया?", "15 + 27 किन्ना?", "केक किमें बनाइએ?", "ब्लैक होल की ऐ?", "इक मजाक स्णाउ", "Filhaal समा किन्ना?", "मेरा नां रामा ऐ"],
 "sat-IN": ["ᱯᱷᱨᱟᱱᱥ ᱨᱮᱭᱟᱜ ᱨᱟᱡᱲᱟᱱᱤ ᱪᱮᱫ?", "ᱦᱟᱢᱞᱮᱴ ᱚᱞ ᱟᱠᱟᱫᱟᱭ?", "15 + 27 ᱪᱮᱫ?", "ᱠᱮᱠ ᱪᱮᱫ ᱞᱮᱠᱟ ᱵᱮᱱᱟᱣᱟ?", "ᱵᱞᱟᱠ ᱦᱳᱞ ᱪᱮᱫ?", "ᱢᱤᱫ ᱨᱟᱱᱰᱤ ᱞᱟᱹᱭ ᱢᱮ", "ᱱᱤᱛᱚᱜ ᱚᱠᱛᱚ ᱪᱮᱫ?", "ᱤᱧᱟᱜ ᱧᱩᱛᱩᱢ ᱨᱟᱢ"],
 "sd-IN": ["فرانس جي راڄڌاني ڇا آهي؟", "هيمليٽ ڪن لکيو؟", "15 + 27 ڪيترو؟", "ڪيڪ ڪيئن ٺاهجي؟", "بليڪ هول ڇا آهي؟", "هڪ ٺٺول ٻڌاءِ", "هاڻي وقت ڇا آهي؟", "منهنجو نالو حسن آهي"],
}
TYPE_CYCLE = ["fact","fact","calculation","how-to","definition","small-talk","command","fact","advice","small-talk"]
rows=[]
for code, qs in L2.items():
    for i,q in enumerate(qs):
        rows.append({"question": q, "type": TYPE_CYCLE[i % len(TYPE_CYCLE)], "lang": code})
# English varied templates for remaining slots
eng_templates = [
 ("fact","What is the capital of {c}?"),("fact","Who wrote {w}?"),("calculation","What is {a} plus {b}?"),
 ("how-to","How do I {h}?"),("definition","What is {d}?"),("command","Open {a2}"),("small-talk","How are you feeling today?"),
 ("current-event","What is the weather in {c}?"),("recommendation","Best {r} under {p} rupees"),
]
cities=["Japan","Australia","Canada","Italy","Spain","Brazil","Egypt","Germany","Norway","Kenya"]
writers=["The Great Gatsby","Pride and Prejudice","Hamlet","The Odyssey","Moby Dick"]
howtos=["ride a bicycle","bake bread","change a tyre","plant tomatoes","fix a tap"]
defs=["photosynthesis","gravity","an earthquake","the water cycle","a black hole"]
apps=["camera","WhatsApp","YouTube","calculator"]
recs=[("phone",30000),("headphones",5000),("laptop",60000),("camera",25000)]
i=0
while len(rows) < 300:
    t,tmpl = eng_templates[i % len(eng_templates)]
    q = tmpl.format(c=random.choice(cities), w=random.choice(writers), a=random.randint(2,99), b=random.randint(2,99), h=random.choice(howtos), d=random.choice(defs), a2=random.choice(apps), r=random.choice(recs)[0], p=random.choice(recs)[1])
    rows.append({"question": q, "type": t, "lang": "en-US"})
    i+=1
rows=rows[:300]
out=pathlib.Path(__file__).with_name("questions.jsonl")
out.write_text("\n".join(json.dumps(r, ensure_ascii=False) for r in rows)+"\n", encoding="utf-8")
print(len(rows)); print(collections.Counter(r["lang"] for r in rows)); print(collections.Counter(r["type"] for r in rows))
