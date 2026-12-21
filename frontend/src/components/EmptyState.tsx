import type { ReactNode } from "react";
import Icon from "./Icon";

export default function EmptyState({ title, description, action }: {
  title: string;
  description?: string;
  action?: ReactNode;
}) {
  return (
    <section className="empty-state">
      <span className="empty-state-icon"><Icon name="file" /></span>
      <h3>{title}</h3>
      {description && <p>{description}</p>}
      {action}
    </section>
  );
}
