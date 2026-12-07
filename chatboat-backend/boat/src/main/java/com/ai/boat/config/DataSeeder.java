package com.ai.boat.config;

import com.ai.boat.entity.MaintenanceGuide;
import com.ai.boat.entity.ServiceCategory;
import com.ai.boat.entity.Urgency;
import com.ai.boat.repository.MaintenanceGuideRepository;
import com.ai.boat.repository.ServiceCategoryRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Knowledge base in English, Sinhala and Tamil. Runs on every start and updates by slug, so existing rows
 * get the translations and new guides can simply be added here (or directly in the tables).
 */
@Configuration
public class DataSeeder {

    @Bean
    CommandLineRunner seed(MaintenanceGuideRepository guides, ServiceCategoryRepository categories) {
        return args -> {
            cat(categories, "repair-centre", "Repair centres", "අලුත්වැඩියා මධ්‍යස්ථාන", "பழுதுபார்ப்பு மையங்கள்");
            cat(categories, "tyre-centre", "Tyre centres", "ටයර් මධ්‍යස්ථාන", "டயர் மையங்கள்");
            cat(categories, "recovery", "Recovery services", "ගලවා ගැනීමේ සේවා", "மீட்பு சேவைகள்");
            cat(categories, "electrical", "Auto electricians", "වාහන විදුලි කාර්මිකයන්", "வாகன மின்சார நிபுணர்கள்");
            cat(categories, "ac-service", "AC repair centres", "වායු සමීකරණ අලුත්වැඩියා මධ්‍යස්ථාන", "ஏசி பழுதுபார்ப்பு மையங்கள்");
            cat(categories, "battery-shop", "Battery shops", "බැටරි වෙළඳසැල්", "பேட்டரி கடைகள்");

            up(guides, "engine-noise", "MEDIUM", 3500, 45000, "repair-centre",
                    "engine noise, knocking sound from engine, ticking sound, squealing noise, engine eken sound ekak enawa, engine eke saddayak, engine sound wadi, engine la satham varudhu, එන්ජිමෙන් සද්දයක් එනවා, එන්ජින් එකේ සද්දය, එන්ජිමෙන් ගැහෙනවා, එන්ජිමෙන් අමුතු ශබ්දයක්, எஞ்சினில் சத்தம், எஞ்சின் சத்தம் வருது, எஞ்சினிலிருந்து தட்டுற சத்தம், எஞ்சினில் வித்தியாசமான சத்தம்",
                    new String[]{"Strange engine noise", "Unusual knocking, ticking or squealing from the engine usually points to wear or low oil.", "- Low engine oil level\n- Worn drive belt\n- Worn engine bearings or tappets", "- Check the oil level and top up if low\n- Avoid hard driving until it is inspected\n- Book an inspection at a repair centre"},
                    new String[]{"එන්ජිමෙන් අමුතු ශබ්දයක්", "එන්ජිමෙන් ගැසීමක්, ටික් ටික් හඬක් හෝ කෑගැසීමක් ඇසෙන්නේ සාමාන්‍යයෙන් ගෙවීමක් හෝ ඔයිල් අඩු වීමක් නිසාය.", "- එන්ජින් ඔයිල් මට්ටම අඩුවීම\n- ඩ්‍රයිව් බෙල්ට් ගෙවී යාම\n- එන්ජින් බෙයාරින් හෝ ටැපට් ගෙවී යාම", "- ඔයිල් මට්ටම පරීක්ෂා කර අඩු නම් පුරවන්න\n- පරීක්ෂා කරන තෙක් බර ලෙස පැදවීමෙන් වළකින්න\n- අලුත්වැඩියා මධ්‍යස්ථානයක පරීක්ෂාවක් වෙන් කරගන්න"},
                    new String[]{"எஞ்சினில் வித்தியாசமான சத்தம்", "எஞ்சினிலிருந்து தட்டுதல், டிக் டிக் அல்லது கிரீச் சத்தம் வருவது பொதுவாக தேய்மானம் அல்லது எண்ணெய் குறைவைக் குறிக்கும்.", "- எஞ்சின் எண்ணெய் அளவு குறைவு\n- டிரைவ் பெல்ட் தேய்மானம்\n- எஞ்சின் பேரிங் அல்லது டேப்பெட் தேய்மானம்", "- எண்ணெய் அளவைச் சரிபார்த்து குறைவாக இருந்தால் நிரப்பவும்\n- பரிசோதிக்கும் வரை வேகமாக ஓட்டுவதைத் தவிர்க்கவும்\n- பழுதுபார்ப்பு மையத்தில் பரிசோதனைக்கு முன்பதிவு செய்யவும்"});
            up(guides, "brake-problems", "HIGH", 6000, 40000, "recovery",
                    "brake problem, brakes not working, brake squeal, grinding when braking, soft brake pedal, brake eka weda nae, brake eka hari ne, brake danna kota sound ekak, brake velai seiyala, brake pudikkala, තිරිංග වැඩ නැහැ, තිරිංග එක හරි නැහැ, තිරිංග දාද්දි සද්දයක් එනවා, තිරිංග පෙඩල් එක මෘදුයි, තිරිංග දුර්වලයි, பிரேக் வேலை செய்யல, பிரேக் பிடிக்கல, பிரேக் போடும்போது சத்தம், பிரேக் பெடல் மென்மையா இருக்கு, பிரேக் பலவீனமாக உள்ளது",
                    new String[]{"Brake problems", "Weak, noisy or soft brakes are a safety risk and need attention quickly.", "- Worn brake pads\n- Low brake fluid or a leak\n- Worn discs or air in the brake lines", "- Do not drive if the pedal feels soft or goes to the floor\n- Check the brake fluid level\n- Have the pads and discs inspected immediately"},
                    new String[]{"තිරිංග ගැටලු", "දුර්වල, ශබ්ද නඟන හෝ මෘදු තිරිංග ආරක්ෂාවට අවදානමක් වන අතර ඉක්මනින් අවධානය යොමු කළ යුතුය.", "- තිරිංග පැඩ් ගෙවී යාම\n- තිරිංග තෙල් අඩුවීම හෝ කාන්දුවක්\n- තිරිංග තැටි ගෙවී යාම හෝ තිරිංග රේඛාවල වාතය", "- පෙඩලය මෘදු නම් හෝ පහළටම යන්නේ නම් පැදවීමෙන් වළකින්න\n- තිරිංග තෙල් මට්ටම පරීක්ෂා කරන්න\n- පැඩ් සහ තැටි වහාම පරීක්ෂා කරවා ගන්න"},
                    new String[]{"பிரேக் பிரச்சினைகள்", "பலவீனமான, சத்தமிடும் அல்லது மென்மையான பிரேக் பாதுகாப்புக்கு ஆபத்தானது, உடனே கவனிக்க வேண்டும்.", "- பிரேக் பேட் தேய்மானம்\n- பிரேக் ஆயில் குறைவு அல்லது கசிவு\n- பிரேக் டிஸ்க் தேய்மானம் அல்லது பிரேக் லைனில் காற்று", "- பெடல் மென்மையாக இருந்தாலோ தரை வரை சென்றாலோ ஓட்ட வேண்டாம்\n- பிரேக் ஆயில் அளவைச் சரிபார்க்கவும்\n- பேட்கள் மற்றும் டிஸ்க்குகளை உடனே பரிசோதிக்கவும்"});
            up(guides, "battery-problems", "MEDIUM", 12000, 38000, "battery-shop",
                    "car will not start, wont start, battery dead, clicking sound when starting, dim lights, start wenne nae, battery eka dead, engine start wenne nae, start aagala, පණ ගන්නේ නැහැ, ස්ටාට් වෙන්නේ නැහැ, බැටරිය ඩෙඩ්, ලයිට් අඳුරුයි, වාහනය පණ ගන්නේ නැහැ, ஸ்டார்ட் ஆகல, பேட்டரி டெட், விளக்கு மங்குது, வண்டி ஸ்டார்ட் ஆகுறதில்ல, வாகனம் ஸ்டார்ட் ஆகவில்லை",
                    new String[]{"Battery or starting problems", "A car that will not start or has dim lights usually has a weak battery or charging fault.", "- Old or discharged battery\n- Loose or corroded terminals\n- Faulty alternator or starter", "- Check that the battery terminals are tight and clean\n- Try a jump start\n- Have the battery and alternator tested"},
                    new String[]{"බැටරි හෝ පණගැන්වීමේ ගැටලු", "වාහනය පණ නොගැන්වීම හෝ ලයිට් අඳුරු වීම සාමාන්‍යයෙන් දුර්වල බැටරියක් හෝ චාජිං දෝෂයක් නිසාය.", "- පරණ හෝ විසර්ජනය වූ බැටරියක්\n- ටර්මිනල් බුරුල් වීම හෝ මලකඩ ඇතිවීම\n- ඇල්ටර්නේටර් හෝ ස්ටාටර් දෝෂයක්", "- බැටරි ටර්මිනල් තද සහ පිරිසිදු දැයි පරීක්ෂා කරන්න\n- ජම්ප් ස්ටාට් එකක් උත්සාහ කරන්න\n- බැටරිය සහ ඇල්ටර්නේටරය පරීක්ෂා කරවා ගන්න"},
                    new String[]{"பேட்டரி அல்லது ஸ்டார்ட் ஆகாத பிரச்சினை", "வாகனம் ஸ்டார்ட் ஆகாமல் இருப்பது அல்லது விளக்குகள் மங்குவது பொதுவாக பலவீனமான பேட்டரி அல்லது சார்ஜிங் கோளாறால் ஏற்படும்.", "- பழைய அல்லது சார்ஜ் தீர்ந்த பேட்டரி\n- டெர்மினல்கள் தளர்வு அல்லது துரு\n- ஆல்டர்னேட்டர் அல்லது ஸ்டார்ட்டர் கோளாறு", "- பேட்டரி டெர்மினல்கள் இறுக்கமாகவும் சுத்தமாகவும் உள்ளனவா எனப் பாருங்கள்\n- ஜம்ப் ஸ்டார்ட் முயற்சி செய்யுங்கள்\n- பேட்டரி மற்றும் ஆல்டர்னேட்டரைப் பரிசோதிக்கவும்"});
            up(guides, "engine-overheating", "HIGH", 4000, 60000, "recovery",
                    "engine overheating, temperature gauge high, steam from bonnet, coolant smell, engine eka hot wenawa, engine eka usna wadi, bonnet eken dum enawa, engine soodaaguthu, overheat aaguthu, එන්ජිම රත් වෙනවා, එන්ජින් එක හොට් වෙනවා, බොනට් එකෙන් දුම් එනවා, උෂ්ණත්ව ආමානය ඉහළයි, எஞ்சின் சூடாகுது, பானட்டிலிருந்து புகை வருது, வெப்பநிலை காட்டி உயர்வு, எஞ்சின் சூடாகிறது",
                    new String[]{"Engine overheating", "A hot engine, steam or a high temperature gauge means the cooling system has a problem.", "- Low coolant\n- Faulty thermostat or water pump\n- Radiator leak or blocked radiator", "- Stop safely and switch the engine off\n- Let it cool fully before opening the radiator cap\n- Do not continue driving, call a recovery service"},
                    new String[]{"එන්ජිම අධික ලෙස රත් වීම", "රත් වූ එන්ජිමක්, වාෂ්ප හෝ ඉහළ උෂ්ණත්ව ආමානයක් යනු සිසිලන පද්ධතියේ ගැටලුවකි.", "- සිසිලන දියර අඩුවීම\n- තර්මොස්ටැට් හෝ වතුර පොම්පය දෝෂ සහිත වීම\n- රේඩියේටර් කාන්දුව හෝ අවහිර වීම", "- ආරක්ෂිතව නවතා එන්ජිම ක්‍රියා විරහිත කරන්න\n- රේඩියේටර් පියන විවෘත කිරීමට පෙර එය සම්පූර්ණයෙන් සිසිල් වීමට ඉඩ දෙන්න\n- ධාවනය දිගටම නොකර ගලවා ගැනීමේ සේවාවකට අමතන්න"},
                    new String[]{"எஞ்சின் அதிக வெப்பமடைதல்", "சூடான எஞ்சின், நீராவி அல்லது அதிக வெப்பநிலை காட்டி குளிரூட்டும் அமைப்பில் பிரச்சினை இருப்பதைக் குறிக்கும்.", "- கூலன்ட் குறைவு\n- தெர்மோஸ்டாட் அல்லது வாட்டர் பம்ப் கோளாறு\n- ரேடியேட்டர் கசிவு அல்லது அடைப்பு", "- பாதுகாப்பாக நிறுத்தி எஞ்சினை அணைக்கவும்\n- ரேடியேட்டர் மூடியைத் திறக்கும் முன் முழுமையாக குளிர விடவும்\n- தொடர்ந்து ஓட்ட வேண்டாம், மீட்பு சேவையை அழைக்கவும்"});
            up(guides, "tyre-puncture", "LOW", 800, 25000, "tyre-centre",
                    "tyre puncture, flat tyre, tyre losing air, tire pressure low, tyre eke air yanawa, tyre eka puncture, tyre eka pancher, tyre la air pogudhu, ටයරේ වාතය යනවා, ටයර් එක පන්චර්, ටයර් එක පැතලියි, ටයර් පීඩනය අඩුයි, ටයරයේ වාතය අඩු වෙනවා, டயரில் காற்று போகுது, டயர் பஞ்சர், டயர் தட்டையா இருக்கு, டயரில் காற்று குறைகிறது",
                    new String[]{"Tyre puncture or air loss", "A tyre that keeps losing air usually has a puncture, a bad valve or a damaged rim.", "- Nail or sharp object in the tyre\n- Faulty valve stem\n- Damaged rim or worn tyre", "- Check the tyre pressure and look for a nail\n- Fit the spare tyre if it is flat\n- Visit a tyre centre to repair or replace it"},
                    new String[]{"ටයර් පන්චර් හෝ වාතය අඩුවීම", "නිතර වාතය අඩුවන ටයරයක ඇත්තේ සාමාන්‍යයෙන් පන්චරයක්, දෝෂ සහිත වෝල්වයක් හෝ හානි වූ රිම් එකකි.", "- ටයරයේ ඇණයක් හෝ තියුණු වස්තුවක්\n- වෝල්ව් ස්ටෙම් දෝෂ සහිත වීම\n- රිම් එක හානි වීම හෝ ටයරය ගෙවී යාම", "- ටයර් පීඩනය පරීක්ෂා කර ඇණයක් තිබේදැයි බලන්න\n- ටයරය පැතලි නම් අමතර ටයරය සවි කරන්න\n- ටයර් මධ්‍යස්ථානයකින් අලුත්වැඩියා කරවා ගන්න හෝ මාරු කරන්න"},
                    new String[]{"டயர் பஞ்சர் அல்லது காற்று குறைதல்", "தொடர்ந்து காற்று இழக்கும் டயரில் பொதுவாக பஞ்சர், பழுதான வால்வு அல்லது சேதமடைந்த ரிம் இருக்கும்.", "- டயரில் ஆணி அல்லது கூரான பொருள்\n- வால்வு ஸ்டெம் கோளாறு\n- ரிம் சேதம் அல்லது தேய்ந்த டயர்", "- டயர் அழுத்தத்தைச் சரிபார்த்து ஆணி உள்ளதா எனப் பாருங்கள்\n- டயர் தட்டையாக இருந்தால் ஸ்பேர் டயரைப் பொருத்துங்கள்\n- டயர் மையத்தில் பழுது பார்க்கவும் அல்லது மாற்றவும்"});
            up(guides, "warning-light", "MEDIUM", 2500, 30000, "repair-centre",
                    "warning light on, check engine light, dashboard light, engine light on, dashboard eke light ekak enawa, check engine light eka, warning light erikiradhu, ඩෑෂ්බෝඩ් එකේ ලයිට් එකක් දැල්වෙනවා, චෙක් එන්ජින් ලයිට් එක, අනතුරු ඇඟවීමේ ලයිට් එක, අනතුරු ඇඟවීමේ ලයිට් එකක් දැල්වෙනවා, டாஷ்போர்டில் விளக்கு எரியுது, செக் என்ஜின் லைட், எச்சரிக்கை விளக்கு, எச்சரிக்கை விளக்கு எரிகிறது",
                    new String[]{"Dashboard warning light", "A warning light means the car's computer has detected a fault in a system.", "- Sensor or emission system fault\n- Low fluid levels\n- Engine or transmission fault", "- Note which light is on (red means stop, amber means get it checked)\n- Get the fault codes read with a diagnostic scan\n- Do not ignore a red light"},
                    new String[]{"ඩෑෂ්බෝඩ් අනතුරු ඇඟවීමේ ලයිට්", "අනතුරු ඇඟවීමේ ලයිට් එකකින් අදහස් වන්නේ වාහනයේ පරිගණකය යම් පද්ධතියක දෝෂයක් හඳුනාගෙන ඇති බවයි.", "- සෙන්සරයේ හෝ විමෝචන පද්ධතියේ දෝෂයක්\n- දියර මට්ටම් අඩුවීම\n- එන්ජින් හෝ ගියර් පෙට්ටි දෝෂයක්", "- දැල්වී ඇත්තේ කුමන ලයිට් එකදැයි සටහන් කරන්න (රතු යනු නතර කරන්න, කහ යනු පරීක්ෂා කරවා ගන්න)\n- ඩයග්නොස්ටික් ස්කෑන් එකකින් දෝෂ කේත කියවා ගන්න\n- රතු ලයිට් එකක් නොසලකා හරින්න එපා"},
                    new String[]{"டாஷ்போர்டு எச்சரிக்கை விளக்கு", "எச்சரிக்கை விளக்கு என்றால் வாகனத்தின் கணினி ஏதோ ஒரு அமைப்பில் கோளாறைக் கண்டறிந்துள்ளது என்று பொருள்.", "- சென்சார் அல்லது உமிழ்வு அமைப்பு கோளாறு\n- திரவ அளவுகள் குறைவு\n- எஞ்சின் அல்லது கியர்பாக்ஸ் கோளாறு", "- எந்த விளக்கு எரிகிறது எனக் குறித்துக்கொள்ளுங்கள் (சிவப்பு என்றால் நிறுத்துங்கள், அம்பர் என்றால் பரிசோதியுங்கள்)\n- டயக்னாஸ்டிக் ஸ்கேன் மூலம் பிழைக் குறியீடுகளைப் படிக்கவும்\n- சிவப்பு விளக்கைப் புறக்கணிக்க வேண்டாம்"});
            up(guides, "ac-not-cooling", "LOW", 4500, 70000, "ac-service",
                    "ac not cooling, air conditioner warm air, ac not working, ac eka cool wenne nae, ac eka weda nae, ac eken hot hawa enawa, AC cool aagala, A/C එක සීතල නැහැ, ඒසී එක වැඩ නැහැ, ඒසී එකෙන් උණු හුළං එනවා, ஏசி குளிரல, ஏசி வேலை செய்யல, ஏசியிலிருந்து சூடான காற்று வருது",
                    new String[]{"AC not cooling", "An air conditioner that blows warm air usually needs gas or has a faulty part.", "- Low refrigerant gas\n- Faulty compressor\n- Blocked cabin filter or condenser", "- Replace the cabin air filter\n- Have the AC gas level checked and refilled\n- Book an AC service"},
                    new String[]{"A/C සිසිල් නොවීම", "උණුසුම් වාතය හමන වායු සමීකරණයකට සාමාන්‍යයෙන් ගෑස් අවශ්‍ය වේ හෝ කොටසක් දෝෂ සහිතය.", "- රෙෆ්‍රිජරන්ට් ගෑස් අඩුවීම\n- කම්ප්‍රෙසරය දෝෂ සහිත වීම\n- කැබින් ෆිල්ටරය හෝ කන්ඩෙන්සරය අවහිර වීම", "- කැබින් එයාර් ෆිල්ටරය මාරු කරන්න\n- A/C ගෑස් මට්ටම පරීක්ෂා කර පුරවා ගන්න\n- A/C සර්විස් එකක් වෙන් කරගන්න"},
                    new String[]{"ஏசி குளிர்ச்சியாக இல்லை", "சூடான காற்றை வீசும் ஏசிக்கு பொதுவாக வாயு நிரப்ப வேண்டும் அல்லது ஒரு பாகம் பழுதடைந்திருக்கும்.", "- குளிர்பதன வாயு குறைவு\n- கம்ப்ரசர் கோளாறு\n- கேபின் ஃபில்டர் அல்லது கன்டென்சர் அடைப்பு", "- கேபின் ஏர் ஃபில்டரை மாற்றவும்\n- ஏசி வாயு அளவைச் சரிபார்த்து நிரப்பவும்\n- ஏசி சர்வீஸுக்கு முன்பதிவு செய்யவும்"});
            up(guides, "oil-leak", "MEDIUM", 3000, 50000, "repair-centre",
                    "oil leak, fluid under car, oil spot on ground, burning oil smell, oil leak ekak, kar eka yatin oil, oil wetenawa, oil leak aaguthu, ඔයිල් කාන්දු වෙනවා, වාහනය යට ඔයිල් තිබෙනවා, ඔයිල් පිළිස්සෙන ගඳක්, எண்ணெய் கசிகிறது, வண்டியின் கீழ் எண்ணெய், எண்ணெய் எரியும் வாசனை",
                    new String[]{"Oil or fluid leak", "Fluid under the car should be checked early, as leaks can damage the engine.", "- Worn gaskets or seals\n- Loose oil filter or drain plug\n- Cracked oil pan", "- Check the oil level before driving\n- Do not drive if the level is very low\n- Have the source of the leak repaired"},
                    new String[]{"ඔයිල් හෝ දියර කාන්දුව", "වාහනය යට දියරයක් තිබේ නම් කල්තියා පරීක්ෂා කළ යුතුය, මන්ද කාන්දු එන්ජිමට හානි කළ හැකිය.", "- ගෙවුණු ගැස්කට් හෝ සීල්\n- ඔයිල් ෆිල්ටරය හෝ ඩ්‍රේන් ප්ලග් එක බුරුල් වීම\n- ඔයිල් පෑන් එක පලුදු වීම", "- පැදවීමට පෙර ඔයිල් මට්ටම පරීක්ෂා කරන්න\n- මට්ටම ඉතා අඩු නම් පැදවීමෙන් වළකින්න\n- කාන්දුවේ මූලය අලුත්වැඩියා කරවා ගන්න"},
                    new String[]{"எண்ணெய் அல்லது திரவக் கசிவு", "வாகனத்தின் கீழ் திரவம் இருந்தால் சீக்கிரம் பரிசோதிக்க வேண்டும், ஏனெனில் கசிவு எஞ்சினைச் சேதப்படுத்தலாம்.", "- தேய்ந்த கேஸ்கெட் அல்லது சீல்\n- ஆயில் ஃபில்டர் அல்லது டிரெயின் பிளக் தளர்வு\n- ஆயில் பேன் விரிசல்", "- ஓட்டுவதற்கு முன் எண்ணெய் அளவைச் சரிபார்க்கவும்\n- அளவு மிகவும் குறைவாக இருந்தால் ஓட்ட வேண்டாம்\n- கசிவின் மூலத்தைப் பழுது பார்க்கவும்"});
            up(guides, "steering-vibration", "MEDIUM", 3000, 35000, "tyre-centre",
                    "steering vibration, steering wheel shaking, car pulling to one side, wheel wobble, steering eka kampa wenawa, car eka eka pettiyata yanawa, steering aaduthu, ස්ටියරින් එක වෙව්ලනවා, වාහනය එක පැත්තකට ඇදෙනවා, රෝද වෙව්ලනවා, ஸ்டீயரிங் குலுங்குது, வண்டி ஒரு பக்கம் இழுக்குது, சக்கரம் ஆடுது",
                    new String[]{"Steering or vibration problems", "Shaking in the steering wheel or the car pulling to one side often comes from tyres or suspension.", "- Unbalanced or misaligned wheels\n- Worn suspension or steering parts\n- Uneven tyre wear", "- Get wheel balancing and alignment done\n- Check the tyres for uneven wear\n- Have the suspension inspected"},
                    new String[]{"ස්ටියරින් හෝ කම්පන ගැටලු", "ස්ටියරින් රෝදය වෙව්ලීම හෝ වාහනය එක පැත්තකට ඇදීම බොහෝවිට ටයර් හෝ සස්පෙන්ෂන් නිසා වේ.", "- රෝද සමතුලිත නොවීම හෝ ඇලයින්මන්ට් නැතිවීම\n- සස්පෙන්ෂන් හෝ ස්ටියරින් කොටස් ගෙවී යාම\n- ටයර් අසමාන ලෙස ගෙවී යාම", "- රෝද බැලන්සිං සහ ඇලයින්මන්ට් කරවා ගන්න\n- ටයර් අසමාන ලෙස ගෙවී ඇත්දැයි පරීක්ෂා කරන්න\n- සස්පෙන්ෂන් පරීක්ෂා කරවා ගන්න"},
                    new String[]{"ஸ்டீயரிங் அல்லது அதிர்வு பிரச்சினைகள்", "ஸ்டீயரிங் வீல் குலுங்குவது அல்லது வாகனம் ஒரு பக்கம் இழுப்பது பெரும்பாலும் டயர் அல்லது சஸ்பென்ஷனால் வரும்.", "- சமநிலையற்ற அல்லது சீரமைக்கப்படாத சக்கரங்கள்\n- தேய்ந்த சஸ்பென்ஷன் அல்லது ஸ்டீயரிங் பாகங்கள்\n- டயர் சீரற்ற தேய்மானம்", "- வீல் பேலன்சிங் மற்றும் அலைன்மென்ட் செய்யவும்\n- டயர்களில் சீரற்ற தேய்மானம் உள்ளதா எனப் பாருங்கள்\n- சஸ்பென்ஷனைப் பரிசோதிக்கவும்"});
            up(guides, "gear-clutch", "MEDIUM", 15000, 120000, "repair-centre",
                    "gear problem, hard to change gear, clutch slipping, clutch pedal hard, gear eka wadinne nae, clutch eka slip wenawa, gear change karanna amaru, gear maaththa mudiyala, ගියර් දාන්න අමාරුයි, ක්ලච් එක ලිස්සනවා, ගියර් මාරු වෙන්නේ නැහැ, கியர் மாத்த முடியல, கிளட்ச் சறுக்குது, கியர் விழ மாட்டேங்குது",
                    new String[]{"Gearbox or clutch problems", "Hard gear changes or a slipping clutch point to wear in the transmission.", "- Worn clutch plate\n- Low gearbox oil\n- Faulty clutch cable or hydraulics", "- Check the gearbox oil level\n- Avoid heavy loads until inspected\n- Book a transmission check"},
                    new String[]{"ගියර් පෙට්ටි හෝ ක්ලච් ගැටලු", "ගියර් මාරු කිරීම අමාරු වීම හෝ ක්ලච් එක ලිස්සීම ගියර් පද්ධතියේ ගෙවීමක් පෙන්වයි.", "- ක්ලච් ප්ලේට් එක ගෙවී යාම\n- ගියර් පෙට්ටි ඔයිල් අඩුවීම\n- ක්ලච් කේබලය හෝ හයිඩ්‍රොලික් දෝෂ", "- ගියර් පෙට්ටි ඔයිල් මට්ටම පරීක්ෂා කරන්න\n- පරීක්ෂා කරන තෙක් අධික බර ගෙන යාමෙන් වළකින්න\n- ගියර් පද්ධති පරීක්ෂාවක් වෙන් කරගන්න"},
                    new String[]{"கியர்பாக்ஸ் அல்லது கிளட்ச் பிரச்சினைகள்", "கியர் மாற்றுவது கடினமாக இருப்பது அல்லது கிளட்ச் சறுக்குவது டிரான்ஸ்மிஷனில் தேய்மானத்தைக் காட்டும்.", "- தேய்ந்த கிளட்ச் பிளேட்\n- கியர்பாக்ஸ் எண்ணெய் குறைவு\n- கிளட்ச் கேபிள் அல்லது ஹைட்ராலிக் கோளாறு", "- கியர்பாக்ஸ் எண்ணெய் அளவைச் சரிபார்க்கவும்\n- பரிசோதிக்கும் வரை அதிக பாரம் ஏற்றுவதைத் தவிர்க்கவும்\n- டிரான்ஸ்மிஷன் பரிசோதனைக்கு முன்பதிவு செய்யவும்"});
        };
    }

