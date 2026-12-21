export default function LoadingSkeleton({ label = "Chargement…" }: { label?: string }) {
  return (
    <div className="loading-skeleton" role="status" aria-label={label}>
      <span className="sr-only">{label}</span>
      <div className="skeleton-line skeleton-title" aria-hidden="true" />
      <div className="skeleton-line" aria-hidden="true" />
      <div className="skeleton-line skeleton-short" aria-hidden="true" />
    </div>
  );
}
