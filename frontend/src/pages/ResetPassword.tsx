import { useState } from "react";
import type { FormEvent } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { api, errorMessage } from "../api";

export default function ResetPassword() {
  const [params] = useSearchParams();
  const [tokenValue, setTokenValue] = useState(params.get("token") ?? "");
  const [password, setPassword] = useState("");
  const [info, setInfo] = useState("");
  const [error, setError] = useState("");

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setError("");
    try {
      const res = await api.resetPassword(tokenValue.trim(), password);
      setInfo(res.message);
    } catch (err) {
      setError(errorMessage(err));
    }
  };

  return (
    <form className="card form narrow" onSubmit={submit}>
      <h2>Nouveau mot de passe</h2>
      {error && <div className="alert error">{error}</div>}
      {info && (
        <div className="alert info">
          {info} — <Link to="/login">Se connecter</Link>
        </div>
      )}
      <label>
        Jeton
        <input value={tokenValue} onChange={(e) => setTokenValue(e.target.value)} required />
      </label>
      <label>
        Nouveau mot de passe
        <input type="password" minLength={8} value={password} onChange={(e) => setPassword(e.target.value)} required />
      </label>
      <button className="btn">Modifier</button>
    </form>
  );
}
