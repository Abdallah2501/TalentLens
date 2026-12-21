import { useState } from "react";
import type { FormEvent } from "react";
import { Link } from "react-router-dom";
import { api, errorMessage } from "../api";

export default function ForgotPassword() {
  const [email, setEmail] = useState("");
  const [info, setInfo] = useState("");
  const [error, setError] = useState("");

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setError("");
    try {
      const res = await api.forgotPassword(email);
      setInfo(res.message);
    } catch (err) {
      setError(errorMessage(err));
    }
  };

  return (
    <form className="card form narrow" onSubmit={submit}>
      <h2>Mot de passe oublié</h2>
      {error && <div className="alert error">{error}</div>}
      {info && (
        <div className="alert info">
          {info} <br />
          <small>
            Environnement de développement : le jeton est affiché dans les logs du backend. Utilisez-le sur la page{" "}
            <Link to="/reset-password">de réinitialisation</Link>.
          </small>
        </div>
      )}
      <label>
        Email
        <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
      </label>
      <button className="btn">Envoyer</button>
    </form>
  );
}
