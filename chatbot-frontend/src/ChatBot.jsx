import { useEffect, useRef, useState } from "react";
import { startSession, sendMessage } from "./api.js";

const T = {
  en: {
    placeholder: "Ask a detailed question…", find: "Find", vehicleTip: "Vehicle details (optional)",
    quick: ["Strange engine noise", "Brakes feel weak", "Car won't start", "Engine is overheating", "Tyre is losing air", "Warning light is on"],
    urgency: { HIGH: "High urgency – do not drive", MEDIUM: "Medium urgency", LOW: "Low urgency" },
    make: "Make (e.g. Toyota)", model: "Model (e.g. Aqua)", year: "Year", km: "Mileage (km)", save: "Save & new chat",
  },
  si: {
    placeholder: "ඔබේ ගැටලුව විස්තර කරන්න…", find: "සොයන්න:", vehicleTip: "වාහන විස්තර (අත්‍යවශ්‍ය නොවේ)",
    quick: ["එන්ජිමෙන් අමුතු ශබ්දයක්", "තිරිංග දුර්වලයි", "වාහනය පණ ගන්නේ නැහැ", "එන්ජිම රත් වෙනවා", "ටයරයේ වාතය අඩු වෙනවා", "අනතුරු ඇඟවීමේ ලයිට් එකක් දැල්වෙනවා"],
    urgency: { HIGH: "අධික හදිසි – පැදවීමෙන් වළකින්න", MEDIUM: "මධ්‍යම හදිසි", LOW: "අඩු හදිසි" },
    make: "වර්ගය (උදා: Toyota)", model: "මාදිලිය (උදා: Aqua)", year: "වර්ෂය", km: "ධාවනය කළ දුර (km)", save: "සුරකින්න සහ නව චැට් එකක්",
  },
  ta: {
    placeholder: "உங்கள் பிரச்சினையை விவரிக்கவும்…", find: "கண்டுபிடி:", vehicleTip: "வாகன விவரங்கள் (விருப்பம்)",
    quick: ["எஞ்சினில் வித்தியாசமான சத்தம்", "பிரேக் பலவீனமாக உள்ளது", "வாகனம் ஸ்டார்ட் ஆகவில்லை", "எஞ்சின் சூடாகிறது", "டயரில் காற்று குறைகிறது", "எச்சரிக்கை விளக்கு எரிகிறது"],
    urgency: { HIGH: "அதிக அவசரம் – ஓட்ட வேண்டாம்", MEDIUM: "நடுத்தர அவசரம்", LOW: "குறைந்த அவசரம்" },
    make: "தயாரிப்பு (எ.கா. Toyota)", model: "மாடல் (எ.கா. Aqua)", year: "ஆண்டு", km: "ஓடிய தூரம் (km)", save: "சேமி & புதிய அரட்டை",
  },
};
const LANGS = [["en", "EN"], ["si", "සිං"], ["ta", "தமிழ்"]];
const time = (d) => new Date(d || Date.now()).toLocaleTimeString([], { hour: "numeric", minute: "2-digit" }).toLowerCase();

function Rich({ text }) {
  const bold = (s) => s.split(/(\*\*[^*]+\*\*)/g).map((p, i) => (p.startsWith("**") ? <b key={i}>{p.slice(2, -2)}</b> : p));
  return text.split("\n").map((l, i) => (l.startsWith("- ") ? <li key={i}>{bold(l.slice(2))}</li> : l.trim() ? <p key={i}>{bold(l)}</p> : null));
}

const Avatar = () => <div className="avatar" aria-hidden>🧑‍🔧</div>;

