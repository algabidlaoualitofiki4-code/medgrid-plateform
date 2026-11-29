import { useState } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../controllers/AuthContext';
import { ProblemAlert } from './ProblemAlert';

export function LoginPage() {
  const { login, isAuthenticated, sessionError, clearSessionError } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  if (isAuthenticated) {
    return <Navigate to="/" replace />;
  }

  const submit = async (event) => {
    event.preventDefault();
    clearSessionError();
    setError(null);
    setIsSubmitting(true);
    try {
      await login(username, password);
      navigate(location.state?.from?.pathname || '/', { replace: true });
    } catch (reason) {
      setError(
        reason?.problem
          ? reason.problem
          : {
              type: 'about:blank',
              title: 'Connexion impossible',
              detail: 'Une erreur inattendue est survenue. Veuillez réessayer.',
              status: 500,
            },
      );
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <main className="login-page">
      <section className="login-panel">
        <div className="brand login-brand">
          <span className="brand-mark">M</span>
          <span>MedGrid</span>
        </div>
        <p className="eyebrow">CONSOLE HOSPITALIÈRE</p>
        <h1>Bienvenue</h1>
        <p className="login-intro">Connectez-vous pour accéder à votre espace de travail.</p>
        <ProblemAlert error={error || sessionError} />
        <form onSubmit={submit} className="login-form">
          <label htmlFor="username">Identifiant</label>
          <input
            id="username"
            autoComplete="username"
            value={username}
            onChange={(event) => setUsername(event.target.value)}
            required
          />
          <label htmlFor="password">Mot de passe</label>
          <input
            id="password"
            type="password"
            autoComplete="current-password"
            value={password}
            onChange={(event) => setPassword(event.target.value)}
            required
          />
          <button className="button button-primary" type="submit" disabled={isSubmitting}>
            {isSubmitting ? 'Connexion…' : 'Se connecter'}
          </button>
        </form>
        <p className="login-footnote">Accès réservé au personnel autorisé.</p>
      </section>
    </main>
  );
}
