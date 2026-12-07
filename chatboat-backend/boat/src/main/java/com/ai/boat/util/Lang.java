package com.ai.boat.util;

import java.util.Map;

/**
 * English / Sinhala / Tamil support without any external service:
 * detects the script a user typed in and holds the fixed chatbot sentences in all three languages.
 */
public final class Lang {
    private Lang() {}

    public static final String EN = "en", SI = "si", TA = "ta";

    /** "si" or "ta" when the text contains Sinhala / Tamil letters, otherwise null. */
    public static String detect(String text) {
        if (text == null) return null;
        int si = 0, ta = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 0x0D80 && c <= 0x0DFF) si++;
            else if (c >= 0x0B80 && c <= 0x0BFF) ta++;
        }
        if (si == 0 && ta == 0) return null;
        return si >= ta ? SI : TA;
    }

    public static String normalize(String lang) {
        if (lang == null) return EN;
        String l = lang.trim().toLowerCase();
        return l.startsWith("si") ? SI : l.startsWith("ta") ? TA : EN;
    }

    /**
     * The language of the message itself decides the reply language:
     * Sinhala letters -> Sinhala, Tamil letters -> Tamil, Singlish / Tanglish -> Sinhala / Tamil,
     * any other message with English letters -> English (even if another language is selected in the UI).
     * The UI language is only used when the message has no letters at all (digits, emoji ...).
     */
    public static String resolve(String text, String selected) {
        String d = detect(text);
        if (d == null) d = detectRomanized(text);
        if (d != null) return d;
        if (hasLatinLetters(text)) return EN;
        return normalize(selected);
    }

    private static boolean hasLatinLetters(String text) {
        if (text == null) return false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) return true;
        }
        return false;
    }

    // ---- Singlish / Tanglish: Sinhala or Tamil typed with English letters ----
    // STRONG words never occur in normal English, so one is enough. WEAK words can also be English, so 2 are needed.
    // NOTE: Set.of() throws at start-up if a word appears twice in the same set - never add a duplicate.
    private static final java.util.Set<String> SI_STRONG = java.util.Set.of(
            "oyata", "oyat", "oyt", "oyage", "oyaage", "mage", "kohomada", "kohomd", "kohmd", "kohomda", "kohoma",
            "puluwan", "puluwanda", "puluwmd", "puluwnd", "pluwan", "nae", "naa", "naha", "nethuwa", "nathuwa", "nathnam",
            "nemei", "wenawa", "wenwa", "wenne", "enawa", "enwa", "yanawa", "karanna", "krnna", "krnn", "kiyala", "kiyanna",
            "hariyata", "denna", "dannawada", "thiyenawa", "tiyenawa", "mokakda", "mokkd", "ekata", "ekak", "eka", "eken",
            "ethakota", "ehema", "ithin", "oni", "hadanna", "hdnn", "gnn", "kiwwa", "kiwoth", "balanna", "godak", "tikak",
            "ayubowan", "suba", "istuti", "isthuthi", "wediyemm", "wediyem", "sinhalen", "karala", "wela",
            "ubata", "ube", "ubage", "wenna", "wenn", "kiydi", "kiyddi", "puulwm", "puulwmd", "pulwm", "pulwn", "plwn", "tikk",
            "nene", "nane", "nehe", "pennne", "pennane", "pennanne", "penne", "pennena", "thama", "thawama", "thamai");
    private static final java.util.Set<String> SI_WEAK = java.util.Set.of(
            "mata", "mt", "mama", "oya", "hari", "weda", "wada", "dan", "nisa", "podi", "loku", "mokada", "ne", "ow", "ehm",
            "hodai", "hodata", "lesi", "amaru", "ek", "eki", "wage", "eke");
    private static final java.util.Set<String> TA_STRONG = java.util.Set.of(
            "vanakkam", "vannakam", "epdi", "eppadi", "enna", "illa", "illai", "sollunga", "venum", "venuma", "irukku",
            "irukkuthu", "irukkinga", "irukeenga", "panna", "pannunga", "pannanum", "seiya", "seiyala", "nandri", "theriyuma",
            "theriyum", "mudiyuma", "mudiyala", "aagala", "aaguthu", "unga", "ungal", "ungalukku", "enakku", "ennoda", "vandi",
            "vandila", "paaru", "paarunga", "tamilil", "tamizh", "thamil", "velai", "pudikkala", "pogudhu", "erikiradhu",
            "varudhu", "satham");

    /** "si" / "ta" when the text is Singlish / Tanglish (English letters), otherwise null. */
    public static String detectRomanized(String text) {
        if (text == null) return null;
        int siStrong = 0, siWeak = 0, taStrong = 0;
        for (String w : text.toLowerCase().split("[^a-z]+")) {
            if (w.isEmpty()) continue;
            if (SI_STRONG.contains(w)) siStrong++;
            else if (SI_WEAK.contains(w)) siWeak++;
            if (TA_STRONG.contains(w)) taStrong++;
        }
        boolean si = siStrong >= 1 || siWeak >= 2;
        boolean ta = taStrong >= 1;
        if (si && ta) return taStrong > siStrong + siWeak ? TA : SI;
        return si ? SI : ta ? TA : null;
    }

    /** True for words we know are Singlish / Tanglish - they must never be "spell-corrected" into English words. */
    public static boolean isRomanizedWord(String w) {
        return SI_STRONG.contains(w) || SI_WEAK.contains(w) || TA_STRONG.contains(w);
    }

    private static final Map<String, String[]> MESSAGES = Map.ofEntries(
            Map.entry("yourVehicle", new String[]{"your vehicle", "ඔබේ වාහනය", "உங்கள் வாகனம்"}),
            Map.entry("repairCentres", new String[]{"repair centres", "අලුත්වැඩියා මධ්‍යස්ථාන", "பழுதுபார்ப்பு மையங்கள்"}),
            Map.entry("noMatch", new String[]{"Sorry, I didn't quite get that. 🙏 Here is what I can help with:\n- 🔧 **A vehicle problem** – e.g. \"brakes make a squealing noise\", \"engine won't start\"\n- 🏪 **Vahana services** – finding repair centres, inspections, selling a vehicle, breakdown help\n- ❓ **Using Vahana** – e.g. \"How long until my ad is published?\"\n\nCould you tell me a little more, or ask it in a different way? If the vehicle feels unsafe to drive, stop and contact a roadside assistance provider.", "සමාවෙන්න, මට ඒක හරියටම තේරුණේ නැහැ. 🙏 මට උදව් කරන්න පුළුවන් දේවල්:\n- 🔧 **වාහන ගැටලුවක්** – උදා: \"තිරිංග කෑ ගහනවා\", \"engine එක start වෙන්නේ නෑ\"\n- 🏪 **Vahana සේවා** – අලුත්වැඩියා මධ්‍යස්ථාන හොයාගන්න, පරීක්ෂාවන්, වාහනයක් විකිණීම, breakdown උදව්\n- ❓ **Vahana භාවිතය** – උදා: \"මගේ ad එක publish වෙන්න කොච්චර කල් යනවද?\"\n\nටිකක් වැඩියෙන් කියන්න, නැත්නම් වෙන විදිහකට අහන්න. වාහනය පදවන්න අනාරක්ෂිත බව හැඟේ නම්, නතර කර මාර්ගබද ආධාර සපයන්නෙකුට අමතන්න.", "மன்னிக்கவும், அது எனக்குச் சரியாகப் புரியவில்லை. 🙏 நான் உதவக்கூடியவை:\n- 🔧 **வாகனப் பிரச்சினை** – எ.கா. \"பிரேக்கில் சத்தம் வருகிறது\", \"என்ஜின் ஸ்டார்ட் ஆகவில்லை\"\n- 🏪 **Vahana சேவைகள்** – பழுதுபார்ப்பு மையங்கள், பரிசோதனைகள், வாகனம் விற்பனை, breakdown உதவி\n- ❓ **Vahana பயன்பாடு** – எ.கா. \"என் விளம்பரம் எப்போது வெளியாகும்?\"\n\nஇன்னும் கொஞ்சம் விவரமாகச் சொல்லுங்கள் அல்லது வேறு விதமாகக் கேளுங்கள். வாகனத்தை ஓட்டுவது பாதுகாப்பற்றது என்று தோன்றினால், நிறுத்திவிட்டு சாலையோர உதவி வழங்குநரைத் தொடர்பு கொள்ளுங்கள்."}),
            Map.entry("langAbility", new String[]{"Yes, I can chat in English, Sinhala and Tamil – even Singlish. How can I help you today?", "ඔව්, මට English, සිංහල සහ தமிழ் වලින් කතා කළ හැක. අද ඔබට කෙසේද උපකාර කළ හැක්කේ?", "ஆம், நான் English, சிங்களம், தமிழ் மூன்றிலும் பேச முடியும். இன்று உங்களுக்கு எப்படி உதவலாம்?"}),
            Map.entry("langAbilityOne", new String[]{"Yes, I can chat in %s. How can I help you today?", "ඔව්, මට %s වලින් කතා කළ හැක. අද ඔබට කෙසේද උපකාර කළ හැක්කේ?", "ஆம், என்னால் %s மொழியில் பேச முடியும். இன்று உங்களுக்கு எப்படி உதவலாம்?"}),
            Map.entry("switchedTo", new String[]{"Sure, here it is in English:", "හරි, සිංහලෙන් මෙන්න:", "சரி, தமிழில் இதோ:"}),
            Map.entry("switchNone", new String[]{"Sure, I'll reply in English from now on. How can I help you today?", "හරි, මම දැන් සිට සිංහලෙන් පිළිතුරු දෙන්නම්. අද ඔබට කෙසේද උපකාර කළ හැක්කේ?", "சரி, இனி நான் தமிழில் பதிலளிக்கிறேன். இன்று உங்களுக்கு எப்படி உதவலாம்?"}),
            Map.entry("thanks", new String[]{"You're welcome! If anything else comes up with your vehicle, just ask.", "ඔබට ස්තුතියි! වාහනය ගැන තවත් ප්‍රශ්නයක් ඇත්නම් ඕනෑම වෙලාවක අහන්න.", "நன்றி! உங்கள் வாகனம் பற்றி வேறு ஏதாவது கேள்வி இருந்தால் தயங்காமல் கேளுங்கள்."}),
            Map.entry("bye", new String[]{"Goodbye! Drive safe.", "ආයුබෝවන්! ආරක්ෂිතව පදින්න.", "பிறகு சந்திப்போம்! பாதுகாப்பாக ஓட்டுங்கள்."}),
            Map.entry("ack", new String[]{"Alright! Tell me what is happening with your vehicle, or ask me anything about Vahana.", "හරි! ඔබේ වාහනයට වෙන්නේ මොකක්ද කියලා කියන්න, නැත්නම් Vahana ගැන ඕනෑම දෙයක් අහන්න.", "சரி! உங்கள் வாகனத்தில் என்ன நடக்கிறது என்று சொல்லுங்கள், அல்லது Vahana பற்றி எதையும் கேளுங்கள்."}),
            Map.entry("whoAmI", new String[]{"I'm the Vahana Assistant. I can help you work out vehicle problems (noises, warning lights, leaks, smells), explain car care, and guide you around Vahana: finding repair centres, inspections, selling a vehicle and breakdown help.", "මම Vahana Assistant. වාහන ගැටලු (ශබ්ද, අනතුරු ඇඟවීමේ ලයිට්, කාන්දු, ගඳ) තේරුම් ගන්න, car care ගැන කියන්න, Vahana එකේ අලුත්වැඩියා මධ්‍යස්ථාන හොයාගන්න, පරීක්ෂාවන්, වාහනයක් විකිණීම සහ breakdown උදව් ගැන මඟ පෙන්වන්න මට පුළුවන්.", "நான் Vahana உதவியாளர். வாகனப் பிரச்சினைகளை (சத்தம், எச்சரிக்கை விளக்கு, கசிவு, வாசனை) புரிந்துகொள்ள, car care விளக்க, Vahana-வில் பழுதுபார்ப்பு மையங்கள், பரிசோதனைகள், வாகனம் விற்பனை, breakdown உதவி ஆகியவற்றில் வழிகாட்ட என்னால் முடியும்."}),
            Map.entry("also", new String[]{"It could also be: ", "මෙයද විය හැක: ", "இதுவாகவும் இருக்கலாம்: "}),
            Map.entry("causes", new String[]{"Possible causes:", "විය හැකි හේතු:", "சாத்தியமான காரணங்கள்:"}),
            Map.entry("doNow", new String[]{"What you can do now:", "ඔබට දැන් කළ හැක්කේ:", "நீங்கள் இப்போது செய்யக்கூடியவை:"}),
            Map.entry("cost", new String[]{"Typical cost in Sri Lanka: LKR %s – %s (a guide only – prices vary by vehicle, parts and workshop).", "ශ්‍රී ලංකාවේ සාමාන්‍ය පිරිවැය: රු. %s – %s (මෙය මඟ පෙන්වීමක් පමණි – වාහනය, කොටස් සහ වැඩපළ අනුව මිල වෙනස් වේ).", "இலங்கையில் வழக்கமான செலவு: ரூ. %s – %s (இது வழிகாட்டுதல் மட்டுமே – வாகனம், பாகங்கள், பணிமனையைப் பொறுத்து விலை மாறும்)."}),
            Map.entry("safety", new String[]{"**Safety note:** this kind of problem can affect safety. Avoid driving until it has been checked, or use a recovery service.", "**ආරක්ෂක සටහන:** මෙවැනි ගැටලු ආරක්ෂාවට බලපෑ හැක. පරීක්ෂා කරන තෙක් වාහනය පැදවීමෙන් වළකින්න, නැතහොත් ගලවා ගැනීමේ සේවාවක් භාවිතා කරන්න.", "**பாதுகாப்புக் குறிப்பு:** இந்த வகை பிரச்சினை பாதுகாப்பைப் பாதிக்கலாம். பரிசோதிக்கும் வரை வாகனத்தை ஓட்டுவதைத் தவிர்க்கவும் அல்லது மீட்பு சேவையைப் பயன்படுத்தவும்."}),
            Map.entry("next", new String[]{"**Next step:** have it checked by one of the verified %s listed below.", "**ඊළඟ පියවර:** පහත ලැයිස්තුගත සත්‍යාපිත %s වලින් එකක් මගින් පරීක්ෂා කර ගන්න.", "**அடுத்த படி:** கீழே பட்டியலிடப்பட்டுள்ள சரிபார்க்கப்பட்ட %s இல் ஒன்றில் பரிசோதித்துக் கொள்ளுங்கள்."}),
            Map.entry("hello", new String[]{"Hello! I'm your Vahana Assistant. How can I help you with %s today?", "හෙලෝ! මම ඔබේ Vahana සහායක. අද %s සම්බන්ධයෙන් මට උදව් කළ හැක්කේ කෙසේද?", "வணக்கம்! நான் உங்கள் Vahana உதவியாளர். இன்று %s தொடர்பாக நான் எப்படி உதவலாம்?"}),
            Map.entry("faqEnglishOnly", new String[]{"(This answer is available in English only for now.)", "(මෙම පිළිතුර දැනට ඇත්තේ English භාෂාවෙන් පමණි.)", "(இந்த பதில் இப்போது ஆங்கிலத்தில் மட்டுமே உள்ளது.)"}),
            Map.entry("hereIs", new String[]{"Here is what could be behind this on %s. Treat it as a starting point, not a diagnosis.", "%s සම්බන්ධයෙන් මෙයට හේතු විය හැක්කේ මේවා ය. මෙය ආරම්භක මඟ පෙන්වීමක් පමණි, රෝග විනිශ්චයක් නොවේ.", "%s தொடர்பாக இதற்குப் பின்னால் இருக்கக்கூடியவை இவை. இதை ஒரு தொடக்க வழிகாட்டுதலாக மட்டும் எடுத்துக்கொள்ளுங்கள், உறுதியான நோய் கண்டறிதல் அல்ல."})
    );

    /** Language names as written in each reply language: [reply language][asked language], order EN, SI, TA. */
    private static final String[][] LANG_NAMES = {
            {"English", "Sinhala", "Tamil"},
            {"English", "සිංහල", "தமிழ்"},
            {"ஆங்கில", "சிங்கள", "தமிழ்"}};

    /** "Can you speak Sinhala?" -> a reply that talks about that one language only (asked = EN / SI / TA). */
    public static String langAbility(String lang, String asked) {
        String l = normalize(lang);
        int row = l.equals(SI) ? 1 : l.equals(TA) ? 2 : 0;
        int col = asked.equals(SI) ? 1 : asked.equals(TA) ? 2 : 0;
        return t(l, "langAbilityOne", LANG_NAMES[row][col]);
    }

    public static String t(String lang, String key, Object... args) {
        String[] m = MESSAGES.get(key);
        if (m == null) return key;
        String l = normalize(lang);
        String s = m[l.equals(SI) ? 1 : l.equals(TA) ? 2 : 0];
        return args.length == 0 ? s : String.format(s, args);
    }
}