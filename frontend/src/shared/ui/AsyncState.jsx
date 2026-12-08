import { Icon } from '../../views/Icon';
import { ProblemAlert } from '../../views/ProblemAlert';

export function LoadingState({ label = 'Chargement des données' }) {
  return (
    <div className="async-loading" role="status" aria-live="polite">
      <span className="loading-indicator" aria-hidden="true" />
      <span>{label}…</span>
      <span className="loading-skeleton" aria-hidden="true"><i /><i /><i /></span>
    </div>
  );
}

export function EmptyState({ title = 'Aucun résultat', detail, action }) {
  return (
    <div className="async-empty">
      <span className="async-empty-icon"><Icon name="clipboard" size={18} /></span>
      <strong>{title}</strong>
      {detail && <p>{detail}</p>}
      {action}
    </div>
  );
}

export function OfflineState({ retry }) {
  return (
    <div className="offline-state" role="status">
      <div>
        <strong>Service temporairement indisponible</strong>
        <p>Les données affichées ne peuvent pas être actualisées pour le moment.</p>
      </div>
      {retry && <button className="ui-button ui-button-secondary" type="button" onClick={retry}>Réessayer</button>}
    </div>
  );
}

export function AsyncPanel({ loading, error, empty, retry, children, emptyTitle, emptyDetail }) {
  if (loading) return <LoadingState />;
  if (error) return <ProblemAlert error={error} onRetry={retry} />;
  if (empty) return <EmptyState title={emptyTitle} detail={emptyDetail} />;
  return children;
}

export function SuccessMessage({ children, onDismiss }) {
  if (!children) return null;
  return (
    <div className="success-message" role="status">
      <Icon name="check" size={17} />
      <span>{children}</span>
      {onDismiss && <button type="button" aria-label="Fermer le message" onClick={onDismiss}>×</button>}
    </div>
  );
}
