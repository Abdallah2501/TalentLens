import { useEffect, useRef } from "react";
import Icon from "./Icon";

export default function Toast({ message, onDismiss }: { message: string; onDismiss: () => void }) {
  const dismiss = useRef(onDismiss);
  useEffect(() => { dismiss.current = onDismiss; }, [onDismiss]);
  useEffect(() => {
    const timer = window.setTimeout(() => dismiss.current(), 5000);
    return () => window.clearTimeout(timer);
  }, [message]);
  return (
    <div className="toast" role="status">
      <Icon name="check" />
      <span>{message}</span>
      <button type="button" className="icon-btn" aria-label="Fermer la notification" onClick={onDismiss}><Icon name="close" /></button>
    </div>
  );
}
