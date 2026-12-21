import { Link, NavLink, Outlet, useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../auth";
import Notifications from "./Notifications";

const ROLE_LABELS = { ADMIN: "Administrateur", RECRUITER: "Recruteur", CANDIDATE: "Candidat" } as const;

export default function Layout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const { pathname } = useLocation();

  return (
    <>
      <a className="skip-link" href="#main-content">Aller au contenu</a>
      <header className="topbar">
        <Link to="/" className="brand">
          <img className="brand-logo" src="/talentlens-icon.svg" alt="" />
          <span>Talent<span className="brand-accent">Lens</span></span>
        </Link>
        <nav className="nav">
          <NavLink to="/" end>
            Offres
          </NavLink>
          {user && <><NavLink to="/entreprises">Entreprises</NavLink><NavLink to="/chat">Assistant IA</NavLink></>}
          {user?.role === "CANDIDATE" && <NavLink to="/candidate">Mes candidatures</NavLink>}
          {(user?.role === "RECRUITER" || user?.role === "ADMIN") && (
            <>
              <NavLink to="/recruiter" end>
                Tableau de bord
              </NavLink>
              <NavLink to="/recruiter/jobs">Mes offres</NavLink>
            </>
          )}
          {user?.role === "ADMIN" && <NavLink to="/admin/users">Utilisateurs</NavLink>}
        </nav>
        <div className="right">
          {user ? (
            <>
              <Notifications />
              <span className="user">
                {user.fullName} <small className="muted">({ROLE_LABELS[user.role]})</small>
              </span>
              <button
                className="btn ghost"
                onClick={() => {
                  logout();
                  navigate("/");
                }}
              >
                Déconnexion
              </button>
            </>
          ) : (
            <>
              <Link className="btn ghost" to="/login">
                Connexion
              </Link>
              <Link className="btn" to="/register">
                Créer un compte
              </Link>
            </>
          )}
        </div>
      </header>
      <main className="container" id="main-content" tabIndex={-1}>
        <div className="page-content" key={pathname}><Outlet /></div>
      </main>
    </>
  );
}
