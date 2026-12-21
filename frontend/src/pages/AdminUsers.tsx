import { useCallback, useEffect, useState } from "react";
import type { FormEvent } from "react";
import { api, errorMessage } from "../api";
import { useAuth } from "../auth";
import type { Role, User } from "../types";
import PageHeader from "../components/PageHeader";
import LoadingSkeleton from "../components/LoadingSkeleton";

const ROLE_LABELS: Record<Role, string> = { ADMIN: "Administrateur", RECRUITER: "Recruteur", CANDIDATE: "Candidat" };

export default function AdminUsers() {
  const { user: me } = useAuth();
  const [users, setUsers] = useState<User[] | null>(null);
  const [error, setError] = useState("");
  const [fullName, setFullName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [role, setRole] = useState<Role>("RECRUITER");

  const load = useCallback(() => {
    api
      .users()
      .then(setUsers)
      .catch((e) => setError(errorMessage(e)));
  }, []);

  useEffect(load, [load]);

  const create = async (e: FormEvent) => {
    e.preventDefault();
    setError("");
    try {
      await api.createUser(fullName, email, password, role);
      setFullName("");
      setEmail("");
      setPassword("");
      load();
    } catch (err) {
      setError(errorMessage(err));
    }
  };

  const toggle = async (u: User) => {
    setError("");
    try {
      await api.setUserEnabled(u.id, !u.enabled);
      load();
    } catch (err) {
      setError(errorMessage(err));
    }
  };

  return (
    <>
      <PageHeader title="Utilisateurs" description="Gérez les comptes et les rôles de la plateforme." />
      {error && <div className="alert error">{error}</div>}

      <form className="card form" onSubmit={create}>
        <h3>Créer un compte</h3>
        <div className="form-row">
          <label>
            Nom complet
            <input value={fullName} onChange={(e) => setFullName(e.target.value)} required />
          </label>
          <label>
            Email
            <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
          </label>
          <label>
            Mot de passe
            <input type="password" minLength={8} value={password} onChange={(e) => setPassword(e.target.value)} required />
          </label>
          <label>
            Rôle
            <select value={role} onChange={(e) => setRole(e.target.value as Role)}>
              {(Object.keys(ROLE_LABELS) as Role[]).map((r) => (
                <option key={r} value={r}>
                  {ROLE_LABELS[r]}
                </option>
              ))}
            </select>
          </label>
        </div>
        <button className="btn">Créer</button>
      </form>

      {users === null && <LoadingSkeleton />}
      {users && (
        <div className="card table-wrap">
          <table>
            <thead>
              <tr>
                <th>Nom</th>
                <th>Email</th>
                <th>Rôle</th>
                <th>Statut</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {users.map((u) => (
                <tr key={u.id}>
                  <td>{u.fullName}</td>
                  <td>{u.email}</td>
                  <td>{ROLE_LABELS[u.role]}</td>
                  <td>{u.enabled ? <span className="badge job-PUBLISHED">Actif</span> : <span className="badge job-CLOSED">Désactivé</span>}</td>
                  <td>
                    {u.id !== me?.id && (
                      <button className="btn small ghost" onClick={() => toggle(u)}>
                        {u.enabled ? "Désactiver" : "Activer"}
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
          <small className="muted">{users.length} compte(s)</small>
        </div>
      )}
    </>
  );
}
