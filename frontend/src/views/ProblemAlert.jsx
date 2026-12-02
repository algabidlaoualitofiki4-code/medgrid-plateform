export function ProblemAlert({ error }) {
  if (!error) {
    return null;
  }
  const problem = error.problem || error;
  const correlationId = problem.correlationId || problem.traceId;

  return (
    <section className="problem-alert" role="alert">
      <strong>{problem.title}</strong>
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
      {correlationId && (
        <small>
          Référence support : <code>{correlationId}</code>
        </small>
      )}
    </section>
  );
}
