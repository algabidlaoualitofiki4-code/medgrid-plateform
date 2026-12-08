import { useState } from 'react';

export function ProblemAlert({ error, onRetry }) {
  const [copied, setCopied] = useState(false);
  if (!error) {
    return null;
  }
  const problem = error.problem || error;
  const traceId = problem.traceId || problem.correlationId;

  const copyTraceId = async () => {
    if (!traceId || !navigator.clipboard?.writeText) return;
    try {
      await navigator.clipboard.writeText(traceId);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1800);
    } catch {
      setCopied(false);
    }
  };

  return (
    <section className="problem-alert" role="alert">
      <strong>{problem.title || 'Erreur de communication'}</strong>
      {problem.detail && <p>{problem.detail}</p>}
      {problem.errors && (
        <ul>
          {Object.entries(problem.errors).map(([field, detail]) => (
            <li key={field}>
              {field}: {detail}
            </li>
          ))}
        </ul>
      )}
      {traceId ? (
        <small>
          Référence support : <code>{traceId}</code>
        </small>
      ) : (
        <small>Référence de trace indisponible pour cette erreur locale.</small>
      )}
      <div className="problem-alert-actions">
        {traceId && (
          <button type="button" onClick={() => void copyTraceId()}>
            {copied ? 'Référence copiée' : 'Copier la référence'}
          </button>
        )}
        {onRetry && <button type="button" onClick={onRetry}>Réessayer</button>}
      </div>
    </section>
  );
}
