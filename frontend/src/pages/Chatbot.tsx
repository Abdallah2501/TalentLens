import { useCallback, useEffect, useRef, useState } from "react";
import type { FormEvent } from "react";
import { useAuth } from "../auth";
import { api, errorMessage } from "../api";
import { companyApi } from "../companyApi";
import type { Company, Conversation, ChatMessage, ChatMode, ChatSource } from "../companyApi";
import ChatMarkdown from "../components/ChatMarkdown";
import PageHeader from "../components/PageHeader";
import { Link } from "react-router-dom";

export default function Chatbot() {
  const { user } = useAuth();
  const [offerId, setOfferId] = useState<number | null>(() => {
    const value = Number(new URLSearchParams(window.location.search).get("offre"));
    return Number.isSafeInteger(value) && value > 0 ? value : null;
  });
  const [offerName, setOfferName] = useState("");
  const [companies, setCompanies] = useState<Company[]>([]);
  const [conversations, setConversations] = useState<Conversation[]>([]);
  const [active, setActive] = useState<Conversation | null>(null);
  const [companyId, setCompanyId] = useState<number | null>(null);
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [mode, setMode] = useState<ChatMode>(offerId ? "OFFRES" : "AUTO");
  const [question, setQuestion] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);
  const end = useRef<HTMLDivElement>(null);
  const loadList = useCallback(() => {
    companyApi.conversations().then(setConversations).catch(e => setError(errorMessage(e)));
  }, []);
  useEffect(() => {
    loadList();
    if (user?.role === "RECRUITER") {
      companyApi.mine().then(c => { setCompanies([c]); setCompanyId(c.id); }).catch(e => setError(errorMessage(e)));
    } else {
      companyApi.list().then(setCompanies).catch(e => setError(errorMessage(e)));
    }
  }, [loadList, user?.role]);
  useEffect(() => {
    if (!offerId) return;
    api.getJob(offerId).then(j => { setOfferName(j.title); if (user?.role !== "RECRUITER") setCompanyId(j.companyId); })
      .catch(e => setError(errorMessage(e)));
  }, [offerId, user?.role]);
  useEffect(() => { end.current?.scrollIntoView({ block: "nearest" }); }, [messages, busy]);
  const fresh = () => {
    setActive(null); setMessages([]); setQuestion(""); setError(""); setLoading(false);
    setOfferId(null); setOfferName(""); setMode("AUTO");
    setCompanyId(user?.role === "RECRUITER" ? companies[0]?.id ?? null : null);
  };
  const open = async (c: Conversation) => {
    setActive(c); setCompanyId(c.companyId); setMessages([]); setError(""); setLoading(true);
    setOfferId(c.offerId);
    try { setMessages(await companyApi.messages(c.id)); }
    catch (e) { setError(errorMessage(e)); } finally { setLoading(false); }
  };
  const send = async (e: FormEvent) => {
    e.preventDefault(); const q = question.trim(); if (!q || busy || loading) return;
    if (mode === "DOCUMENTS" && companyId === null) { setError("Sélectionnez une entreprise."); return; }
    setBusy(true); setError("");
    try {
      let c = active;
      if (!c) { c = await companyApi.createConversation(companyId, offerId); setActive(c); loadList(); }
      const reply = await companyApi.ask(c.id, q, mode);
      setMessages(await companyApi.messages(c.id));
      if (reply) setQuestion("");
      loadList();
    } catch (e) { setError(errorMessage(e)); } finally { setBusy(false); }
  };
  const rename = async (c: Conversation) => {
    const title = window.prompt("Nouveau nom", c.title)?.trim(); if (!title) return;
    try { const updated = await companyApi.renameConversation(c.id, title); if (active?.id === c.id) setActive(updated); loadList(); }
    catch (e) { setError(errorMessage(e)); }
  };
  const remove = async (c: Conversation) => {
    if (!window.confirm("Supprimer cette conversation ?")) return;
    try { await companyApi.deleteConversation(c.id); if (active?.id === c.id) fresh(); loadList(); }
    catch (e) { setError(errorMessage(e)); }
  };
  const source = async (s: ChatSource) => {
    try { await companyApi.openDocument(s.id, s.name); } catch (e) { setError(errorMessage(e)); }
  };
  return <><PageHeader title="Assistant TalentLens" description="Interrogez les documents, les offres et l’assistant professionnel." />
    {error && <div className="alert error" role="alert">{error}</div>}
    <div className="chat-layout">
      <aside className="card chat-sidebar">
        <button className="btn" disabled={busy} onClick={fresh}>Nouvelle conversation</button>
        <h3>Historique</h3>
        {conversations.map(c => <div className={"chat-history " + (active?.id === c.id ? "selected" : "")} key={c.id}>
          <button disabled={busy || loading} className="chat-select" onClick={() => open(c)}>{c.title}</button>
          <div className="row"><button className="text-button" disabled={busy} onClick={() => rename(c)}>Renommer</button>
            <button className="text-button" disabled={busy} onClick={() => remove(c)}>Supprimer</button></div>
        </div>)}
      </aside>
      <section className="card chat-main">
        <div className="chat-controls">
          {offerId && <p className="muted">Offre sélectionnée · {offerName || offerId}</p>}
          <label>Entreprise
            <select value={companyId ?? ""} disabled={!!active || !!offerId || busy || user?.role === "RECRUITER"} onChange={e => setCompanyId(e.target.value ? Number(e.target.value) : null)}>
              <option value="">Toutes / aucune</option>{companies.map(c => <option key={c.id} value={c.id}>{c.name}</option>)}
            </select>
          </label>
          <label>Type de question
            <select value={mode} disabled={busy} onChange={e => setMode(e.target.value as ChatMode)}>
              <option value="AUTO">Automatique</option><option value="DOCUMENTS">Documents d’entreprise</option><option value="OFFRES">Offres publiées</option><option value="GENERAL">Conseils généraux</option>
            </select>
          </label>
        </div>
        <div className="chat-messages" aria-live="polite">
          {loading && <p>Chargement…</p>}
          {!loading && !messages.length && <p className="muted">Choisissez un type de question et commencez la conversation.</p>}
          {messages.map(m => <article className={"chat-bubble " + (m.messageType === "USER" ? "from-user" : "")} key={m.id}>
          <strong>{m.messageType === "USER" ? "Vous" : "TalentLens"}</strong>
            <ChatMarkdown text={m.content} />
            {!!m.sources.length && <div className="chat-sources"><small>Sources utilisées</small>
              {m.sources.map((s, i) => s.type === "OFFER"
                ? <Link key={i} to={`/jobs/${s.id}`}>[{s.label}] {s.name}</Link>
                : <button key={i} className="text-button" onClick={() => source(s)}>[{s.label}] {s.name}{s.page ? ` · p. ${s.page}` : ""}</button>)}
            </div>}
          </article>)}
          {busy && <p className="muted" role="status">Génération de la réponse…</p>}<div ref={end} />
        </div>
        <form className="chat-compose" onSubmit={send}>
          <label className="sr-only" htmlFor="chat-question">Votre question</label>
          <textarea id="chat-question" value={question} maxLength={4000} onChange={e => setQuestion(e.target.value)}
            placeholder="Écrivez votre question…" required />
          <button className="btn" disabled={busy || loading || !question.trim()}>Envoyer</button>
        </form>
      </section>
    </div>
  </>;
}