    private static void cat(ServiceCategoryRepository repo, String slug, String en, String si, String ta) {
        ServiceCategory c = repo.findBySlug(slug).orElseGet(ServiceCategory::new);
        c.setSlug(slug); c.setName(en); c.setNameSi(si); c.setNameTa(ta);
        repo.save(c);
    }

    /** lang arrays: {title, summary, causes (one per line), actions (one per line)} */
    private static void up(MaintenanceGuideRepository repo, String slug, String urgency, int min, int max,
                           String category, String symptoms, String[] en, String[] si, String[] ta) {
        MaintenanceGuide g = repo.findBySlug(slug).orElseGet(MaintenanceGuide::new);
        g.setSlug(slug);
        g.setUrgency(Urgency.valueOf(urgency));
        g.setCostMinLkr(min); g.setCostMaxLkr(max);
        g.setRelatedCategorySlug(category);
        g.setSymptoms(symptoms);
        g.setTitle(en[0]); g.setSummary(en[1]); g.setPossibleCauses(en[2]); g.setRecommendedActions(en[3]);
        g.setTitleSi(si[0]); g.setSummarySi(si[1]); g.setPossibleCausesSi(si[2]); g.setRecommendedActionsSi(si[3]);
        g.setTitleTa(ta[0]); g.setSummaryTa(ta[1]); g.setPossibleCausesTa(ta[2]); g.setRecommendedActionsTa(ta[3]);
        repo.save(g);
    }
}