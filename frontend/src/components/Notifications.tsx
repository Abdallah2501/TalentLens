import { useCallback, useEffect, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import { api } from "../api";
import { useAuth } from "../auth";
import type { AppNotification } from "../types";
import { formatDate } from "./Badges";
import Icon from "./Icon";

export default function Notifications() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const [items, setItems] = useState<AppNotification[]>([]);
  const [open, setOpen] = useState(false);
  const box = useRef<HTMLDivElement>(null);

  const load = useCallback(() => {
    api.notifications().then(setItems).catch(() => undefined);
  }, []);

  useEffect(() => {
    load();
    const t = setInterval(load, 30_000);
    return () => clearInterval(t);
  }, [load]);

  useEffect(() => {
    const onClick = (e: MouseEvent) => {
      if (box.current && !box.current.contains(e.target as Node)) setOpen(false);
    };
    document.addEventListener("mousedown", onClick);
    return () => document.removeEventListener("mousedown", onClick);
  }, []);

  const unread = items.filter((n) => !n.seen).length;

  useEffect(() => {
    if (!open) return;
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        setOpen(false);
        box.current?.querySelector("button")?.focus();
      }
    };
    document.addEventListener("keydown", onKeyDown);
    return () => document.removeEventListener("keydown", onKeyDown);
  }, [open]);

  const onClickItem = async (n: AppNotification) => {
    if (!n.seen) {
      await api.markNotificationRead(n.id).catch(() => undefined);
      load();
    }
    setOpen(false);
    navigate(user?.role === "CANDIDATE" ? "/candidate" : "/recruiter/jobs");
  };

  return (
    <div className="notif" ref={box}>
      <button className="icon-btn" onClick={() => setOpen((o) => !o)} aria-label="Notifications" aria-expanded={open}>
        <Icon name="bell" />{unread > 0 && <span className="notif-count">{unread}</span>}
      </button>
      {open && (
        <div className="notif-panel">
          {items.length === 0 && <p className="muted pad">Aucune notification</p>}
          {items.map((n) => (
            <button key={n.id} className={`notif-item ${n.seen ? "" : "unread"}`} onClick={() => onClickItem(n)}>
              <span>{n.message}</span>
              <small className="muted">{formatDate(n.createdAt)}</small>
            </button>
          ))}
        </div>
      )}
    </div>
  );
}