export default function ChatBot() {
  const [vehicle, setVehicle] = useState({ vehicleMake: "", vehicleModel: "", vehicleYear: "", mileageKm: "", fuelType: "Petrol" });
  const [showVehicle, setShowVehicle] = useState(false);
  const [session, setSession] = useState(null);
  const [msgs, setMsgs] = useState([]);
  const [input, setInput] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [started] = useState(Date.now());
  const [lang, setLang] = useState(() => localStorage.getItem("lang") || "en");
  const t = T[lang];
  const chooseLang = (l) => { setLang(l); localStorage.setItem("lang", l); };
  const end = useRef();
  useEffect(() => { end.current?.scrollIntoView({ behavior: "smooth" }); }, [msgs, busy]);
  useEffect(() => { begin(); }, []); // chat opens straight away – no login, no form

  async function begin(e) {
    e?.preventDefault(); setError(""); setBusy(true); setMsgs([]);
    try {
      const body = { ...vehicle, vehicleYear: vehicle.vehicleYear ? +vehicle.vehicleYear : null, mileageKm: vehicle.mileageKm ? +vehicle.mileageKm : null };
      setSession(await startSession(body)); setShowVehicle(false);
    } catch (err) { setError(err.message); } finally { setBusy(false); }
  }

  async function send(text) {
    const message = (text ?? input).trim();
    if (!message || busy || !session) return;
    setInput(""); setError(""); setBusy(true);
    setMsgs((m) => [...m, { id: "u" + Date.now(), sender: "USER", content: message, createdAt: Date.now() }]);
    try { const { reply } = await sendMessage(session.id, message, lang); setMsgs((m) => [...m, reply]); }
    catch (err) { setError(err.message); } finally { setBusy(false); }
  }

  const set = (k) => (e) => setVehicle({ ...vehicle, [k]: e.target.value });

  return (
    <div className="app">
      <div className="topbar">
        <span className="brandtxt">🚗 Vehicle Assistant</span>
        <div className="langs" role="group" aria-label="Language">
          {LANGS.map(([k, label]) => <button key={k} type="button" className={k === lang ? "on" : ""} onClick={() => chooseLang(k)}>{label}</button>)}
        </div>
      </div>
      <div className="stream">
        <div className="time">{time(started)}</div>

        <div className="row">
          <Avatar />
          <div className="bubble">
            <p>හෙලෝ!<br />මම ඔබගේ වාහන සහායක.<br />ඔබට සහාය වන්නේ කෙසේද?</p>
            <p>Hello!<br />I’m your Vehicle Assistant. How may I help you today?</p>
            <p>வணக்கம்!<br />நான் உங்கள் வாகன உதவியாளர். எவ்வாறு நான் உங்களுக்கு உதவலாம்?</p>
            <p className="note">(This assistant uses AI to generate responses. For accurate results, please verify important information)</p>
          </div>
        </div>

        {msgs.length === 0 && (
          <div className="chips start">{t.quick.map((q) => <button key={q} className="chip" onClick={() => send(q)}>{q}</button>)}</div>
        )}

        {msgs.map((m) => m.sender === "USER" ? (
          <div key={m.id} className="row me"><div className="bubble"><p>{m.content}</p></div></div>
        ) : (
          <div key={m.id} className="row">
            <Avatar />
            <div className={`bubble ${m.urgency === "HIGH" ? "danger" : ""}`}>
              {m.urgency && <span className={`badge ${m.urgency.toLowerCase()}`}>{t.urgency[m.urgency]}</span>}
              <Rich text={m.content} />
              {!!m.suggestedCategories?.length && <div className="chips">{m.suggestedCategories.map((c) => <a key={c.slug} className="chip link" href={`/directory/${c.slug}`}>📍 {t.find} {c.name}</a>)}</div>}
              {!!m.matchedGuides?.length && <div className="chips">{m.matchedGuides.map((g) => <a key={g.slug} className="chip" href={`/guides/${g.slug}`}>📖 {g.title}</a>)}</div>}
              <div className="stamp">{time(m.createdAt)}</div>
            </div>
          </div>
        ))}

        {busy && session && <div className="row"><Avatar /><div className="bubble typing"><i /><i /><i /></div></div>}
        {error && <div className="err">{error}</div>}
        <div ref={end} />
      </div>

      {showVehicle && (
        <form className="vehicle" onSubmit={begin}>
          <div className="vgrid">
            <input placeholder={t.make} value={vehicle.vehicleMake} onChange={set("vehicleMake")} />
            <input placeholder={t.model} value={vehicle.vehicleModel} onChange={set("vehicleModel")} />
            <input type="number" placeholder={t.year} value={vehicle.vehicleYear} onChange={set("vehicleYear")} />
            <input type="number" placeholder={t.km} value={vehicle.mileageKm} onChange={set("mileageKm")} />
            <select value={vehicle.fuelType} onChange={set("fuelType")}>{["Petrol", "Diesel", "Hybrid", "Electric"].map((f) => <option key={f}>{f}</option>)}</select>
            <button className="save" disabled={busy}>{t.save}</button>
          </div>
        </form>
      )}

           <form className="composer" onSubmit={(e) => { e.preventDefault(); send(); }}>
        <input value={input} maxLength={1000} onChange={(e) => setInput(e.target.value)} placeholder={t.placeholder} disabled={!session} />
        {input.trim() && <button className="send" disabled={busy} aria-label="Send">➤</button>}
      </form>
    </div>
  );
}